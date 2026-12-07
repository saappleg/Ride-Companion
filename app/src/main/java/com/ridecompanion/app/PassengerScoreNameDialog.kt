package com.ridecompanion.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast

internal object PassengerScoreNameDialog {
    private const val FIRST_NAME_ID = android.R.id.text1
    private const val LAST_INITIAL_ID = android.R.id.text2

    fun captureDraft(dialog: AlertDialog?): Bundle? = dialog?.let {
        Bundle().apply {
            putString("first_name", it.findViewById<EditText>(FIRST_NAME_ID)?.text?.toString())
            putString("last_initial", it.findViewById<EditText>(LAST_INITIAL_ID)?.text?.toString())
        }
    }

    fun show(activity: Activity, savedDraft: Bundle? = null, onName: (String) -> Unit): AlertDialog {
        val spanish = activity.getSharedPreferences(BridgeProtocol.PREFS, Activity.MODE_PRIVATE)
            .getString("passenger_language", "en") == "es"
        val firstName = EditText(activity).apply {
            id = FIRST_NAME_ID
            hint = if (spanish) "Nombre" else "First name"
            contentDescription = hint
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            imeOptions = EditorInfo.IME_ACTION_NEXT
            filters = arrayOf(InputFilter.LengthFilter(18))
            isSingleLine = true
            minHeight = dp(activity, 54)
            setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8))
            PassengerDisplaySettings.styleTextInput(activity, this)
            setText(savedDraft?.getString("first_name").orEmpty())
        }
        val lastInitial = EditText(activity).apply {
            id = LAST_INITIAL_ID
            hint = if (spanish) "Inicial del apellido" else "Last initial"
            contentDescription = hint
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            imeOptions = EditorInfo.IME_ACTION_DONE
            filters = arrayOf(InputFilter.LengthFilter(1))
            isSingleLine = true
            minHeight = dp(activity, 54)
            setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 12), dp(activity, 8))
            PassengerDisplaySettings.styleTextInput(activity, this)
            setText(savedDraft?.getString("last_initial").orEmpty())
        }
        val fields = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 24), dp(activity, 4), dp(activity, 24), 0)
            addView(firstName, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(lastInitial, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(activity, 10)
            })
        }
        val dialogTheme = if (PassengerDisplaySettings.isNightMode(activity)) {
            android.R.style.Theme_Material_Dialog_Alert
        } else android.R.style.Theme_Material_Light_Dialog_Alert
        val dialog = AlertDialog.Builder(activity, dialogTheme)
            .setTitle(if (spanish) "Agrega tu nombre a la tabla" else "Add your name to the high scores")
            .setMessage(if (spanish) {
                "Tu nombre y puntaje se mostrarán a futuros pasajeros en esta tableta compartida durante un máximo de ${PassengerLeaderboard.RETENTION_DAYS} días. Elige Jugar como invitado si prefieres no compartir tu nombre."
            } else {
                "Your first name and last initial will be visible to future riders on this shared tablet for up to ${PassengerLeaderboard.RETENTION_DAYS} days. Choose Play as Guest to keep your name private."
            })
            .setView(fields)
            .setPositiveButton(if (spanish) "Guardar" else "Save score", null)
            .setNegativeButton(if (spanish) "Jugar como invitado" else "Play as Guest", null)
            .create()

        var delivered = false
        fun submit(name: String) {
            if (delivered || activity.isFinishing || activity.isDestroyed) return
            delivered = true
            onName(name)
        }
        dialog.setOnCancelListener { submit("Guest") }
        dialog.setOnShowListener {
            dialog.window?.let(PassengerGameUi::applyFullscreen)
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = firstName.text.toString().trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                    .replace(Regex("[^\\p{L}\\p{M}'’\\-]"), "")
                val initial = lastInitial.text.toString().trim().firstOrNull()?.takeIf { it.isLetter() }
                if (name.isBlank() || name.none { it.isLetter() } || initial == null) {
                    Toast.makeText(
                        activity,
                        if (spanish) "Escribe tu nombre y la inicial de tu apellido." else "Enter your first name and last initial.",
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@setOnClickListener
                }
                submit("${name.take(18)} ${initial.uppercaseChar()}.")
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                submit("Guest")
                dialog.dismiss()
            }
        }
        dialog.show()
        lastInitial.setOnEditorActionListener { _, actionId, _ ->
            if (actionId != EditorInfo.IME_ACTION_DONE) false
            else {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                true
            }
        }
        return dialog
    }

    private fun dp(activity: Activity, value: Int) =
        (value * activity.resources.displayMetrics.density).toInt()
}
