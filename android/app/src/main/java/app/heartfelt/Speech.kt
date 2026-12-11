package app.heartfelt

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.heartfelt.engine.Cancelable
import app.heartfelt.engine.Scheduler
import app.heartfelt.engine.Speaker

/** On-device system TTS only: no cloud voices, so nothing leaves the phone (ADR 0001). All callbacks land on the main thread. */
class TtsSpeaker(context: Context) : Speaker {
    private val main = Handler(Looper.getMainLooper())
    private val callbacks = HashMap<String, () -> Unit>()
    private var nextId = 0
    private var ready = false
    private var queued: (() -> Unit)? = null

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            if (ready) queued?.invoke()
            queued = null
        }
    }

    init {
        tts.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}
            override fun onDone(utteranceId: String) = finish(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) = finish(utteranceId) // skip an utterance the engine rejects rather than hang
            override fun onStop(utteranceId: String, interrupted: Boolean) {} // stop() already dropped the callback
        })
    }

    private fun finish(id: String) { main.post { callbacks.remove(id)?.invoke() } }

    override fun speak(text: String, onDone: () -> Unit) {
        val id = "u${nextId++}"
        callbacks[id] = onDone
        val go = {
            // speak() can refuse synchronously with no listener callback; carry on rather than hang
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
                android.util.Log.w("HeartfeltMusic", "tts refused: ${text.take(40)}")
                finish(id)
            }
        }
        if (ready) go() else queued = go
    }

    override fun stop() {
        callbacks.clear()
        queued = null
        tts.stop()
    }

    fun shutdown() { stop(); tts.shutdown() }
}

class HandlerScheduler(private val handler: Handler = Handler(Looper.getMainLooper())) : Scheduler {
    override fun schedule(millis: Long, task: () -> Unit): Cancelable {
        val r = Runnable { task() }
        handler.postDelayed(r, millis)
        return Cancelable { handler.removeCallbacks(r) }
    }
}
