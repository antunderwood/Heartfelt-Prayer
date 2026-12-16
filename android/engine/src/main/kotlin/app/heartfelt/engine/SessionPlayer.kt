package app.heartfelt.engine

/** Speaks text with the on-device voice. [onDone] fires only when the utterance finishes by itself, never after [stop]. */
interface Speaker {
    fun speak(text: String, onDone: () -> Unit)
    fun stop()
}

fun interface Cancelable { fun cancel() }

interface Scheduler {
    fun schedule(millis: Long, task: () -> Unit): Cancelable
}

enum class PlayerState { Idle, Speaking, Pausing, Paused, Finished }

/**
 * Drives a [SpokenSession] through a [Speaker] and a [Scheduler]. Pure Kotlin: the Android service
 * supplies TextToSpeech and a Handler. All calls must come from one thread (the main thread).
 * While playing, prayers advance by themselves. While paused, next and previous read that one prayer and then hold (paused) until play, which carries on from there. TextToSpeech cannot pause mid-sentence, so resuming repeats the utterance that was interrupted.
 */
class SessionPlayer(
    private val speaker: Speaker,
    private val scheduler: Scheduler,
    private val listener: (PlayerState, String?) -> Unit,
) {
    var state = PlayerState.Idle
        private set

    private var session: SpokenSession? = null
    private var items: List<SessionItem> = emptyList()
    private var index = 0
    private var title: String? = null
    /** The last text spoken, for a screen that shows it. It stays through pauses so the prayer stays visible; null only when no session is live. */
    var spoken: String? = null
        private set
    private var timer: Cancelable? = null
    /** Bumped on every transition so late callbacks from superseded utterances are ignored. */
    private var generation = 0
    private var resumeTo = PlayerState.Speaking
    /** True after next or previous pressed while paused: read this prayer, then stay paused instead of moving on. */
    private var holding = false

    fun start(session: SpokenSession) {
        halt()
        holding = false
        this.session = session
        load(session.next())
    }

    /** Speak a single message (not set up, empty) and finish. */
    fun startNotice(text: String) = start(SpokenSession(listOf { listOf(SessionItem.Speak(text, SpeechKind.Notice)) }, SessionSettings()))

    fun next() = step { session!!.next() }

    fun previous() = step { session!!.previous() }

    /** Move to another prayer and read it. If paused, it is read once and then held; if playing, playing carries on. */
    private fun step(unit: () -> List<SessionItem>?) {
        if (!active) return
        val wasPaused = state == PlayerState.Paused
        halt()
        holding = wasPaused
        load(unit())
    }

    fun pause() {
        if (state != PlayerState.Speaking && state != PlayerState.Pausing) return
        resumeTo = state
        halt()
        set(PlayerState.Paused)
    }

    fun resume() {
        if (state != PlayerState.Paused) return
        holding = false
        run()
    }

    fun stop() {
        halt()
        holding = false
        session = null
        items = emptyList()
        set(PlayerState.Idle, null)
    }

    private val active get() = session != null && state != PlayerState.Idle && state != PlayerState.Finished

    private fun halt() {
        generation++
        timer?.cancel(); timer = null
        speaker.stop()
    }

    private fun load(unit: List<SessionItem>?) {
        if (unit == null) {
            items = emptyList(); title = null
            set(PlayerState.Finished, null)
            return
        }
        items = unit
        index = 0
        title = unit.filterIsInstance<SessionItem.Speak>().firstOrNull()?.text
        run()
    }

    /** Execute the item at [index]; each branch schedules the step that follows. */
    private fun run() {
        val gen = ++generation
        if (index >= items.size) return load(session!!.next())
        when (val item = items[index]) {
            is SessionItem.Speak -> {
                spoken = item.text
                set(PlayerState.Speaking)
                speaker.speak(item.text) { if (gen == generation) { index++; run() } }
            }
            is SessionItem.Pause -> {
                if (holding) { index = items.size; return set(PlayerState.Paused) } // manual step: read once, then wait for play
                set(PlayerState.Pausing)
                timer = scheduler.schedule(item.millis) { if (gen == generation) { timer = null; index++; run() } }
            }
        }
    }

    private fun set(s: PlayerState, t: String? = title) {
        if (s == PlayerState.Idle || s == PlayerState.Finished) spoken = null
        state = s
        listener(s, t)
    }
}
