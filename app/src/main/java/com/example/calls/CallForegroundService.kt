package com.example.calls

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CallForegroundService : Service() {
    companion object {
        const val ACTION_START_OUTGOING = "com.example.calls.START_OUTGOING"
        const val ACTION_START_INCOMING = "com.example.calls.START_INCOMING"
        const val ACTION_ACCEPT = "com.example.calls.ACCEPT"
        const val ACTION_DECLINE = "com.example.calls.DECLINE"
        const val ACTION_HANG_UP = "com.example.calls.HANG_UP"
        const val ACTION_UPDATE_ROUTE = "com.example.calls.UPDATE_ROUTE"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var audioManager: AudioManager
    private var ringtone: Ringtone? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var comfortToneJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        CallNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_OUTGOING -> {
                promoteToForeground(CallCoordinator.callState.value)
                configureAudioSession(CallCoordinator.callState.value)
                startRingbackOrAudioLoop()
            }
            ACTION_START_INCOMING -> {
                promoteToForeground(CallCoordinator.callState.value)
                startIncomingRingtone()
            }
            ACTION_ACCEPT -> {
                stopRingtone()
                CallCoordinator.acceptIncomingCall()
                promoteToForeground(CallCoordinator.callState.value)
                configureAudioSession(CallCoordinator.callState.value)
                startRingbackOrAudioLoop()
            }
            ACTION_DECLINE -> {
                stopRingtone()
                CallCoordinator.declineIncomingCall()
                stopSelfCleanly()
            }
            ACTION_HANG_UP -> {
                stopRingtone()
                CallCoordinator.hangUp()
                stopSelfCleanly()
            }
            ACTION_UPDATE_ROUTE -> {
                val state = CallCoordinator.callState.value
                configureAudioSession(state)
                promoteToForeground(state)
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(state: ActiveCallState) {
        val notif = CallNotificationHelper.buildOngoingCallNotification(this, state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(CallNotificationHelper.NOTIF_ID_ONGOING_CALL, notif, type)
        } else {
            startForeground(CallNotificationHelper.NOTIF_ID_ONGOING_CALL, notif)
        }
    }

    private fun configureAudioSession(state: ActiveCallState) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            }
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isMicrophoneMute = state.isMuted

            when (state.audioRoute) {
                AudioRoute.SPEAKER -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                    @Suppress("DEPRECATION")
                    audioManager.isBluetoothScoOn = false
                }
                AudioRoute.BLUETOOTH -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    @Suppress("DEPRECATION")
                    audioManager.startBluetoothSco()
                    @Suppress("DEPRECATION")
                    audioManager.isBluetoothScoOn = true
                }
                AudioRoute.EARPIECE -> {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                    @Suppress("DEPRECATION")
                    audioManager.isBluetoothScoOn = false
                }
            }
        }
    }

    private fun startIncomingRingtone() {
        stopRingtone()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
    }

    private fun stopRingtone() {
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    private fun startRingbackOrAudioLoop() {
        comfortToneJob?.cancel()
        comfortToneJob = serviceScope.launch(Dispatchers.IO) {
            // Play gentle ringback pulses while ringing so audio works both inside and outside app
            val sampleRate = 16000
            val numSamples = sampleRate / 2
            val buffer = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val angle = 2.0 * Math.PI * i / (sampleRate / 440.0)
                buffer[i] = (kotlin.math.sin(angle) * 2400).toInt().toShort()
            }
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull()

            try {
                while (isActive) {
                    val phase = CallCoordinator.callState.value.phase
                    if (phase == CallPhase.IDLE) break
                    if (phase == CallPhase.RINGING_OUTGOING && track != null) {
                        track.stop()
                        track.reloadStaticData()
                        track.write(buffer, 0, buffer.size)
                        track.play()
                        delay(1800L)
                    } else {
                        delay(400L)
                    }
                }
            } finally {
                runCatching { track?.stop(); track?.release() }
            }
        }
    }

    private fun stopSelfCleanly() {
        comfortToneJob?.cancel()
        stopRingtone()
        runCatching {
            audioManager.mode = AudioManager.MODE_NORMAL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            @Suppress("DEPRECATION")
            audioManager.isBluetoothScoOn = false
            audioManager.isMicrophoneMute = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        stopSelfCleanly()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
