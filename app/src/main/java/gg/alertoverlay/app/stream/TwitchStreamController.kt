package gg.alertoverlay.app.stream

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TwitchStreamStatus { IDLE, PREPARING, LIVE, ERROR }

data class TwitchStreamState(
    val status: TwitchStreamStatus = TwitchStreamStatus.IDLE,
    val message: String? = null
) {
    val active: Boolean get() = status == TwitchStreamStatus.PREPARING ||
        status == TwitchStreamStatus.LIVE
}

/** Estado em processo compartilhado entre o servico e a tela. */
object TwitchStreamController {
    private val _state = MutableStateFlow(TwitchStreamState())
    val state: StateFlow<TwitchStreamState> = _state.asStateFlow()

    fun update(status: TwitchStreamStatus, message: String? = null) {
        _state.value = TwitchStreamState(status, message)
    }

    fun reset() {
        _state.value = TwitchStreamState()
    }
}
