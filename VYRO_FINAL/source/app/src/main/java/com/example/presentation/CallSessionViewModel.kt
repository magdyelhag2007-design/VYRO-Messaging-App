package com.example.presentation

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallAudioController
import com.example.calls.VyroWebRtcClient
import com.example.calls.VyroWebRtcListener
import com.example.calls.WebRtcConnectionStatus
import com.example.core.VyroValidation
import com.example.data.repository.CallSignalingRepository
import com.example.domain.model.CallLog
import com.example.domain.model.CallSessionState
import com.example.domain.model.CallType
import com.example.domain.model.UserAccount
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

enum class CallUiPhase {
    IDLE,
    OUTGOING_RINGING,
    INCOMING_RINGING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED
}

data class ActiveCallUiState(
    val callId: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val peerUsername: String = "",
    val peerColor: String = "#009E66",
    val callType: CallType = CallType.VOICE,
    val isOutgoing: Boolean = true,
    val phase: CallUiPhase = CallUiPhase.IDLE,
    val durationSec: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isFrontCamera: Boolean = true,
    val hasRemoteVideo: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Coordinates real WebRTC peer connections, Firestore signaling, ring timeouts,
 * audio focus/routing, and guaranteed hardware resource cleanup.
 */
class CallSessionViewModel(
    application: Application,
    private val signalingRepo: CallSignalingRepository,
    private val myUid: String
) : AndroidViewModel(application) {

    private val tag = "CallSessionViewModel"
    private val audioController = CallAudioController(application.applicationContext)

    private val _callState = MutableStateFlow<ActiveCallUiState?>(null)
    val callState: StateFlow<ActiveCallUiState?> = _callState.asStateFlow()

    private val _incomingRing = MutableStateFlow<CallLog?>(null)
    val incomingRing: StateFlow<CallLog?> = _incomingRing.asStateFlow()

    private val _callEventMessage = MutableStateFlow<String?>(null)
    val callEventMessage: StateFlow<String?> = _callEventMessage.asStateFlow()

    private var webRtcClient: VyroWebRtcClient? = null
    private var incomingJob: Job? = null
    private var callDocJob: Job? = null
    private var candidatesJob: Job? = null
    private var timerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var currentAccount: UserAccount? = null
    private var lastOfferSdp: String? = null
    private var lastAnswerSdp: String? = null
    private val consumedCandidateIds = mutableSetOf<String>()
    private var remoteSdpApplied = false
    private var endingInProgress = false
    private var pendingLocalRenderer: SurfaceViewRenderer? = null
    private var pendingRemoteRenderer: SurfaceViewRenderer? = null

    init {
        viewModelScope.launch {
            signalingRepo.cleanupStaleCalls(myUid)
        }
        startIncomingListener()
    }

    fun clearEventMessage() {
        _callEventMessage.value = null
    }

    fun updateAccount(account: UserAccount) {
        currentAccount = account
    }

    private fun startIncomingListener() {
        incomingJob?.cancel()
        incomingJob = viewModelScope.launch {
            signalingRepo.observeIncomingRingingCalls(myUid).collect { calls ->
                val activeId = _callState.value?.callId
                val nextIncoming = calls.firstOrNull { it.id != activeId }
                if (activeId == null && nextIncoming != null) {
                    if (_incomingRing.value?.id != nextIncoming.id) {
                        _incomingRing.value = nextIncoming
                        audioController.startRinging()
                    }
                } else if (nextIncoming == null) {
                    if (_incomingRing.value != null) {
                        _incomingRing.value = null
                        if (_callState.value == null) audioController.stopRinging()
                    }
                }
            }
        }
    }

    fun startOutgoingCall(
        me: UserAccount,
        peerUid: String,
        peerName: String,
        peerUsername: String,
        peerColor: String,
        type: CallType,
        isArabic: Boolean
    ) {
        if (_callState.value != null) {
            _callEventMessage.value = if (isArabic) "أنت بالفعل في مكالمة جارية" else "Already in an active call"
            return
        }
        currentAccount = me
        endingInProgress = false
        remoteSdpApplied = false
        lastOfferSdp = null
        lastAnswerSdp = null
        consumedCandidateIds.clear()

        viewModelScope.launch {
            val isVideo = type == CallType.VIDEO
            audioController.acquireCallAudio(defaultSpeakerOn = isVideo)

            val tempState = ActiveCallUiState(
                peerUid = peerUid,
                peerName = peerName,
                peerUsername = peerUsername,
                peerColor = peerColor,
                callType = type,
                isOutgoing = true,
                phase = CallUiPhase.OUTGOING_RINGING,
                isSpeakerOn = isVideo,
                isCameraEnabled = isVideo
            )
            _callState.value = tempState

            val client = createWebRtcClient(isVideo, role = "offer", callIdProvider = { _callState.value?.callId.orEmpty() })
            val initRes = client.initialize()
            if (initRes.isFailure) {
                failLocalOnly(initRes.exceptionOrNull()?.localizedMessage ?: if (isArabic) "تعذر تشغيل الصوت/الكاميرا" else "Could not initialize audio/camera")
                return@launch
            }
            webRtcClient = client
            attachPendingRenderers(client)

            val createRes = signalingRepo.createCallSession(me, peerUid, peerName, peerUsername, peerColor, type)
            createRes.onFailure { err ->
                Log.w(tag, "createCallSession failed", err)
                val msg = if (isArabic) {
                    "تعذر بدء المكالمة. تأكد أنكما صديقان بدون حظر."
                } else {
                    "Could not start call. Ensure you are unblocked friends."
                }
                failLocalOnly(msg)
            }.onSuccess { callId ->
                _callState.value = _callState.value?.copy(callId = callId)
                observeActiveCall(callId, isOutgoing = true)
                observeRemoteCandidates(callId)
                startRingTimeout(callId, peerUid, isArabic)
                client.createOffer(
                    iceRestart = false,
                    onSuccess = { sdp ->
                        lastOfferSdp = sdp
                        viewModelScope.launch {
                            signalingRepo.publishOffer(callId, sdp)
                        }
                    },
                    onError = { err ->
                        viewModelScope.launch {
                            setCallFailed(callId, err)
                        }
                    }
                )
            }
        }
    }

    fun acceptIncomingCall(call: CallLog, me: UserAccount, isArabic: Boolean) {
        if (_callState.value != null) return
        currentAccount = me
        _incomingRing.value = null
        audioController.stopRinging()
        endingInProgress = false
        remoteSdpApplied = false
        lastOfferSdp = null
        lastAnswerSdp = null
        consumedCandidateIds.clear()

        val callType = call.typeEnum()
        val isVideo = callType == CallType.VIDEO
        audioController.acquireCallAudio(defaultSpeakerOn = isVideo)

        _callState.value = ActiveCallUiState(
            callId = call.id,
            peerUid = call.callerUid,
            peerName = call.callerDisplayName,
            peerUsername = call.callerUsername,
            peerColor = call.callerAvatarColor,
            callType = callType,
            isOutgoing = false,
            phase = CallUiPhase.CONNECTING,
            isSpeakerOn = isVideo,
            isCameraEnabled = isVideo
        )

        val client = createWebRtcClient(isVideo, role = "answer", callIdProvider = { call.id })
        val initRes = client.initialize()
        if (initRes.isFailure) {
            viewModelScope.launch {
                signalingRepo.endOrMissCall(
                    call.id, call.callerUid, me, 0L,
                    wasMissed = false, wasFailed = true,
                    mediaError = initRes.exceptionOrNull()?.localizedMessage
                )
                failLocalOnly(if (isArabic) "تعذر تشغيل الميكروفون/الكاميرا" else "Failed to start mic/camera")
            }
            return
        }
        webRtcClient = client
        attachPendingRenderers(client)

        viewModelScope.launch {
            signalingRepo.acceptCall(call.id)
                .onFailure {
                    failLocalOnly(if (isArabic) "تعذر قبول المكالمة (ربما تم إنهاؤها أو حظرك)" else "Could not accept call")
                }
                .onSuccess {
                    observeActiveCall(call.id, isOutgoing = false)
                    observeRemoteCandidates(call.id)
                    if (!call.offerSdp.isNullOrBlank()) {
                        applyOfferAndSendAnswer(client, call.id, call.offerSdp)
                    }
                }
        }
    }

    fun rejectIncomingCall(call: CallLog, me: UserAccount) {
        _incomingRing.value = null
        audioController.stopRinging()
        viewModelScope.launch {
            signalingRepo.rejectCall(call.id, call.callerUid, me)
        }
    }

    fun retryConnection() {
        val st = _callState.value ?: return
        val client = webRtcClient ?: return
        if (st.callId.isBlank()) return
        _callState.value = st.copy(phase = CallUiPhase.CONNECTING, errorMessage = null)
        if (st.isOutgoing) {
            client.createOffer(
                iceRestart = true,
                onSuccess = { sdp ->
                    lastOfferSdp = sdp
                    viewModelScope.launch {
                        signalingRepo.publishOffer(st.callId, sdp)
                        signalingRepo.updateCallState(st.callId, CallSessionState.CONNECTING)
                    }
                },
                onError = { err ->
                    viewModelScope.launch { setCallFailed(st.callId, err) }
                }
            )
        } else {
            viewModelScope.launch {
                signalingRepo.updateCallState(st.callId, CallSessionState.CONNECTING)
            }
        }
    }

    fun hangUp(isArabic: Boolean) {
        val st = _callState.value ?: run {
            cleanupResources()
            return
        }
        if (endingInProgress) return
        endingInProgress = true
        val duration = st.durationSec
        val wasMissed = st.phase == CallUiPhase.OUTGOING_RINGING || (duration == 0L && st.phase != CallUiPhase.CONNECTED)
        val wasFailed = st.phase == CallUiPhase.FAILED
        val me = currentAccount
        val callId = st.callId
        val peerUid = st.peerUid
        cleanupResources()
        if (me != null && callId.isNotBlank()) {
            viewModelScope.launch {
                signalingRepo.endOrMissCall(callId, peerUid, me, duration, wasMissed = wasMissed && !wasFailed, wasFailed = wasFailed)
                signalingRepo.cleanupCandidates(callId)
            }
        }
        _callEventMessage.value = if (duration >= 1L) {
            if (isArabic) "انتهت المكالمة (${VyroValidation.formatCallDuration(duration)})"
            else "Call ended (${VyroValidation.formatCallDuration(duration)})"
        } else null
    }

    fun toggleMute() {
        val current = _callState.value ?: return
        val next = !current.isMuted
        webRtcClient?.setMicEnabled(!next)
        _callState.value = current.copy(isMuted = next)
    }

    fun toggleSpeaker() {
        val current = _callState.value ?: return
        val next = !current.isSpeakerOn
        audioController.setSpeakerphoneEnabled(next)
        _callState.value = current.copy(isSpeakerOn = next)
    }

    fun toggleCamera() {
        val current = _callState.value ?: return
        val next = !current.isCameraEnabled
        webRtcClient?.setCameraEnabled(next)
        _callState.value = current.copy(isCameraEnabled = next)
    }

    fun switchCamera() {
        webRtcClient?.switchCamera { isFront ->
            _callState.value = _callState.value?.copy(isFrontCamera = isFront)
        }
    }

    fun bindLocalRenderer(renderer: SurfaceViewRenderer) {
        pendingLocalRenderer = renderer
        webRtcClient?.attachLocalRenderer(renderer)
    }

    fun bindRemoteRenderer(renderer: SurfaceViewRenderer) {
        pendingRemoteRenderer = renderer
        webRtcClient?.attachRemoteRenderer(renderer)
    }

    private fun attachPendingRenderers(client: VyroWebRtcClient) {
        pendingLocalRenderer?.let { client.attachLocalRenderer(it) }
        pendingRemoteRenderer?.let { client.attachRemoteRenderer(it) }
    }

    private fun createWebRtcClient(
        enableVideo: Boolean,
        role: String,
        callIdProvider: () -> String
    ): VyroWebRtcClient {
        return VyroWebRtcClient(
            context = getApplication(),
            enableVideo = enableVideo,
            listener = object : VyroWebRtcListener {
                override fun onLocalIceCandidate(candidate: IceCandidate) {
                    val cId = callIdProvider()
                    if (cId.isBlank()) return
                    viewModelScope.launch {
                        signalingRepo.addIceCandidate(
                            callId = cId,
                            role = role,
                            sdpMid = candidate.sdpMid ?: "0",
                            sdpMLineIndex = candidate.sdpMLineIndex,
                            candidate = candidate.sdp
                        )
                    }
                }

                override fun onConnectionStatusChanged(status: WebRtcConnectionStatus) {
                    val st = _callState.value ?: return
                    when (status) {
                        WebRtcConnectionStatus.CONNECTED -> {
                            ringTimeoutJob?.cancel()
                            if (st.phase != CallUiPhase.CONNECTED) {
                                _callState.value = st.copy(phase = CallUiPhase.CONNECTED, errorMessage = null)
                                startDurationTimer()
                                if (st.callId.isNotBlank()) {
                                    viewModelScope.launch {
                                        signalingRepo.updateCallState(st.callId, CallSessionState.CONNECTED)
                                    }
                                }
                            }
                        }
                        WebRtcConnectionStatus.RECONNECTING -> {
                            _callState.value = st.copy(phase = CallUiPhase.RECONNECTING)
                        }
                        WebRtcConnectionStatus.FAILED -> {
                            _callState.value = st.copy(
                                phase = CallUiPhase.FAILED,
                                errorMessage = "ICE connection failed. Networks behind strict symmetric NAT may need a TURN relay."
                            )
                            if (st.callId.isNotBlank()) {
                                viewModelScope.launch {
                                    signalingRepo.updateCallState(st.callId, CallSessionState.FAILED, "ICE_FAILED")
                                }
                            }
                        }
                        WebRtcConnectionStatus.CONNECTING -> {
                            if (st.phase == CallUiPhase.OUTGOING_RINGING || st.phase == CallUiPhase.RECONNECTING) {
                                _callState.value = st.copy(phase = CallUiPhase.CONNECTING)
                            }
                        }
                        else -> Unit
                    }
                }

                override fun onRemoteVideoTrackAvailable(track: VideoTrack) {
                    _callState.value = _callState.value?.copy(hasRemoteVideo = true)
                }

                override fun onMediaError(message: String) {
                    _callState.value = _callState.value?.copy(errorMessage = message)
                }
            }
        )
    }

    private fun observeActiveCall(callId: String, isOutgoing: Boolean) {
        callDocJob?.cancel()
        callDocJob = viewModelScope.launch {
            signalingRepo.observeCall(callId).collect { call ->
                if (call == null) {
                    cleanupResources()
                    return@collect
                }
                when (call.sessionStateEnum()) {
                    CallSessionState.REJECTED,
                    CallSessionState.ENDED,
                    CallSessionState.MISSED -> {
                        if (!endingInProgress) {
                            cleanupResources()
                        }
                        return@collect
                    }
                    CallSessionState.ACCEPTED -> {
                        if (isOutgoing) {
                            ringTimeoutJob?.cancel()
                            val cur = _callState.value
                            if (cur != null && cur.phase == CallUiPhase.OUTGOING_RINGING) {
                                _callState.value = cur.copy(phase = CallUiPhase.CONNECTING)
                            }
                        }
                    }
                    else -> Unit
                }

                val client = webRtcClient ?: return@collect
                if (isOutgoing && !call.answerSdp.isNullOrBlank() && call.answerSdp != lastAnswerSdp) {
                    lastAnswerSdp = call.answerSdp
                    client.setRemoteDescription(SessionDescription.Type.ANSWER, call.answerSdp) { ok, err ->
                        if (ok) remoteSdpApplied = true
                        else if (err != null) _callState.value = _callState.value?.copy(errorMessage = err)
                    }
                } else if (!isOutgoing && !call.offerSdp.isNullOrBlank() && call.offerSdp != lastOfferSdp) {
                    applyOfferAndSendAnswer(client, callId, call.offerSdp)
                }
            }
        }
    }

    private fun applyOfferAndSendAnswer(client: VyroWebRtcClient, callId: String, offerSdp: String) {
        lastOfferSdp = offerSdp
        client.setRemoteDescription(SessionDescription.Type.OFFER, offerSdp) { ok, err ->
            if (!ok) {
                viewModelScope.launch { setCallFailed(callId, err ?: "Invalid offer SDP") }
                return@setRemoteDescription
            }
            remoteSdpApplied = true
            client.createAnswer(
                onSuccess = { answerSdp ->
                    lastAnswerSdp = answerSdp
                    viewModelScope.launch {
                        signalingRepo.publishAnswer(callId, answerSdp)
                    }
                },
                onError = { ansErr ->
                    viewModelScope.launch { setCallFailed(callId, ansErr) }
                }
            )
        }
    }

    private fun observeRemoteCandidates(callId: String) {
        candidatesJob?.cancel()
        candidatesJob = viewModelScope.launch {
            signalingRepo.observeRemoteCandidates(callId, myUid).collect { records ->
                val client = webRtcClient ?: return@collect
                records.forEach { rec ->
                    if (rec.id.isNotBlank() && consumedCandidateIds.add(rec.id)) {
                        client.addRemoteIceCandidate(rec.sdpMid, rec.sdpMLineIndex, rec.candidate)
                    }
                }
            }
        }
    }

    private fun startRingTimeout(callId: String, peerUid: String, isArabic: Boolean) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = viewModelScope.launch {
            delay(VyroValidation.CALL_RING_TIMEOUT_MS)
            val st = _callState.value ?: return@launch
            if (st.callId == callId && st.phase == CallUiPhase.OUTGOING_RINGING) {
                val me = currentAccount
                cleanupResources()
                if (me != null) {
                    signalingRepo.endOrMissCall(callId, peerUid, me, 0L, wasMissed = true)
                    signalingRepo.cleanupCandidates(callId)
                }
                _callEventMessage.value = if (isArabic) "لم يتم الرد على المكالمة" else "No answer"
            }
        }
    }

    private fun startDurationTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _callState.value ?: break
                if (cur.phase == CallUiPhase.CONNECTED || cur.phase == CallUiPhase.RECONNECTING) {
                    _callState.value = cur.copy(durationSec = cur.durationSec + 1L)
                }
            }
        }
    }

    private suspend fun setCallFailed(callId: String, error: String) {
        _callState.value = _callState.value?.copy(phase = CallUiPhase.FAILED, errorMessage = error)
        signalingRepo.updateCallState(callId, CallSessionState.FAILED, error)
    }

    private fun failLocalOnly(error: String) {
        _callEventMessage.value = error
        cleanupResources()
    }

    private fun cleanupResources() {
        callDocJob?.cancel(); callDocJob = null
        candidatesJob?.cancel(); candidatesJob = null
        timerJob?.cancel(); timerJob = null
        ringTimeoutJob?.cancel(); ringTimeoutJob = null
        webRtcClient?.dispose()
        webRtcClient = null
        pendingLocalRenderer = null
        pendingRemoteRenderer = null
        consumedCandidateIds.clear()
        remoteSdpApplied = false
        audioController.release()
        _callState.value = null
        endingInProgress = false
    }

    override fun onCleared() {
        incomingJob?.cancel()
        cleanupResources()
        super.onCleared()
    }
}
