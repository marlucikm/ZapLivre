package com.example.calls

enum class AudioRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH
}

enum class CallPhase {
    IDLE,
    RINGING_OUTGOING,
    RINGING_INCOMING,
    CONNECTED
}

data class ActiveCallState(
    val callId: String = "",
    val callerNumber: String = "",
    val callerName: String = "",
    val callerAvatarUri: String? = null,
    val calleeNumber: String = "",
    val calleeName: String = "",
    val calleeAvatarUri: String? = null,
    val localNumber: String = "",
    val peerNumber: String = "",
    val peerName: String = "",
    val peerAvatarUri: String? = null,
    val isVideo: Boolean = false,
    val isPeerCameraOn: Boolean = false,
    val isMuted: Boolean = false,
    val isScreenSharing: Boolean = false,
    val audioRoute: AudioRoute = AudioRoute.EARPIECE,
    val phase: CallPhase = CallPhase.IDLE,
    val startedAtMillis: Long = 0L,
    val connectedAtMillis: Long = 0L,
    val isInAppMinimized: Boolean = false
) {
    val isActiveOrRinging: Boolean
        get() = phase != CallPhase.IDLE
}
