package app.heartfelt

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import androidx.media.MediaBrowserServiceCompat
import androidx.media.utils.MediaConstants
import app.heartfelt.crypto.HeartfeltCrypto
import app.heartfelt.engine.*
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Android Auto entry point (ADR 0002). Browses and speaks prayers from the ciphertext cache with the
 * phone app closed: keys come from the Keystore, text is decrypted one prayer at a time as it is spoken.
 */
class HeartfeltMediaService : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat
    private lateinit var tts: TtsSpeaker
    private lateinit var music: MusicPlayer
    private lateinit var player: SessionPlayer
    private lateinit var audio: AudioManager
    private val focusPolicy = FocusPolicy()
    private var focusRequest: AudioFocusRequestCompat? = null
    private var settings = DeviceSettings()
    private var title: String? = null
    private var foregrounded = false
    /** Music is its own switch: Play/Pause moves the prayers only, the music button starts and stops the music. */
    private var musicOn = true
    private var heldByFocus = false       // a call or navigation prompt has the audio for now
    private var prayerHeldByFocus = false // ...and it was the prayers it paused, so give them back after
    private var requestSeq = 0            // lets a slow reading fetch be superseded by a newer request
    private var lastSource: Source? = null
    /** The car's shuffle button, kept across a reading so the prayers after it follow it. */
    private var carShuffle = false

    override fun onCreate() {
        super.onCreate()
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        tts = TtsSpeaker(this)
        music = MusicPlayer(this)
        player = SessionPlayer(tts, HandlerScheduler()) { state, t -> onPlayerState(state, t) }
        session = MediaSessionCompat(this, "Heartfelt").apply {
            setCallback(callback)
            setSessionActivity(PendingIntent.getActivity(this@HeartfeltMediaService, 0, Intent(this@HeartfeltMediaService, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            isActive = true
        }
        sessionToken = session.sessionToken
        publish(PlayerState.Idle)
    }

    override fun onDestroy() {
        player.stop()
        music.stop()
        tts.shutdown()
        session.release()
        super.onDestroy()
    }

    // ---- browsing ----

    /** True when the car host can show buttons on browse rows. Then settings rows get an On/Off button and the list stays put. */
    private var browseActions = false

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        if (!callerAllowed(clientPackageName, clientUid)) return null
        browseActions = (rootHints?.getInt(MediaConstants.BROWSER_ROOT_HINTS_KEY_CUSTOM_BROWSER_ACTION_LIMIT, 0) ?: 0) > 0
        val extras = if (browseActions) Bundle().apply {
            putParcelableArrayList(MediaConstants.BROWSER_SERVICE_EXTRAS_KEY_CUSTOM_BROWSER_ACTION_ROOT_LIST, arrayListOf(
                browseAction(ACTION_TURN_ON, "Turn on", "ic_toggle_off"), // the button shows what pressing does
                browseAction(ACTION_TURN_OFF, "Turn off", "ic_toggle_on"),
            ))
        } else null
        return BrowserRoot(BrowseTree.ROOT, extras)
    }

    private fun browseAction(id: String, label: String, icon: String) = Bundle().apply {
        putString(MediaConstants.EXTRAS_KEY_CUSTOM_BROWSER_ACTION_ID, id)
        putString(MediaConstants.EXTRAS_KEY_CUSTOM_BROWSER_ACTION_LABEL, label)
        putString(MediaConstants.EXTRAS_KEY_CUSTOM_BROWSER_ACTION_ICON_URI, "android.resource://$packageName/drawable/$icon")
    }

    /** A settings row, as the car lists it. It stays tappable (a row with no flags was reported by the car as "failed to get selection"); where the host supports it, it also has an On/Off button that flips it without leaving the list. */
    private fun item(n: BrowseNode): MediaItem {
        val setting = CarSetting.entries.firstOrNull { n.id == "setting:${it.id}" }
        val icon = when { n.id == BrowseTree.SETTINGS -> cogIcon; n.browsable -> folderIcon; else -> setting?.let { settingIcon(it) } ?: browseIcon }
        // Without in-list buttons a setting is a folder: a playable row would open the car's player screen.
        val flip = setting?.takeUnless { browseActions }?.let { s ->
            "$FLIP${s.id}:${!deviceSettings(this).isOn(s)}:${++flipSeq}".also { pendingFlips += it }
        }
        val d = MediaDescriptionCompat.Builder().setMediaId(flip ?: n.id).setTitle(n.title).setIconBitmap(icon)
        if (setting != null && browseActions) {
            val on = deviceSettings(this).isOn(setting)
            d.setExtras(Bundle().apply {
                putStringArrayList(MediaConstants.DESCRIPTION_EXTRAS_KEY_CUSTOM_BROWSER_ACTION_ID_LIST, arrayListOf(if (on) ACTION_TURN_OFF else ACTION_TURN_ON))
            })
        }
        if (flip != null) return MediaItem(d.build(), MediaItem.FLAG_BROWSABLE)
        return MediaItem(d.build(), (if (n.playable) MediaItem.FLAG_PLAYABLE else 0) or (if (n.browsable) MediaItem.FLAG_BROWSABLE else 0))
    }

    override fun onLoadItem(itemId: String, result: Result<MediaItem>) {
        val node = buildTree().children(BrowseTree.SETTINGS)?.firstOrNull { it.id == itemId }
        result.sendResult(node?.let { item(it) })
    }

    override fun onCustomAction(action: String, extras: Bundle?, result: Result<Bundle>) {
        val itemId = extras?.getString(MediaConstants.EXTRAS_KEY_CUSTOM_BROWSER_ACTION_MEDIA_ITEM_ID)
        val setting = CarSetting.entries.firstOrNull { itemId == "setting:${it.id}" }
        if (setting == null || (action != ACTION_TURN_ON && action != ACTION_TURN_OFF)) return result.sendError(Bundle())
        val wantOn = action == ACTION_TURN_ON
        if (deviceSettings(this).isOn(setting) != wantOn) toggleSetting(setting)
        result.sendResult(Bundle().apply { putString(MediaConstants.EXTRAS_KEY_CUSTOM_BROWSER_ACTION_RESULT_REFRESH_ITEM, itemId) })
    }

    /** Set and Tag names are private, so only this app, the system and the car host may browse. */
    private fun callerAllowed(pkg: String, uid: Int): Boolean {
        if (uid == Process.myUid() || uid == Process.SYSTEM_UID) return true
        return pkg in ALLOWED_CALLERS && packageManager.getPackagesForUid(uid)?.contains(pkg) == true
    }

    /** Setting rows not yet opened. Each applies once, so going Back over an old page never changes anything. */
    private val pendingFlips = mutableSetOf<String>()
    private var flipSeq = System.currentTimeMillis() // ids must not repeat after a restart

    /**
     * Opening a setting's folder sets it and shows one line saying so. One Back returns to the refreshed Settings list,
     * so the car's back stack never grows past Settings > one setting.
     */
    private fun flip(id: String): MediaItem {
        val (settingId, target) = id.removePrefix(FLIP).split(":")
        val setting = CarSetting.entries.first { it.id == settingId }
        if (pendingFlips.remove(id) && deviceSettings(this).isOn(setting) != target.toBoolean()) toggleSetting(setting)
        val d = MediaDescriptionCompat.Builder().setMediaId("$id:done")
            .setTitle("${setting.label}: ${if (deviceSettings(this).isOn(setting)) "On" else "Off"}")
            .setSubtitle("Saved. Go back for Settings.")
            .setIconBitmap(settingIcon(setting))
        return MediaItem(d.build(), 0)
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) {
        if (parentId.startsWith(FLIP)) return result.sendResult(mutableListOf(flip(parentId)))
        val nodes = buildTree().children(parentId).orEmpty()
        result.sendResult(nodes.map { item(it) }.toMutableList())
    }

    private fun today() = LocalDate.now(ZoneOffset.UTC).toString() // same UTC date the web asks /api/reading for

    private fun buildTree(): BrowseTree {
        val key = runCatching { KeyVault.load(this) }.getOrNull()
        val names = key?.let { k -> NameDecryptor { HeartfeltCrypto.decryptName(k, it) } }
        return BrowseTree(cacheStore(this).load()?.forDate(today()), names, deviceSettings(this))
    }

    // ---- playing ----

    private val callback = object : MediaSessionCompat.Callback() {
        override fun onPlayFromMediaId(mediaId: String, extras: Bundle?) = startRequest(buildTree().resolve(mediaId))
        override fun onPlayFromSearch(query: String?, extras: Bundle?) = startRequest(buildTree().resolve("all"))
        override fun onPlay() {
            when (player.state) {
                PlayerState.Paused -> if (requestFocus()) { heldByFocus = false; player.resume(); syncMusic() }
                PlayerState.Idle, PlayerState.Finished -> startRequest(buildTree().resolve("all"))
                else -> {}
            }
        }
        override fun onPause() { focusPolicy.userPaused(); player.pause() } // prayers only: the music plays on
        override fun onStop() { focusPolicy.userPaused(); requestSeq++; player.stop(); abandonFocus() }
        override fun onCustomAction(action: String, extras: Bundle?) {
            if (action == MUTE_MUSIC) { musicOn = !musicOn; syncMusic(); publish(player.state) }
        }
        override fun onSetShuffleMode(mode: Int) {
            val on = mode == PlaybackStateCompat.SHUFFLE_MODE_ALL || mode == PlaybackStateCompat.SHUFFLE_MODE_GROUP
            session.setShuffleMode(if (on) PlaybackStateCompat.SHUFFLE_MODE_ALL else PlaybackStateCompat.SHUFFLE_MODE_NONE)
            // restart the same list in the new order (the speech engine cannot reorder what is already queued)
            carShuffle = on
            // a reading is a fixed order: the button only decides how the prayers after it go
            lastSource?.takeUnless { it.isReading }?.let { startRequest(PlayRequest.Pray(it, on)) }
        }
        override fun onSkipToNext() = player.next()
        override fun onSkipToPrevious() = player.previous()
    }

    /** A switch picked on the car's Settings screen: save it, apply it to what is playing, refresh the list. Nothing is started. */
    private fun toggleSetting(setting: CarSetting) {
        val updated = deviceSettings(this).toggled(setting)
        saveDeviceSettings(this, updated)
        settings = updated
        when (setting) {
            CarSetting.Music -> { musicOn = updated.musicOn; syncMusic() }
            CarSetting.Words -> publish(player.state)
            else -> {} // titles-only and music order apply from the next session or track
        }
        notifyChildrenChanged(BrowseTree.SETTINGS)
    }

    private fun startRequest(request: PlayRequest?) {
        if (request == null) return
        if (request is PlayRequest.Toggle) return toggleSetting(request.setting)
        settings = deviceSettings(this)
        if (!MusicPolicy.sessionLive(player.state)) musicOn = settings.musicOn // a fresh session starts from the setting; a restart keeps the button
        val seq = ++requestSeq
        if (!requestFocus()) return
        heldByFocus = false; prayerHeldByFocus = false
        when (request) {
            is PlayRequest.Notice -> player.startNotice(request.text)
            is PlayRequest.Toggle -> {} // handled above
            is PlayRequest.Pray -> {
                lastSource = request.source
                if (!request.source.isReading) carShuffle = request.shuffle
                session.setShuffleMode(if (carShuffle) PlaybackStateCompat.SHUFFLE_MODE_ALL else PlaybackStateCompat.SHUFFLE_MODE_NONE)
                val cache = cacheStore(this).load()?.forDate(today())
                if (cache == null) return player.startNotice(NOTICE_NEEDS_SYNC)
                if (request.source.isReading && !cache.dailyReading.hasContent()) {
                    // the phone has not synced today's reading (or the lectionary was down then): ask the site directly
                    Thread {
                        val fresh = ReadingFetcher.fetch(this, today())
                        Handler(Looper.getMainLooper()).post {
                            if (seq == requestSeq) beginSession(request, if (fresh.hasContent()) cache.copy(dailyReading = fresh) else cache)
                        }
                    }.start()
                    return
                }
                beginSession(request, cache)
            }
        }
    }

    private fun beginSession(request: PlayRequest.Pray, cache: SessionCache) {
        val decryptor = PrayerDecryptor { dek, ct ->
            val key = checkNotNull(KeyVault.load(this)) { "no key" }
            val c = HeartfeltCrypto.decryptContent(key, dek, ct)
            PrayerText(c.title, c.body)
        }
        player.start(SpokenSessionEngine(decryptor).open(cache, request.source, settings.toSessionSettings(request.shuffle)))
    }

    private fun onPlayerState(state: PlayerState, unitTitle: String?) {
        title = unitTitle
        android.util.Log.i("HeartfeltMusic", "state=$state musicOn=$musicOn held=$heldByFocus track=${settings.musicTrack}")
        publish(state)
        when {
            MusicPolicy.sessionLive(state) -> { // includes Paused: pausing the prayers leaves the music alone
                syncMusic()
                goForeground()
            }
            // Read, then pray (as on the web's Today page): when the reading ends, go on to all prayers in order.
            state == PlayerState.Finished && lastSource?.isReading == true && buildTree().resolve("all") != null -> {
                val next = if (carShuffle) "shuffle" else "all"
                lastSource = null
                Handler(Looper.getMainLooper()).post { startRequest(buildTree().resolve(next)) }
            }
            else -> { // Idle or Finished
                music.stop()
                abandonFocus()
                leaveForeground()
            }
        }
    }

    private fun publish(state: PlayerState) {
        val playing = state == PlayerState.Speaking || state == PlayerState.Pausing
        val code = when (state) {
            PlayerState.Idle -> PlaybackStateCompat.STATE_NONE
            PlayerState.Finished -> PlaybackStateCompat.STATE_STOPPED
            PlayerState.Paused -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_PLAYING
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or PlaybackStateCompat.ACTION_PLAY_FROM_SEARCH or
            PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE
        session.setPlaybackState(
            PlaybackStateCompat.Builder().setActions(actions)
                .addCustomAction(
                    MUTE_MUSIC, if (musicOn) "Stop music" else "Start music",
                    if (musicOn) R.drawable.ic_music_on else R.drawable.ic_music_off,
                )
                .setState(code, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f).build()
        )
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, if (state == PlayerState.Finished) "All prayed for" else title ?: "Heartfelt")
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, (if (settings.carText) player.spoken?.takeIf { it != title } else null) ?: "Heartfelt") // never the title twice
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, initialsArt(title) ?: artwork) // the car's now-playing picture
                .build()
        )
        // Music sits under the voice: duck while speaking, lift in the pauses.
        music.setVolume(musicVolume(state))
    }

    private fun musicVolume(state: PlayerState) = MusicPolicy.volume(state == PlayerState.Speaking)

    /** Make the music match the switch. Starting the track already playing is a no-op, so it never restarts. */
    private fun syncMusic() {
        if (musicOn && !heldByFocus && MusicPolicy.sessionLive(player.state)) {
            music.play(settings.musicTrack, settings.musicShuffle, musicVolume(player.state))
        } else music.pause()
    }

    private var artFor: String? = null
    private var art: android.graphics.Bitmap? = null

    /** Now-playing picture: the initials of the prayer's heading on brand midnight. Null with no title. */
    private fun initialsArt(heading: String?): android.graphics.Bitmap? {
        if (heading.isNullOrBlank()) return null
        if (heading == artFor) return art
        val initials = heading.split(Regex("\\s+")).mapNotNull { w -> w.firstOrNull { it.isLetterOrDigit() } }.take(3).joinToString("").uppercase()
        val size = 512
        val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(0xFF161026.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2643A.toInt(); textSize = 220f; textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        c.drawText(initials, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
        artFor = heading; art = bmp
        return bmp
    }

    // Small, so a long browse list stays well under the binder transaction limit.
    private val browseIcon by lazy { android.graphics.Bitmap.createScaledBitmap(artwork, 128, 128, true) }
    // The car tints folder icons, so an opaque picture shows as a white square: give it a transparent glyph.
    private val folderIcon by lazy {
        val d = ContextCompat.getDrawable(this, R.drawable.ic_notification)!!
        val b = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 128, 128); d.draw(android.graphics.Canvas(b)); b
    }
    private val cogIcon by lazy {
        val d = ContextCompat.getDrawable(this, R.drawable.ic_settings)!!
        val b = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 128, 128); d.draw(android.graphics.Canvas(b)); b
    }
    /** The app icon's blue on transparent: the car does not reliably tint these, so white vanished on a light screen. */
    private fun settingIcon(setting: CarSetting): android.graphics.Bitmap {
        val res = when (setting) {
            CarSetting.Words -> R.drawable.ic_words
            CarSetting.TitlesOnly -> R.drawable.ic_titles
            CarSetting.Music -> R.drawable.ic_music_on
            CarSetting.MusicShuffle -> R.drawable.ic_shuffle
        }
        val d = ContextCompat.getDrawable(this, res)!!
        val b = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        d.mutate().setTint(0xFF1D1F50.toInt())
        d.setBounds(0, 0, 128, 128); d.draw(c)
        return b
    }
    private val artwork by lazy { android.graphics.BitmapFactory.decodeResource(resources, R.drawable.artwork) }

    // ---- audio focus: calls and navigation prompts interrupt, the session resumes ----

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        val c = when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> FocusChange.Gain
            AudioManager.AUDIOFOCUS_LOSS -> FocusChange.Loss
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> FocusChange.LossTransient
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> FocusChange.LossTransientCanDuck
            else -> return@OnAudioFocusChangeListener
        }
        // a call or prompt silences everything, music included; afterwards only what it paused comes back
        when (focusPolicy.onChange(c, playing = MusicPolicy.sessionLive(player.state))) {
            FocusAction.Pause -> {
                heldByFocus = true
                prayerHeldByFocus = player.state != PlayerState.Paused
                player.pause(); music.pause()
            }
            FocusAction.Resume -> {
                heldByFocus = false
                if (prayerHeldByFocus) player.resume()
                prayerHeldByFocus = false
                syncMusic()
            }
            FocusAction.None -> {}
        }
    }

    private fun requestFocus(): Boolean {
        val request = focusRequest ?: AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributesCompat.Builder().setUsage(AudioAttributesCompat.USAGE_MEDIA)
                    .setContentType(AudioAttributesCompat.CONTENT_TYPE_SPEECH).build()
            )
            .setWillPauseWhenDucked(true) // we pause for navigation prompts rather than talk over them
            .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
            .build().also { focusRequest = it }
        return AudioManagerCompat.requestAudioFocus(audio, request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        focusRequest?.let { AudioManagerCompat.abandonAudioFocusRequest(audio, it) }
        focusRequest = null
    }

    // ---- foreground service, so the voice survives the phone screen turning off ----

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, notification())
        return START_NOT_STICKY
    }

    private fun goForeground() {
        if (foregrounded) return
        foregrounded = true
        ContextCompat.startForegroundService(this, Intent(this, HeartfeltMediaService::class.java))
    }

    private fun leaveForeground() {
        if (!foregrounded) return
        foregrounded = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Generic text on purpose: prayer titles must not show on a lock screen. */
    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Praying", NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Heartfelt")
            .setContentText("Praying")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setContentIntent(session.controller.sessionActivity)
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle().setMediaSession(session.sessionToken))
            .build()
    }

    private companion object {
        const val FLIP = "flip:"
        const val CHANNEL = "playback"
        const val MUTE_MUSIC = "mute_music"
        const val ACTION_TURN_ON = "turn_on"
        const val ACTION_TURN_OFF = "turn_off"
        const val NOTIFICATION_ID = 1
        val ALLOWED_CALLERS = setOf(
            "com.google.android.projection.gearhead", // Android Auto, and the Desktop Head Unit
            "com.android.systemui",
            "com.google.android.googlequicksearchbox", // Assistant
            "com.google.android.mediasimulator", // Media Controller Test app, for development
        )
    }
}
