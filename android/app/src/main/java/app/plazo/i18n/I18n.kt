package app.plazo.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Idioma de la app. "auto" sigue el del móvil: catalán, inglés o, en cualquier otro caso, español. */
object I18n {
    val OPTIONS = listOf("auto", "es", "ca", "en")

    @Volatile
    var setting: String = "auto"
        private set

    val language: String
        get() = (if (setting == "auto") Locale.getDefault().language else setting).takeIf { it == "ca" || it == "en" } ?: "es"

    val locale: Locale
        get() = when (language) {
            "ca" -> Locale("ca", "ES")
            "en" -> Locale("en", "GB")
            else -> Locale("es", "ES")
        }

    fun load(context: Context) {
        setting = prefs(context).getString("language", "auto") ?: "auto"
    }

    fun save(context: Context, value: String) {
        prefs(context).edit().putString("language", value).apply()
        setting = value
    }

    /** Aplica el idioma también a los componentes de Android, como el selector de fechas. */
    fun wrap(context: Context): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        return context.createConfigurationContext(configuration)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
}

/** Traduce un texto escrito en español. Si falta la traducción, lo deja en español. */
fun tr(text: String, vararg values: Any): String {
    val pair = TEXTS[text]
    val translated = when (I18n.language) {
        "ca" -> pair?.first
        "en" -> pair?.second
        else -> null
    } ?: text
    return fill(translated, values)
}

/** Sustituye {0}, {1}… de una sola pasada, para que un dato que contenga "{1}" no se altere. */
internal fun fill(text: String, values: Array<out Any>): String =
    Regex("\\{(\\d)\\}").replace(text) { match -> values.getOrNull(match.groupValues[1].toInt())?.toString() ?: match.value }
