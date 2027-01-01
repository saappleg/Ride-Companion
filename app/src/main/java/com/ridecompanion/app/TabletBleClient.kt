package com.ridecompanion.app

import android.annotation.SuppressLint
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque

class TabletBleClient(
    private val context: Context,
    private val onState: (String) -> Unit,
) {
    private val adapter = BluetoothAdapter.getDefaultAdapter()
    private val handler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var command: BluetoothGattCharacteristic? = null
    private var state: BluetoothGattCharacteristic? = null
    private var auth: BluetoothGattCharacteristic? = null
    private var pendingPin: String? = null
    private var authWritePending = false
    private var scanActive = false
    private var autoReconnectEnabled = false
    private var reconnectAttempt = 0
    private var reconnectRunnable: Runnable? = null
    private val commands = ArrayDeque<ByteArray>()
    private var commandWriteActive = false
    private var connectionReady = false
    private var closed = false
    private var serviceDiscoveryStarted = false
    private var stageTimeout: Runnable? = null
    private var stageTimeoutGeneration = 0
    private var bleGeneration = 0L
    private var incomingTransferSequence = 0L
    private val incomingTransfers = mutableMapOf<String, IncomingTransfer>()
    private val binaryTransferKinds = LinkedHashMap<Int, Pair<String, Long>>()

    private data class IncomingTransfer(
        val kind: String,
        val token: Long,
        val total: Int,
        val parts: Array<ByteArray?>,
        val timeout: Runnable,
        var receivedBytes: Int = 0,
    )

    private val scanTimeout = Runnable {
        stopScan()
        AutoLog.log("ble", "scan timeout")
        if (gatt == null) {
            if (autoReconnectEnabled) scheduleReconnect("Phone not found. Retrying the connection…")
            else emit("{\"kind\":\"error\",\"message\":\"phone not found. Start the phone bridge and try again.\"}")
        }
    }

    fun pair(pin: String) {
        if (closed) return
        if (pin.length !in 4..8) {
            emit("{\"kind\":\"error\",\"message\":\"Enter the pairing code shown on the phone.\"}")
            return
        }
        AutoLog.log("ble", "pair requested")
        cancelReconnect()
        autoReconnectEnabled = false
        reconnectAttempt = 0
        pendingPin = pin
        val previousConnection = gatt
        gatt = null
        clearConnectionState()
        previousConnection?.let { closeGattSafely(it, disconnect = true) }
        startScan()
    }

    fun connectSaved(forceReconnect: Boolean = false) {
        // Activity resumes after permission screens and ad links. Keep the existing
        // connection instead of scanning and replacing it on every resume.
        if (closed || (!forceReconnect && (gatt != null || scanActive || reconnectRunnable != null))) return
        val pin = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).getString("tablet_pairing_pin", null)
        if (pin != null) {
            cancelReconnect()
            if (forceReconnect) {
                stopScan()
                val previousConnection = gatt
                gatt = null
                clearConnectionState()
                previousConnection?.let { closeGattSafely(it, disconnect = true) }
            }
            pendingPin = pin
            autoReconnectEnabled = true
            reconnectAttempt = 0
            AutoLog.log("ble", "connect saved (force=$forceReconnect)")
            startScan()
        }
    }

    private fun startScan() {
        if (closed) return
        cancelReconnect()
        if (!hasPermission(Manifest.permission.BLUETOOTH_SCAN) || !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            emit("{\"kind\":\"error\",\"message\":\"Allow Nearby devices for Ride Companion, then pair again.\"}")
            return
        }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null || adapter?.isEnabled != true) {
            if (autoReconnectEnabled) scheduleReconnect("Bluetooth or the phone bridge is unavailable. Retrying…")
            else emit("{\"kind\":\"error\",\"message\":\"Turn on Bluetooth on the tablet and phone.\"}")
            return
        }
        stopScan()
        emit("{\"kind\":\"player\",\"connected\":false,\"message\":\"Looking for your phone…\"}")
        scanActive = true
        AutoLog.log("ble", "scan start")
        try {
            scanner.startScan(
                listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(BridgeProtocol.SERVICE_UUID)).build()),
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                scanCallback,
            )
            handler.postDelayed(scanTimeout, 15_000)
        } catch (_: SecurityException) {
            scanActive = false
            AutoLog.log("ble", "scan start denied")
            if (autoReconnectEnabled) {
                autoReconnectEnabled = false
                emit("{\"kind\":\"error\",\"message\":\"Bluetooth permission is required to find the phone.\"}")
            } else emit("{\"kind\":\"error\",\"message\":\"Bluetooth permission is required to find the phone.\"}")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onScanResult(callbackType, result) }
                return
            }
            if (!scanActive) return
            stopScan()
            AutoLog.log("ble", "phone found; connecting")
            connect(result.device)
        }
        override fun onScanFailed(errorCode: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onScanFailed(errorCode) }
                return
            }
            if (!scanActive) return
            stopScan()
            AutoLog.log("ble", "scan failed ($errorCode)")
            if (autoReconnectEnabled) scheduleReconnect("Bluetooth scan failed. Retrying…")
            else emit("{\"kind\":\"error\",\"message\":\"Bluetooth scan failed ($errorCode).\"}")
        }
    }

    private fun connect(device: BluetoothDevice) {
        try {
            bleGeneration++
            AutoLog.log("ble", "connectGatt start (gen=$bleGeneration)")
            val previousConnection = gatt
            gatt = null
            clearConnectionState()
            previousConnection?.let { closeGattSafely(it, disconnect = true) }
            val connection = if (Build.VERSION.SDK_INT >= 23) device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                else device.connectGatt(context, false, callback)
            if (connection == null) {
                if (autoReconnectEnabled) scheduleReconnect("Couldn't open a Bluetooth connection. Retrying…")
                else emit("{\"kind\":\"error\",\"message\":\"Couldn't open a Bluetooth connection.\"}")
                return
            }
            gatt = connection
            armStageTimeout(connection, "The phone did not finish connecting.", CONNECT_TIMEOUT_MS)
        } catch (_: SecurityException) {
            if (autoReconnectEnabled) scheduleReconnect("Nearby-device access was denied. Retrying after permission is restored…")
            else emit("{\"kind\":\"error\",\"message\":\"Allow Nearby devices to connect to the phone.\"}")
        }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(connection: BluetoothGatt, statusCode: Int, newState: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onConnectionStateChange(connection, statusCode, newState) }
                return
            }
            if (gatt !== connection) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) closeGattSafely(connection)
                return
            }
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                cancelStageTimeout()
                AutoLog.log("ble", "connected status=$statusCode")
                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    connectionFailed(connection, "Couldn't connect to the phone.")
                    return
                }
                cancelReconnect()
                serviceDiscoveryStarted = false
                try {
                    armStageTimeout(connection, "Phone MTU negotiation timed out.", MTU_TIMEOUT_MS) {
                        discoverServices(connection)
                    }
                    if (!connection.requestMtu(512)) {
                        cancelStageTimeout()
                        discoverServices(connection)
                    }
                } catch (_: SecurityException) {
                    cancelStageTimeout()
                    discoverServices(connection)
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (gatt === connection) {
                    cancelStageTimeout()
                    AutoLog.log("ble", "disconnected status=$statusCode")
                    gatt = null
                    clearConnectionState()
                    closeGattSafely(connection)
                    if (autoReconnectEnabled) scheduleReconnect("Phone disconnected. Reconnecting…")
                    else emit("{\"kind\":\"player\",\"connected\":false,\"message\":\"phone disconnected.\"}")
                } else closeGattSafely(connection)
            }
        }

        override fun onMtuChanged(connection: BluetoothGatt, mtu: Int, statusCode: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onMtuChanged(connection, mtu, statusCode) }
                return
            }
            if (gatt !== connection) return
            AutoLog.log("ble", "mtu=$mtu status=$statusCode")
            if (!serviceDiscoveryStarted) cancelStageTimeout()
            discoverServices(connection)
        }

        override fun onServicesDiscovered(connection: BluetoothGatt, statusCode: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onServicesDiscovered(connection, statusCode) }
                return
            }
            if (gatt !== connection) return
            cancelStageTimeout()
            AutoLog.log("ble", "services discovered status=$statusCode")
            if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                connectionFailed(connection, "Couldn't open the phone music bridge.")
                return
            }
            val service = connection.getService(BridgeProtocol.SERVICE_UUID)
            auth = service?.getCharacteristic(BridgeProtocol.AUTH_UUID)
            command = service?.getCharacteristic(BridgeProtocol.COMMAND_UUID)
            state = service?.getCharacteristic(BridgeProtocol.STATE_UUID)
            val pairingPin = pendingPin
            if (auth == null || command == null || state == null || pairingPin == null) {
                connectionFailed(connection, "The phone bridge sent an incomplete setup response.")
                return
            }
            authWritePending = true
            armStageTimeout(connection, "Phone pairing timed out.", AUTH_TIMEOUT_MS)
            writeCharacteristic(connection, auth!!, pairingPin.toByteArray())
        }

        override fun onCharacteristicWrite(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, statusCode: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onCharacteristicWrite(connection, characteristic, statusCode) }
                return
            }
            if (gatt !== connection) return
            if (characteristic.uuid == BridgeProtocol.AUTH_UUID && authWritePending) {
                cancelStageTimeout()
                authWritePending = false
                AutoLog.log("ble", "auth write status=$statusCode")
                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    autoReconnectEnabled = false
                    connectionFailed(connection, "Pairing code did not match. Check the phone and try again.", retry = false)
                    return
                }
                pendingPin?.let { context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).edit().putString("tablet_pairing_pin", it).apply() }
                enableUpdates(connection)
            } else if (characteristic.uuid == BridgeProtocol.COMMAND_UUID) {
                cancelStageTimeout()
                commandWriteActive = false
                if (gatt !== connection) return
                val finished = commands.pollFirst()
                AutoLog.log("ble", "command write done ${finished?.let(::labelOf) ?: "?"} status=$statusCode")
                if (statusCode != BluetoothGatt.GATT_SUCCESS) {
                    fail("The phone did not receive the music request. Try again.")
                    handler.post(::writeNextCommand)
                    return
                }
                writeNextCommand()
            }
        }

        override fun onDescriptorWrite(connection: BluetoothGatt, descriptor: BluetoothGattDescriptor, statusCode: Int) {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                handler.post { onDescriptorWrite(connection, descriptor, statusCode) }
                return
            }
            if (gatt !== connection) return
            if (descriptor.uuid == BridgeProtocol.CCCD_UUID) {
                cancelStageTimeout()
                AutoLog.log("ble", "subscribe status=$statusCode")
                if (statusCode == BluetoothGatt.GATT_SUCCESS) {
                    connectionReady = true
                    autoReconnectEnabled = true
                    reconnectAttempt = 0
                    cancelReconnect()
                    emit("{\"kind\":\"player\",\"connected\":true,\"message\":\"phone paired.\"}")
                    state?.let { readCharacteristic(connection, it) }
                } else connectionFailed(connection, "Couldn't subscribe to music updates.")
            }
        }

        override fun onCharacteristicRead(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, statusCode: Int) {
            if (statusCode == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BridgeProtocol.STATE_UUID) {
                characteristic.value?.let { deliverIncoming(connection, it) }
            }
        }

        override fun onCharacteristicRead(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, statusCode: Int) {
            if (statusCode == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BridgeProtocol.STATE_UUID) {
                deliverIncoming(connection, value)
            }
        }

        override fun onCharacteristicChanged(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == BridgeProtocol.STATE_UUID) characteristic.value?.let { deliverIncoming(connection, it) }
        }

        override fun onCharacteristicChanged(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (characteristic.uuid == BridgeProtocol.STATE_UUID) deliverIncoming(connection, value)
        }
    }

    private fun deliverIncoming(connection: BluetoothGatt, bytes: ByteArray) {
        val copy = bytes.copyOf()
        handler.post {
            if (!closed && gatt === connection) handleIncoming(copy)
        }
    }

    private fun handleIncoming(bytes: ByteArray) {
        BridgeProtocol.parseBinaryTransferStart(bytes)?.let { (transferId, kind) ->
            val now = SystemClock.elapsedRealtime()
            binaryTransferKinds.entries.removeAll { now - it.value.second > TRANSFER_TIMEOUT_MS }
            if (binaryTransferKinds.size >= MAX_ACTIVE_TRANSFERS && transferId !in binaryTransferKinds) {
                binaryTransferKinds.remove(binaryTransferKinds.keys.firstOrNull())
            }
            binaryTransferKinds[transferId] = kind to now
            return
        }
        if (bytes.size >= BINARY_FRAGMENT_HEADER_BYTES &&
            bytes[0] == BINARY_FRAGMENT_MAGIC_1 &&
            bytes[1] == BINARY_FRAGMENT_MAGIC_2 &&
            bytes[2] == BINARY_FRAGMENT_VERSION
        ) {
            val transferId = ((bytes[3].toInt() and 0xff) shl 8) or (bytes[4].toInt() and 0xff)
            val part = ((bytes[5].toInt() and 0xff) shl 8) or (bytes[6].toInt() and 0xff)
            val total = ((bytes[7].toInt() and 0xff) shl 8) or (bytes[8].toInt() and 0xff)
            acceptFragment(
                "bin-$transferId",
                part,
                total,
                bytes.copyOfRange(BINARY_FRAGMENT_HEADER_BYTES, bytes.size),
                binaryTransferKinds[transferId]?.first.orEmpty(),
            )
            return
        }
        val payload = bytes.toString(Charsets.UTF_8)
        val packet = try { JSONObject(payload) } catch (_: Exception) { emit(payload); return }
        if (packet.optString("kind") == "player" && packet.optBoolean("statusOnly")) return
        if (packet.optString("kind") != "fragment") {
            if (packet.optString("kind") == "driverCommand") clearIncomingTransfers()
            emit(payload)
            return
        }

        val transferId = packet.optString("transferId")
        val part = packet.optInt("part", -1)
        val total = packet.optInt("parts", -1)
        if (transferId.isBlank() || total !in 1..MAX_TRANSFER_PARTS || part !in 0 until total) return
        val chunk = try { Base64.decode(packet.optString("data"), Base64.DEFAULT) } catch (_: Exception) { return }
        acceptFragment("json-$transferId", part, total, chunk, packet.optString("transferKind"))
    }

    private fun acceptFragment(transferId: String, part: Int, total: Int, chunk: ByteArray, kind: String = "") {
        if (total !in 1..MAX_TRANSFER_PARTS || part !in 0 until total || chunk.isEmpty()) return
        var recoveryKind: String? = null
        val complete = synchronized(incomingTransfers) {
            if (incomingTransfers[transferId]?.let { it.total != total || it.kind != kind } != false) {
                incomingTransfers.remove(transferId)?.let {
                    handler.removeCallbacks(it.timeout)
                    recoveryKind = it.kind
                    AutoLog.log("ble", "transfer restarted ${it.kind} id=${transferId.take(16)}")
                }
                if (incomingTransfers.size >= MAX_ACTIVE_TRANSFERS) {
                    val oldest = incomingTransfers.entries.firstOrNull()
                    if (oldest != null) {
                        handler.removeCallbacks(oldest.value.timeout)
                        incomingTransfers.remove(oldest.key)
                        recoveryKind = oldest.value.kind
                        AutoLog.log("ble", "transfer evicted ${oldest.value.kind} id=${oldest.key.take(16)}")
                    }
                }
                val token = ++incomingTransferSequence
                val timeout = Runnable {
                    val expired = synchronized(incomingTransfers) {
                        val transfer = incomingTransfers[transferId]
                        if (transfer?.token == token) incomingTransfers.remove(transferId) != null else false
                    }
                    if (expired) {
                        AutoLog.log("ble", "transfer timeout $kind id=${transferId.take(16)} total=$total")
                        if (kind in setOf("playerArtwork", "karaoke")) {
                            emit(
                                JSONObject()
                                    .put("kind", "transferRecoveryNeeded")
                                    .put("transferKind", kind)
                                    .toString(),
                            )
                        }
                    }
                }
                incomingTransfers[transferId] = IncomingTransfer(kind, token, total, arrayOfNulls(total), timeout)
                AutoLog.log("ble", "transfer start $kind parts=$total id=${transferId.take(16)}")
                handler.postDelayed(timeout, TRANSFER_TIMEOUT_MS)
            }
            val transfer = incomingTransfers[transferId] ?: return@synchronized null
            if (transfer.parts[part] == null) transfer.receivedBytes += chunk.size
            if (transfer.receivedBytes > MAX_TRANSFER_BYTES) {
                incomingTransfers.remove(transferId)
                handler.removeCallbacks(transfer.timeout)
                recoveryKind = transfer.kind
                AutoLog.log("ble", "transfer too large ${transfer.kind} id=${transferId.take(16)} (${transfer.receivedBytes}B)")
                return@synchronized null
            }
            transfer.parts[part] = chunk
            if (transfer.parts.all { it != null }) {
                incomingTransfers.remove(transferId)
                handler.removeCallbacks(transfer.timeout)
                val bytes = ByteArrayOutputStream().apply {
                    transfer.parts.forEach { write(requireNotNull(it)) }
                }.toByteArray()
                AutoLog.log("ble", "transfer done ${transfer.kind.ifBlank { "json" }} id=${transferId.take(16)} parts=$total ${bytes.size}B")
                bytes
            } else null
        }
        recoveryKind?.takeIf { it == "playerArtwork" || it == "karaoke" }?.let(::requestTransferRecovery)
        complete?.let { completedBytes ->
            val completedPayload = completedBytes.toString(Charsets.UTF_8)
            val completedPacket = runCatching { JSONObject(completedPayload) }.getOrNull()
            if (completedPacket?.optString("kind") == "driverCommand") clearIncomingTransfers()
            emit(completedPayload)
        }
    }

    private fun requestTransferRecovery(kind: String) {
        AutoLog.log("ble", "request recovery $kind")
        emit(
            JSONObject()
                .put("kind", "transferRecoveryNeeded")
                .put("transferKind", kind)
                .toString(),
        )
    }

    private fun clearIncomingTransfers() {
        synchronized(incomingTransfers) {
            incomingTransfers.values.forEach { handler.removeCallbacks(it.timeout) }
            incomingTransfers.clear()
        }
        binaryTransferKinds.clear()
    }

    private fun discoverServices(connection: BluetoothGatt) {
        if (serviceDiscoveryStarted || gatt !== connection) return
        try {
            if (!connection.discoverServices()) {
                connectionFailed(connection, "Couldn't start phone service discovery.")
                return
            }
            serviceDiscoveryStarted = true
            armStageTimeout(connection, "Phone service discovery timed out.", DISCOVERY_TIMEOUT_MS)
        } catch (_: SecurityException) {
            connectionFailed(connection, "Bluetooth access was denied.")
        }
    }

    private fun enableUpdates(connection: BluetoothGatt) {
        val characteristic = state ?: return connectionFailed(connection, "Music status is unavailable.")
        try {
            if (!connection.setCharacteristicNotification(characteristic, true)) {
                connectionFailed(connection, "Couldn't enable music updates.")
                return
            }
            val descriptor = characteristic.getDescriptor(BridgeProtocol.CCCD_UUID)
                ?: return connectionFailed(connection, "Music status updates are unavailable.")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            armStageTimeout(connection, "Music update subscription timed out.", SUBSCRIPTION_TIMEOUT_MS)
            if (!connection.writeDescriptor(descriptor)) {
                connectionFailed(connection, "Couldn't subscribe to music updates.")
            }
        } catch (_: SecurityException) {
            connectionFailed(connection, "Allow Bluetooth access to finish pairing.")
        }
    }

    fun send(bytes: ByteArray): Boolean {
        val label = labelOf(bytes)
        if (closed || !connectionReady || gatt == null || command == null) {
            AutoLog.log("ble", "send $label refused: not connected")
            emit("{\"kind\":\"error\",\"message\":\"Connect the phone to control music.\"}")
            return false
        }
        if (commands.size >= MAX_PENDING_COMMANDS) {
            AutoLog.log("ble", "send $label refused: ${commands.size} pending")
            fail("The phone is still handling your requests. Please wait a moment.")
            return false
        }
        AutoLog.log("ble", "send $label (${bytes.size}B, pending=${commands.size + 1})")
        commands.addLast(bytes)
        return writeNextCommand()
    }

    private fun writeNextCommand(): Boolean {
        val connection = gatt ?: return false
        if (commandWriteActive) {
            AutoLog.log("ble", "write busy; command waits")
            return true
        }
        val next = commands.peekFirst() ?: return false
        val characteristic = command ?: return false
        commandWriteActive = true
        armStageTimeout(connection, "The phone did not confirm the music request.", COMMAND_TIMEOUT_MS)
        AutoLog.log("ble", "write start ${labelOf(next)} (${next.size}B, queue=${commands.size})")
        return writeCharacteristic(connection, characteristic, next)
    }

    @Suppress("DEPRECATION")
    private fun writeCharacteristic(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic, bytes: ByteArray): Boolean {
        try {
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            characteristic.value = bytes
            if (!connection.writeCharacteristic(characteristic)) {
                if (characteristic.uuid == BridgeProtocol.COMMAND_UUID) {
                    AutoLog.log("ble", "write REFUSED ${labelOf(bytes)} (${bytes.size}B, queue=${commands.size})")
                    cancelStageTimeout()
                    commandWriteActive = false
                    commands.pollFirst()
                    fail("Couldn't send the music request.")
                    handler.post(::writeNextCommand)
                    return false
                }
                if (characteristic.uuid == BridgeProtocol.AUTH_UUID) {
                    AutoLog.log("ble", "auth write refused")
                    authWritePending = false
                    connectionFailed(connection, "Couldn't send the phone pairing code.")
                } else {
                    AutoLog.log("ble", "descriptor write refused")
                    fail("Couldn't send the music request.")
                }
                return false
            }
            return true
        } catch (_: SecurityException) {
            AutoLog.log("ble", "write denied by security (${if (characteristic.uuid == BridgeProtocol.COMMAND_UUID) "command" else "other"})")
            if (characteristic.uuid == BridgeProtocol.COMMAND_UUID) {
                cancelStageTimeout()
                commandWriteActive = false
                commands.pollFirst()
                fail("Bluetooth access was denied.")
                handler.post(::writeNextCommand)
            } else if (characteristic.uuid == BridgeProtocol.AUTH_UUID) {
                authWritePending = false
                connectionFailed(connection, "Bluetooth access was denied.")
            } else fail("Bluetooth access was denied.")
            return false
        }
    }

    @Suppress("DEPRECATION")
    private fun readCharacteristic(connection: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        try { connection.readCharacteristic(characteristic) } catch (_: SecurityException) { }
    }

    private fun stopScan() {
        handler.removeCallbacks(scanTimeout)
        if (!scanActive) return
        scanActive = false
        try { adapter?.bluetoothLeScanner?.stopScan(scanCallback) } catch (_: SecurityException) { }
    }

    private fun scheduleReconnect(message: String) {
        handler.post {
            if (!autoReconnectEnabled || pendingPin.isNullOrBlank() || reconnectRunnable != null) return@post
            if (!hasPermission(Manifest.permission.BLUETOOTH_SCAN) || !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
                autoReconnectEnabled = false
                emit("{\"kind\":\"error\",\"message\":\"Allow Nearby devices for Ride Companion, then reconnect.\"}")
                return@post
            }

            emit(JSONObject().put("kind", "player").put("connected", false).put("message", message).toString())
            val delayMs = RECONNECT_DELAYS_MS[reconnectAttempt.coerceAtMost(RECONNECT_DELAYS_MS.lastIndex)]
            AutoLog.log("ble", "reconnect in ${delayMs}ms: $message")
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(RECONNECT_DELAYS_MS.lastIndex)
            reconnectRunnable = Runnable {
                reconnectRunnable = null
                if (autoReconnectEnabled) startScan()
            }.also { handler.postDelayed(it, delayMs) }
        }
    }

    private fun cancelReconnect() {
        reconnectRunnable?.let(handler::removeCallbacks)
        reconnectRunnable = null
    }

    private fun clearConnectionState() {
        AutoLog.log("ble", "clear connection state (pending=${commands.size})")
        cancelStageTimeout()
        command = null
        state = null
        auth = null
        commands.clear()
        commandWriteActive = false
        connectionReady = false
        authWritePending = false
        serviceDiscoveryStarted = false
        clearIncomingTransfers()
    }

    private fun connectionFailed(connection: BluetoothGatt, message: String, retry: Boolean = true) {
        if (gatt !== connection) {
            closeGattSafely(connection)
            return
        }
        cancelStageTimeout()
        gatt = null
        clearConnectionState()
        closeGattSafely(connection, disconnect = true)
        AutoLog.log("ble", "connection failed: $message (retry=$retry auto=$autoReconnectEnabled)")
        if (retry && autoReconnectEnabled) scheduleReconnect("$message Retrying…") else fail(message)
    }

    @SuppressLint("MissingPermission")
    private fun closeGattSafely(connection: BluetoothGatt, disconnect: Boolean = false) {
        if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) return
        try {
            if (disconnect) connection.disconnect()
            connection.close()
        } catch (_: SecurityException) { }
    }

    private fun hasPermission(permission: String): Boolean =
        Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun armStageTimeout(
        connection: BluetoothGatt,
        message: String,
        timeoutMs: Long,
        onTimeout: (() -> Unit)? = null,
    ) {
        cancelStageTimeout()
        val generation = ++stageTimeoutGeneration
        val timeout = Runnable {
            if (generation != stageTimeoutGeneration || gatt !== connection) return@Runnable
            stageTimeout = null
            if (onTimeout != null) {
                AutoLog.log("ble", "stage timeout: $message")
                onTimeout()
            } else connectionFailed(connection, message)
        }
        stageTimeout = timeout
        handler.postDelayed(timeout, timeoutMs)
    }

    private fun cancelStageTimeout() {
        stageTimeoutGeneration++
        stageTimeout?.let(handler::removeCallbacks)
        stageTimeout = null
    }

    private fun labelOf(bytes: ByteArray): String = runCatching {
        JSONObject(String(bytes, Charsets.UTF_8)).optString("action").ifBlank { "command" }
    }.getOrDefault("command")

    private fun fail(message: String) {
        AutoLog.log("ble", "fail: $message")
        emit("{\"kind\":\"error\",\"message\":\"${message.replace("\"", "'")}\"}")
    }
    private fun emit(payload: String) = handler.post {
        if (closed) return@post
        val tagged = runCatching {
            JSONObject(payload).put("bleGeneration", bleGeneration).toString()
        }.getOrDefault(payload)
        onState(tagged)
    }

    fun close() {
        AutoLog.log("ble", "close")
        closed = true
        autoReconnectEnabled = false
        cancelStageTimeout()
        cancelReconnect()
        stopScan()
        synchronized(incomingTransfers) {
            incomingTransfers.values.forEach { handler.removeCallbacks(it.timeout) }
            incomingTransfers.clear()
        }
        val previousConnection = gatt
        gatt = null
        previousConnection?.let { closeGattSafely(it, disconnect = true) }
        clearConnectionState()
    }

    companion object {
        private const val MAX_TRANSFER_PARTS = 2_048
        private const val MAX_PENDING_COMMANDS = 12
        private const val MAX_ACTIVE_TRANSFERS = 4
        private const val MAX_TRANSFER_BYTES = 160 * 1024
        private const val TRANSFER_TIMEOUT_MS = 30_000L
        private const val CONNECT_TIMEOUT_MS = 8_000L
        private const val MTU_TIMEOUT_MS = 4_000L
        private const val DISCOVERY_TIMEOUT_MS = 8_000L
        private const val AUTH_TIMEOUT_MS = 8_000L
        private const val SUBSCRIPTION_TIMEOUT_MS = 8_000L
        private const val COMMAND_TIMEOUT_MS = 8_000L
        private const val BINARY_FRAGMENT_MAGIC_1: Byte = 0x52
        private const val BINARY_FRAGMENT_MAGIC_2: Byte = 0x43
        private const val BINARY_FRAGMENT_VERSION: Byte = 0x01
        private const val BINARY_FRAGMENT_HEADER_BYTES = 9
        private val RECONNECT_DELAYS_MS = longArrayOf(500L, 1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
    }
}
