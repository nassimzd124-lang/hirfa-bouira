package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

/**
 * Lightweight audio recorder (AAC/M4A 24kbps) for slow 3G/4G connections in Bouira.
 */
class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): File? {
        stopAndDiscard()
        return try {
            val dir = File(context.cacheDir, "audio").apply { mkdirs() }
            val outFile = File(dir, "hirfa_voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16000)
            r.setAudioEncodingBitRate(24000)
            r.setMaxDuration(60_000) // keep voice notes lightweight (< ~180KB)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentFile = outFile
            startTimeMs = System.currentTimeMillis()
            outFile
        } catch (_: Exception) {
            stopAndDiscard()
            null
        }
    }

    fun stopAndKeep(): Pair<File, Int>? {
        val f = currentFile ?: return null
        val durationMs = (System.currentTimeMillis() - startTimeMs).toInt().coerceAtLeast(0)
        return try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            currentFile = null
            if (f.exists() && f.length() > 500L && durationMs >= 500) {
                f to durationMs
            } else {
                f.delete()
                null
            }
        } catch (_: Exception) {
            recorder?.release()
            recorder = null
            currentFile = null
            f.delete()
            null
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile?.delete()
        currentFile = null
    }
}

/**
 * Real MediaPlayer playback controller using USAGE_MEDIA so audio plays clearly
 * through speaker/earphones on all Android devices, plus muted-volume check.
 */
class VoicePlayerHelper(private val context: Context) {
    private var player: MediaPlayer? = null
    var activeMessageId: String? = null
        private set

    fun isMediaVolumeMuted(): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }

    fun play(
        messageId: String,
        source: String,
        onPreparedDuration: (Int) -> Unit,
        onCompleted: () -> Unit,
        onError: () -> Unit
    ) {
        stop()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(source)
                setOnPreparedListener {
                    onPreparedDuration(it.duration)
                    it.start()
                }
                setOnCompletionListener {
                    activeMessageId = null
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    activeMessageId = null
                    onError()
                    true
                }
                prepareAsync()
            }
            player = mp
            activeMessageId = messageId
        } catch (_: Exception) {
            activeMessageId = null
            onError()
        }
    }

    fun currentPosition(): Int = try { player?.currentPosition ?: 0 } catch (_: Exception) { 0 }
    fun duration(): Int = try { player?.duration ?: 0 } catch (_: Exception) { 0 }
    fun isPlaying(): Boolean = try { player?.isPlaying == true } catch (_: Exception) { false }

    fun seekTo(ms: Int) {
        try {
            player?.seekTo(ms)
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        activeMessageId = null
    }
}

object MediaAndIntents {

    fun createCameraImageUri(context: Context, prefix: String = "hirfa_cam"): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            try {
                if (lm.isProviderEnabled(p)) {
                    val loc = lm.getLastKnownLocation(p)
                    if (loc != null && (best == null || loc.accuracy < best.accuracy)) {
                        best = loc
                    }
                }
            } catch (_: SecurityException) {
            }
        }
        return best
    }

    fun openDialer(context: Context, phone: String) {
        val cleaned = phone.replace(Regex("[^0-9+]"), "")
        if (cleaned.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        runCatching { context.startActivity(intent) }
    }

    fun openInGoogleMaps(context: Context, lat: Double, lng: Double, label: String) {
        val encoded = Uri.encode(label)
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng($encoded)"))
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lng"))
        runCatching { context.startActivity(geo) }.onFailure { runCatching { context.startActivity(web) } }
    }

    fun normalizeFacebookUrl(raw: String): String {
        val s = raw.trim()
        if (s.isBlank()) return ""
        val candidate = when {
            s.startsWith("@") -> "https://facebook.com/${s.removePrefix("@")}"
            s.startsWith("http://") || s.startsWith("https://") -> s
            else -> "https://facebook.com/$s"
        }
        return if (isSafeSocialUrl(candidate, listOf("facebook.com", "fb.com", "m.facebook.com"))) candidate else ""
    }

    fun normalizeInstagramUrl(raw: String): String {
        val s = raw.trim()
        if (s.isBlank()) return ""
        val candidate = when {
            s.startsWith("@") -> "https://instagram.com/${s.removePrefix("@")}"
            s.startsWith("http://") || s.startsWith("https://") -> s
            else -> "https://instagram.com/$s"
        }
        return if (isSafeSocialUrl(candidate, listOf("instagram.com"))) candidate else ""
    }

    private fun isSafeSocialUrl(url: String, allowedHosts: List<String>): Boolean {
        return try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme != "https" && scheme != "http") return false
            val host = uri.host?.lowercase() ?: return false
            allowedHosts.any { host == it || host.endsWith(".$it") }
        } catch (_: Exception) {
            false
        }
    }

    fun openSafeExternalUrl(context: Context, url: String) {
        if (url.isBlank()) return
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase() ?: return
        if (scheme != "https" && scheme != "http") return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }

    fun formatDuration(ms: Int): String {
        val sec = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(sec / 60, sec % 60)
    }

    fun copyUriToInternalMedia(context: Context, uri: Uri, extension: String): File? {
        return try {
            val dir = File(context.filesDir, "media").apply { mkdirs() }
            val dst = File(dir, "hirfa_${System.currentTimeMillis()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dst.outputStream().use { output -> input.copyTo(output) }
            }
            if (dst.exists() && dst.length() > 0) dst else null
        } catch (_: Exception) {
            null
        }
    }
}
