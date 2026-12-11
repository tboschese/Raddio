package app.raddio.core.model

import java.util.Locale

enum class UiLang { PT, EN }

fun systemUiLang(locale: Locale = Locale.getDefault()): UiLang =
    if (locale.language.equals("en", ignoreCase = true)) UiLang.EN else UiLang.PT

fun GenreKey.uiLabel(lang: UiLang = UiLang.PT): String = when (lang) {
    UiLang.PT -> label
    UiLang.EN -> when (this) {
        GenreKey.POP -> "Pop"
        GenreKey.ROCK -> "Rock"
        GenreKey.ELECTRONIC -> "Electronic"
        GenreKey.JAZZ -> "Jazz"
        GenreKey.BRAZIL -> "Brazilian"
        GenreKey.CLASSICAL -> "Classical"
        GenreKey.HIPHOP -> "Hip-hop"
        GenreKey.SOUL -> "Soul & R&B"
        GenreKey.INDIE -> "Indie"
        GenreKey.AMBIENT -> "Ambient"
        GenreKey.RETRO -> "80s/90s"
        GenreKey.REGGAE -> "Reggae"
    }
}
