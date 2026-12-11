package app.raddio.core.util

import app.raddio.core.model.Phase

data class Machine(val phase: Phase = Phase.Idle, val requestId: Long = 0, val stationId: String? = null)

sealed interface PlayEvent {
    data class Play(val stationId: String) : PlayEvent
    data object Ready : PlayEvent
    data object Buffering : PlayEvent
    data object Pause : PlayEvent
    data object Timeout : PlayEvent
    data object Fail : PlayEvent
    data object FocusLost : PlayEvent
    data object Timer : PlayEvent
    data object Retry : PlayEvent
}

data class Tagged(val requestId: Long?, val event: PlayEvent)

fun reduce(machine: Machine, event: PlayEvent): Machine = when (event) {
    is PlayEvent.Play -> machine.copy(phase = Phase.Connecting, requestId = machine.requestId + 1, stationId = event.stationId)
    PlayEvent.Ready -> if (machine.phase == Phase.Connecting || machine.phase == Phase.Buffering) {
        machine.copy(phase = Phase.Playing)
    } else machine
    PlayEvent.Buffering -> if (machine.phase == Phase.Connecting || machine.phase == Phase.Playing) {
        machine.copy(phase = Phase.Buffering)
    } else machine
    PlayEvent.Pause, PlayEvent.FocusLost -> if (machine.phase == Phase.Idle) machine else machine.copy(phase = Phase.Paused)
    PlayEvent.Timeout -> if (machine.phase == Phase.Connecting || machine.phase == Phase.Buffering) {
        machine.copy(phase = Phase.Error)
    } else machine
    PlayEvent.Fail -> if (
        machine.phase == Phase.Connecting || machine.phase == Phase.Buffering || machine.phase == Phase.Playing
    ) machine.copy(phase = Phase.Error) else machine
    PlayEvent.Timer -> if (
        machine.phase == Phase.Playing || machine.phase == Phase.Buffering || machine.phase == Phase.Connecting
    ) machine.copy(phase = Phase.Paused) else machine
    PlayEvent.Retry -> if (machine.phase == Phase.Error && machine.stationId != null) {
        machine.copy(phase = Phase.Connecting, requestId = machine.requestId + 1)
    } else machine
}

fun applyPlay(machine: Machine, tagged: Tagged): Machine {
    if (tagged.requestId != null && tagged.requestId != machine.requestId) return machine
    return reduce(machine, tagged.event)
}

class SleepTimer(private val clock: () -> Long, private val onFire: () -> Unit) {
    var deadline: Long? = null
        private set

    fun setMinutes(minutes: Int?) {
        deadline = minutes?.let { clock() + it * 60_000L }
    }

    fun cancel() {
        deadline = null
    }

    fun tick() {
        val due = deadline ?: return
        if (clock() >= due) {
            deadline = null
            onFire()
        }
    }
}
