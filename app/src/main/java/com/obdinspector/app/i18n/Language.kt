package com.obdinspector.app.i18n

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Lang(val code: String, val nativeName: String) {
    ES("es", "Español"),
    EN("en", "English"),
}

/**
 * Idioma de la app. Es un estado de Compose: al cambiarlo, todas las pantallas que leen textos
 * con tr() se redibujan al momento, sin reiniciar la app ni tocar la conexión con el adaptador.
 * Los textos que se generan fuera de la interfaz (conclusiones, informe) también usan tr(),
 * así que salen en el idioma activo en el momento de generarlos.
 */
object AppLanguage {
    private const val PREFS = "settings"
    private const val KEY = "lang"

    var current by mutableStateOf(Lang.ES)
        private set

    fun load(context: Context) {
        val code = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        current = Lang.entries.firstOrNull { it.code == code } ?: Lang.ES
    }

    fun save(context: Context, lang: Lang) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang.code).apply()
        current = lang
    }
}

/** Devuelve el texto en el idioma activo. */
fun tr(es: String, en: String): String = if (AppLanguage.current == Lang.EN) en else es
