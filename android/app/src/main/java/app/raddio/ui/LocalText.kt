package app.raddio.ui

import androidx.compose.runtime.staticCompositionLocalOf
import app.raddio.core.model.UiLang
import app.raddio.core.util.InterfaceText

val LocalText = staticCompositionLocalOf { InterfaceText(UiLang.PT) }
