package com.gojo.assistant.service

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.gojo.assistant.GojoApplication
import com.gojo.assistant.MainActivity
import com.gojo.assistant.R
import com.gojo.assistant.ui.assist.AssistActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Foreground microphone service that runs ONLY when explicitly enabled by the user.
 * Displays an unmistakable ongoing notification with a one-tap Stop action.
 * Processes audio amplitude locally (VAD energy check) and never uploads raw audio
 * for wake-word detection.
 */
class GojoWakeWordForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            3001,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val summonIntent = PendingIntent.getActivity(
            this,
            3002,
            Intent(this, AssistActivity::class.java).apply { action = AssistActivity.ACTION_SUMMON },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            3003,
            Intent(this, GojoWakeWordForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, GojoApplication.CHANNEL_LISTENING)
            .setSmallIcon(R.drawable.ic_gojo_tile)
            .setContentTitle("GOJO listening guard active")
            .setContentText("Local voice-activity monitor ready. Tap Summon or Pause anytime.")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Summon GOJO", summonIntent)
            .addAction(0, "Pause", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        _isRunning.value = true
        startLocalVadMonitor()
        return START_STICKY
    }

    private fun startLocalVadMonitor() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            val sampleRate = 16000
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) return@launch

            val recorder = runCatching {
                @Suppress("MissingPermission")
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer * 2,
                )
            }.getOrNull() ?: return@launch

            val buffer = ShortArray(minBuffer / 2)
            runCatching { recorder.startRecording() }
            try {
                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val sample = buffer[i].toDouble()
                            sumSquares += sample * sample
                        }
                        val rms = sqrt(sumSquares / read)
                        _voiceActivityDetected.value = rms > 1200.0
                    }
                    delay(120L)
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _voiceActivityDetected.value = false
            }
        }
    }

    private fun stopSelfCleanly() {
        monitorJob?.cancel()
        _isRunning.value = false
        _voiceActivityDetected.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        scope.cancel()
        _isRunning.value = false
        _voiceActivityDetected.value = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.gojo.assistant.ACTION_STOP_LISTENING"
        private const val NOTIFICATION_ID = 4201

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _voiceActivityDetected = MutableStateFlow(false)
        val voiceActivityDetected: StateFlow<Boolean> = _voiceActivityDetected.asStateFlow()
    }
}
