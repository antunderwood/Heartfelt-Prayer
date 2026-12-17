package app.heartfelt.engine

import kotlin.random.Random
import org.json.JSONObject

/** Per-device settings mirrored from the phone UI (src/lib/devicesettings.ts). */
data class DeviceSettings(
    val titlesOnly: Boolean = false,
    /** Show the sentence being read on the car screen (Auto shows only a line or two of it). */
    val carText: Boolean = false,
    val musicOn: Boolean = true,
    val musicShuffle: Boolean = false,
    val musicTrack: String = TRACKS.first(),
    /** Pray in a shuffled order whenever the order is not chosen explicitly (e.g. after today's reading). */
    val shufflePrayers: Boolean = false,
) {
    fun toSessionSettings(shuffle: Boolean = false) = SessionSettings(titlesOnly, shuffle)

    fun isOn(s: CarSetting) = when (s) {
        CarSetting.Words -> carText
        CarSetting.TitlesOnly -> titlesOnly
        CarSetting.Music -> musicOn
        CarSetting.MusicShuffle -> musicShuffle
        CarSetting.ShufflePrayers -> shufflePrayers
    }

    fun toggled(s: CarSetting) = when (s) {
        CarSetting.Words -> copy(carText = !carText)
        CarSetting.TitlesOnly -> copy(titlesOnly = !titlesOnly)
        CarSetting.Music -> copy(musicOn = !musicOn)
        CarSetting.MusicShuffle -> copy(musicShuffle = !musicShuffle)
        CarSetting.ShufflePrayers -> copy(shufflePrayers = !shufflePrayers)
    }

    /** The same shape the web sends, so the phone can read back what was changed in the car. */
    fun toJson(): String = JSONObject()
        .put("titlesOnly", titlesOnly).put("carText", carText).put("musicOn", musicOn)
        .put("musicShuffle", musicShuffle).put("musicTrack", musicTrack).put("shufflePrayers", shufflePrayers).toString()

    companion object {
        /** Bundled tracks, 1.m4a to 9.m4a, the same files the web player uses. */
        val TRACKS: List<String> = (1..9).map { "$it.m4a" }

        /** Anything unreadable or unknown falls back to the defaults, field by field. */
        fun parse(json: String?): DeviceSettings {
            val o = try { JSONObject(json ?: return DeviceSettings()) } catch (e: Exception) { return DeviceSettings() }
            return DeviceSettings(
                titlesOnly = o.optBoolean("titlesOnly", false),
                carText = o.optBoolean("carText", false),
                musicOn = o.optBoolean("musicOn", true),
                musicShuffle = o.optBoolean("musicShuffle", false),
                musicTrack = o.optString("musicTrack").takeIf { it in TRACKS } ?: TRACKS.first(),
                shufflePrayers = o.optBoolean("shufflePrayers", false),
            )
        }
    }
}

/** The switches offered on the car's own Settings screen. */
enum class CarSetting(val id: String, val label: String) {
    Words("words", "Show words being read"),
    TitlesOnly("titles", "Read titles only"),
    Music("music", "Music in the car"),
    MusicShuffle("shuffle", "Shuffle music"),
    ShufflePrayers("shuffleprayers", "Shuffle prayers"),
}

enum class FocusChange { Gain, Loss, LossTransient, LossTransientCanDuck }
enum class FocusAction { None, Pause, Resume }

/**
 * Calls and navigation prompts interrupt politely: pause on any loss, resume on gain, but only if
 * the interruption (not the person) paused us, and never after another app took focus for good.
 */
class FocusPolicy {
    private var pausedByFocus = false

    fun onChange(change: FocusChange, playing: Boolean): FocusAction = when (change) {
        FocusChange.Loss -> { pausedByFocus = false; if (playing) FocusAction.Pause else FocusAction.None }
        FocusChange.LossTransient, FocusChange.LossTransientCanDuck ->
            if (playing) { pausedByFocus = true; FocusAction.Pause } else FocusAction.None
        FocusChange.Gain -> if (pausedByFocus) { pausedByFocus = false; FocusAction.Resume } else FocusAction.None
    }

    /** The person paused or stopped: do not undo that when focus returns. */
    fun userPaused() { pausedByFocus = false }
}

object MusicPolicy {
    const val NORMAL_VOLUME = 0.30f
    const val DUCKED_VOLUME = 0.10f

    fun volume(speaking: Boolean): Float = if (speaking) DUCKED_VOLUME else NORMAL_VOLUME

    /** Music belongs to the session, not to each prayer: it runs from start to finish, through pauses, and is never restarted by a prayer advancing. */
    fun sessionLive(state: PlayerState): Boolean = state != PlayerState.Idle && state != PlayerState.Finished

    fun shouldPlay(state: PlayerState): Boolean =
        state == PlayerState.Speaking || state == PlayerState.Pausing

    /** Mirrors the web player: next in order, wrapping, or random when shuffling (never the same track twice running). */
    fun nextTrack(tracks: List<String>, current: String, shuffle: Boolean, random: Random): String {
        if (tracks.size <= 1) return tracks.first()
        val i = tracks.indexOf(current)
        return if (shuffle) tracks.filter { it != current }.random(random) else tracks[(i + 1) % tracks.size]
    }
}
