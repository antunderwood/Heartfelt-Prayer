package app.heartfelt

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import app.heartfelt.engine.DeviceSettings
import app.heartfelt.engine.MusicPolicy
import kotlin.random.Random

/** Bundled quiet music under the voice. Tracks advance (or shuffle) when one ends, so a long session never goes silent. */
class MusicPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var track: String? = null
    private var shuffle = false
    private var volume = MusicPolicy.NORMAL_VOLUME

    /** Start or continue [wanted]. A change of track restarts; the same track just resumes. */
    fun play(wanted: String, shuffleTracks: Boolean, vol: Float) {
        shuffle = shuffleTracks
        volume = vol
        if (player == null || track != wanted) open(wanted) else {
            player?.setVolume(vol, vol)
            if (player?.isPlaying == false) player?.start()
        }
    }

    fun setVolume(vol: Float) { volume = vol; player?.setVolume(vol, vol) }

    fun pause() { runCatching { if (player?.isPlaying == true) player?.pause() } }

    fun stop() { release() }

    private fun open(file: String) {
        release()
        runCatching {
            val mp = MediaPlayer()
            context.assets.openFd("music/$file").use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener {
                open(MusicPolicy.nextTrack(DeviceSettings.TRACKS, file, shuffle, Random.Default))
            }
            mp.setOnErrorListener { _, _, _ -> release(); true } // music is a nicety; the voice carries on
            mp.prepare()
            mp.start()
            player = mp
            track = file
        }.onFailure { release() }
    }

    private fun release() {
        player?.let { runCatching { it.release() } }
        player = null
        track = null
    }
}
