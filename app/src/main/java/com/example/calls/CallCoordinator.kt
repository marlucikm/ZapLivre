package com.example.calls

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.ZapRepository
import com.example.data.local.CallLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

sealed class CallStartResult {
    data object Started : CallStartResult()
    data class Blocked(val reason: String) : CallStartResult()
}

/**
 * Coordinates active calls, atomic 1ms call-collision locks between two numbers,
 * automatic background overlay, and foreground service audio routing.
 */
object CallCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var appContext: Context
    private lateinit var repository: ZapRepository
    private lateinit var overlayManager: CallOverlayManager

    private val _callState = MutableStateFlow(ActiveCallState())
    val callState: StateFlow<ActiveCallState> = _callState.asStateFlow()

    // Atomic pair-lock so two users (e.g. Arthur & Miguel) cannot simultaneously call each other even within 1ms
    private val lockObject = Any()
    private val activePairLocks = HashMap<String, String>() // canonicalPair -> callId

    private var autoAnswerJob: Job? = null
    private var isAppInForeground = true
    private var overlayDismissedForThisBgSession = false

    fun init(context: Context, repo: ZapRepository) {
        appContext = context.applicationContext
        repository = repo
        overlayManager = CallOverlayManager(appContext)
    }

    private fun pairKey(a: String, b: String): String {
        val sorted = listOf(a, b).sorted()
        return "${sorted[0]}__${sorted[1]}"
    }

    fun startOutgoingCall(
        callerNumber: String,
        callerName: String,
        callerAvatarUri: String?,
        calleeNumber: String,
        calleeName: String,
        calleeAvatarUri: String?,
        isVideo: Boolean,
        isBlocked: Boolean = false
    ): CallStartResult {
        if (isBlocked) {
            return CallStartResult.Blocked("Não é possível ligar: contato bloqueado.")
        }

        val key = pairKey(callerNumber, calleeNumber)
        val callId = UUID.randomUUID().toString()

        // Atomic synchronized lock: prevents Arthur & Miguel from calling each other simultaneously even 1ms apart
        synchronized(lockObject) {
            if (_callState.value.isActiveOrRinging) {
                return CallStartResult.Blocked("Você já está em uma chamada em andamento.")
            }
            if (activePairLocks.containsKey(key)) {
                return CallStartResult.Blocked("$calleeName já iniciou uma chamada para você agora mesmo! Atenda a chamada em vez de ligar.")
            }
            activePairLocks[key] = callId
        }

        val now = System.currentTimeMillis()
        overlayDismissedForThisBgSession = false
        _callState.value = ActiveCallState(
            callId = callId,
            callerNumber = callerNumber,
            callerName = callerName,
            callerAvatarUri = callerAvatarUri,
            calleeNumber = calleeNumber,
            calleeName = calleeName,
            calleeAvatarUri = calleeAvatarUri,
            localNumber = callerNumber,
            peerNumber = calleeNumber,
            peerName = calleeName,
            peerAvatarUri = calleeAvatarUri,
            isVideo = isVideo,
            isPeerCameraOn = isVideo,
            audioRoute = if (isVideo) AudioRoute.SPEAKER else AudioRoute.EARPIECE,
            phase = CallPhase.RINGING_OUTGOING,
            startedAtMillis = now,
            isInAppMinimized = false
        )

        scope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    callId = callId,
                    callerNumber = callerNumber,
                    calleeNumber = calleeNumber,
                    isVideo = isVideo,
                    status = "RINGING",
                    startedAtMillis = now
                )
            )
        }

        startService(CallForegroundService.ACTION_START_OUTGOING)

        // Transition ringing -> connected cleanly for live test / simulation when peer is online
        autoAnswerJob?.cancel()
        autoAnswerJob = scope.launch {
            delay(2200L)
            val current = _callState.value
            if (current.callId == callId && current.phase == CallPhase.RINGING_OUTGOING) {
                val connectedAt = System.currentTimeMillis()
                _callState.value = current.copy(
                    phase = CallPhase.CONNECTED,
                    connectedAtMillis = connectedAt
                )
                repository.saveCallLog(
                    CallLogEntity(
                        callId = callId,
                        callerNumber = callerNumber,
                        calleeNumber = calleeNumber,
                        isVideo = current.isVideo,
                        status = "ACTIVE",
                        startedAtMillis = current.startedAtMillis
                    )
                )
                startService(CallForegroundService.ACTION_UPDATE_ROUTE)
            }
        }
        return CallStartResult.Started
    }

    /**
     * Triggers an incoming call (used both for cross-account incoming calls or testing lockscreen/gaming banner).
     */
    fun triggerIncomingCall(
        fromNumber: String,
        fromName: String,
        fromAvatarUri: String?,
        toNumber: String,
        toName: String,
        toAvatarUri: String?,
        isVideo: Boolean
    ): CallStartResult {
        val key = pairKey(fromNumber, toNumber)
        val callId = UUID.randomUUID().toString()

        synchronized(lockObject) {
            if (_callState.value.isActiveOrRinging || activePairLocks.containsKey(key)) {
                return CallStartResult.Blocked("Linha ocupada: já existe uma chamada entre vocês.")
            }
            activePairLocks[key] = callId
        }

        val now = System.currentTimeMillis()
        overlayDismissedForThisBgSession = false
        val newState = ActiveCallState(
            callId = callId,
            callerNumber = fromNumber,
            callerName = fromName,
            callerAvatarUri = fromAvatarUri,
            calleeNumber = toNumber,
            calleeName = toName,
            calleeAvatarUri = toAvatarUri,
            localNumber = toNumber,
            peerNumber = fromNumber,
            peerName = fromName,
            peerAvatarUri = fromAvatarUri,
            isVideo = isVideo,
            isPeerCameraOn = isVideo,
            audioRoute = if (isVideo) AudioRoute.SPEAKER else AudioRoute.EARPIECE,
            phase = CallPhase.RINGING_INCOMING,
            startedAtMillis = now,
            isInAppMinimized = false
        )
        _callState.value = newState

        scope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    callId = callId,
                    callerNumber = fromNumber,
                    calleeNumber = toNumber,
                    isVideo = isVideo,
                    status = "RINGING",
                    startedAtMillis = now
                )
            )
        }

        CallNotificationHelper.showIncomingCallNotification(appContext, newState)
        if (!isAppInForeground) {
            overlayManager.showCompactIncomingBanner(newState)
        }
        startService(CallForegroundService.ACTION_START_INCOMING)
        return CallStartResult.Started
    }

    fun acceptIncomingCall() {
        val cur = _callState.value
        if (cur.phase != CallPhase.RINGING_INCOMING) return
        CallNotificationHelper.cancelIncomingNotification(appContext)
        overlayManager.hideIncomingCallBanner()

        val connectedAt = System.currentTimeMillis()
        _callState.value = cur.copy(
            phase = CallPhase.CONNECTED,
            connectedAtMillis = connectedAt,
            isInAppMinimized = false
        )
        scope.launch {
            repository.saveCallLog(
                CallLogEntity(
                    callId = cur.callId,
                    callerNumber = cur.callerNumber,
                    calleeNumber = cur.calleeNumber,
                    isVideo = cur.isVideo,
                    status = "ACTIVE",
                    startedAtMillis = cur.startedAtMillis
                )
            )
        }
        startService(CallForegroundService.ACTION_UPDATE_ROUTE)
        if (!isAppInForeground && !overlayDismissedForThisBgSession) {
            overlayManager.showActiveCallOverlay(_callState.value) {
                overlayDismissedForThisBgSession = true
            }
        }
    }

    fun declineIncomingCall() {
        autoAnswerJob?.cancel()
        val cur = _callState.value
        CallNotificationHelper.cancelIncomingNotification(appContext)
        overlayManager.hideIncomingCallBanner()
        overlayManager.hideActiveCallOverlay()

        if (cur.isActiveOrRinging) {
            releaseLock(cur.callerNumber, cur.calleeNumber)
            scope.launch {
                repository.saveCallLog(
                    CallLogEntity(
                        callId = cur.callId,
                        callerNumber = cur.callerNumber,
                        calleeNumber = cur.calleeNumber,
                        isVideo = cur.isVideo,
                        status = "DECLINED",
                        startedAtMillis = cur.startedAtMillis,
                        endedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        _callState.value = ActiveCallState()
        stopService()
    }

    fun hangUp() {
        autoAnswerJob?.cancel()
        val cur = _callState.value
        CallNotificationHelper.cancelIncomingNotification(appContext)
        overlayManager.hideIncomingCallBanner()
        overlayManager.hideActiveCallOverlay()

        if (cur.isActiveOrRinging) {
            releaseLock(cur.callerNumber, cur.calleeNumber)
            val endStatus = if (cur.phase == CallPhase.CONNECTED) "ENDED" else "MISSED"
            scope.launch {
                repository.saveCallLog(
                    CallLogEntity(
                        callId = cur.callId,
                        callerNumber = cur.callerNumber,
                        calleeNumber = cur.calleeNumber,
                        isVideo = cur.isVideo,
                        status = endStatus,
                        startedAtMillis = cur.startedAtMillis,
                        endedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
        _callState.value = ActiveCallState()
        stopService()
    }

    private fun releaseLock(a: String, b: String) {
        synchronized(lockObject) {
            activePairLocks.remove(pairKey(a, b))
        }
    }

    fun toggleMute() {
        val cur = _callState.value
        if (!cur.isActiveOrRinging) return
        _callState.value = cur.copy(isMuted = !cur.isMuted)
        startService(CallForegroundService.ACTION_UPDATE_ROUTE)
    }

    fun toggleVideo() {
        val cur = _callState.value
        if (!cur.isActiveOrRinging) return
        val newVideo = !cur.isVideo
        _callState.value = cur.copy(
            isVideo = newVideo,
            audioRoute = if (newVideo && cur.audioRoute == AudioRoute.EARPIECE) AudioRoute.SPEAKER else cur.audioRoute
        )
        startService(CallForegroundService.ACTION_UPDATE_ROUTE)
    }

    fun setAudioRoute(route: AudioRoute) {
        val cur = _callState.value
        if (!cur.isActiveOrRinging) return
        _callState.value = cur.copy(audioRoute = route)
        startService(CallForegroundService.ACTION_UPDATE_ROUTE)
    }

    fun setScreenSharing(enabled: Boolean) {
        val cur = _callState.value
        if (!cur.isActiveOrRinging) return
        _callState.value = cur.copy(isScreenSharing = enabled)
        startService(CallForegroundService.ACTION_UPDATE_ROUTE)
    }

    fun setInAppMinimized(minimized: Boolean) {
        val cur = _callState.value
        if (!cur.isActiveOrRinging) return
        _callState.value = cur.copy(isInAppMinimized = minimized)
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        isAppInForeground = inForeground
        val cur = _callState.value
        if (inForeground) {
            // Returning to the app hides system overlay & resets dismissal so next exit shows it again!
            overlayDismissedForThisBgSession = false
            overlayManager.hideActiveCallOverlay()
            overlayManager.hideIncomingCallBanner()
        } else {
            // Leaving the app automatically shows floating overlay for BOTH voice and video calls!
            if (cur.phase == CallPhase.CONNECTED || cur.phase == CallPhase.RINGING_OUTGOING) {
                if (!overlayDismissedForThisBgSession && overlayManager.canDrawOverlays()) {
                    overlayManager.showActiveCallOverlay(cur) {
                        overlayDismissedForThisBgSession = true
                    }
                }
            } else if (cur.phase == CallPhase.RINGING_INCOMING) {
                if (overlayManager.canDrawOverlays()) {
                    overlayManager.showCompactIncomingBanner(cur)
                }
            }
        }
    }

    fun canDrawOverlays(): Boolean = overlayManager.canDrawOverlays()

    private fun startService(action: String) {
        val intent = Intent(appContext, CallForegroundService::class.java).apply {
            this.action = action
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    private fun stopService() {
        runCatching {
            appContext.stopService(Intent(appContext, CallForegroundService::class.java))
        }
    }
}
