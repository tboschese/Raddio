package app.raddio.core.util

import app.raddio.core.model.UiLang
import app.raddio.core.model.systemUiLang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object UiLanguage {
    private val state = MutableStateFlow(systemUiLang())
    val flow: StateFlow<UiLang> = state.asStateFlow()

    fun current(): UiLang = state.value

    fun update(value: UiLang) {
        state.value = value
    }
}
