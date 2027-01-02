package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class JamRow(val id: String, val title: String, val artist: String, val avatar: String, val votes: Int, val mine: Boolean)

data class TabletJam(
    val generation: Int, val faces: List<String>, val face: String,
    val requests: List<JamRow>, val picks: List<JamRow>, val results: List<JamRow>,
    val loading: Boolean, val send: (String, String) -> Unit,
)

@Composable
internal fun TabletJamDialog(jam: TabletJam, qr: ImageBitmap?, language: String, connected: Boolean, close: () -> Unit) {
    val es = language.startsWith("es")
    fun label(en: String, spanish: String) = if (es) spanish else en
    var query by remember(jam.generation) { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf(label("Requests", "Pedidos"), label("Group picks", "Sugerencias"), label("Search", "Buscar"))
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.94f).fillMaxHeight(.94f), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Car Jam",
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    if (!connected) Text(label("Reconnecting to phone…", "Reconectando al teléfono…"),
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = close) { Text(label("Done", "Cerrar")) }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    LazyColumn(Modifier.width(176.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (qr != null) item {
                            Image(qr, label("Join Car Jam", "Unirse a Car Jam"),
                                Modifier.size(156.dp).background(QrCodeSurface, MaterialTheme.shapes.medium).padding(7.dp))
                            Text(label("Scan or use this screen", "Escanea o usa la pantalla"),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        item {
                            Text(
                                label("Tablet avatar", "Avatar de la tableta"),
                                Modifier.padding(top = 10.dp).semantics { heading() },
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        items(jam.faces.chunked(3)) { icons ->
                            Row {
                                icons.forEach { icon ->
                                    val isMine = jam.face == icon
                                    TextButton(onClick = { jam.send("avatar", jam.faces.indexOf(icon).toString()) },
                                        modifier = Modifier
                                            .size(52.dp)
                                            .semantics { selected = isMine },
                                        contentPadding = PaddingValues(0.dp),
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.textButtonColors(containerColor =
                                            if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    ) { Text(icon, style = MaterialTheme.typography.titleLarge) }
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        PrimaryTabRow(
                            selectedTabIndex = tab,
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            tabs.forEachIndexed { i, name ->
                                Tab(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    text = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                        if (tab == 2) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(query, { query = it.take(100) }, Modifier.weight(1f),
                                    singleLine = true, label = { Text(label("Shared search", "Búsqueda compartida")) })
                                TextButton(onClick = { jam.send("search", query) },
                                    enabled = connected && query.isNotBlank() && !jam.loading) { Text(label("Go", "Ir")) }
                            }
                        }
                        Text(when (tab) {
                            0 -> label("This ride, including played songs. Hearts guide suggestions.", "Incluye canciones reproducidas. Los votos guían las sugerencias.")
                            1 -> label("More from artists your group requested", "Más de los artistas pedidos")
                            else -> label("Everyone in this Jam can see this search.", "Todos pueden ver esta búsqueda.")
                        }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                        val rows = when (tab) { 0 -> jam.requests; 1 -> jam.picks; else -> jam.results }
                        if (tab == 2 && jam.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else if (rows.isEmpty()) Text(label("Search for a song to get started.", "Busca una canción para comenzar."))
                        key(tab) {
                            LazyColumn(Modifier.weight(1f)) {
                                items(rows) { song ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (tab == 0) Text(song.avatar, Modifier.padding(end = 8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (tab == 0) {
                                            TextButton(onClick = { jam.send(if (song.mine) "unvote" else "vote", song.id) }) {
                                                Text((if (song.mine) "♥ " else "♡ ") + song.votes)
                                            }
                                        } else {
                                            val added = jam.requests.any { it.id == song.id }
                                            TextButton(enabled = connected && !added, onClick = { jam.send("queue", song.id) }) {
                                                Text(if (added) "✓" else label("Request", "Pedir"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
