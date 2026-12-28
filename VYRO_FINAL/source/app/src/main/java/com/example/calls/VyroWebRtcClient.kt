package com.example.calls

import android.content.Context
import android.util.Log
import com.example.core.VyroValidation
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.atomic.AtomicBoolean

enum class WebRtcConnectionStatus {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED,
    CLOSED
}

interface VyroWebRtcListener {
    fun onLocalIceCandidate(candidate: IceCandidate)
    fun onConnectionStatusChanged(status: WebRtcConnectionStatus)
    fun onRemoteVideoTrackAvailable(track: VideoTrack)
    fun onMediaError(message: String)
}

/**
 * Real Peer-to-Peer WebRTC engine powered by open-source libwebrtc (stream-webrtc-android).
 * Uses ONLY free public Google STUN servers by default — zero paid TURN servers or cloud relay keys.
 * Note: Symmetric NAT / strict carrier firewalls may require a self-hosted or approved TURN relay.
 */
class VyroWebRtcClient(
    private val context: Context,
    private val enableVideo: Boolean,
    private val listener: VyroWebRtcListener
) {
    private val tag = "VyroWebRtcClient"
    private val disposed = AtomicBoolean(false)

    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var isFrontCamera: Boolean = true
    private var hasAnyCamera: Boolean = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private var remoteDescriptionSet: Boolean = false

    companion object {
        private val factoryInitialized = AtomicBoolean(false)

        fun ensureInitialized(appContext: Context) {
            if (factoryInitialized.compareAndSet(false, true)) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
            }
        }
    }

    fun initialize(): Result<Unit> {
        return try {
            ensureInitialized(context.applicationContext)
            val audioDeviceModule = JavaAudioDeviceModule.builder(context.applicationContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()

            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

            val pcFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioDeviceModule)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .setOptions(PeerConnectionFactory.Options())
                .createPeerConnectionFactory()
            audioDeviceModule.release()
            factory = pcFactory

            val iceServers = VyroValidation.FREE_STUN_SERVERS.map { url ->
                PeerConnection.IceServer.builder(url).createIceServer()
            }
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceTransportsType = PeerConnection.IceTransportsType.ALL
            }

            val pc = pcFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    if (!disposed.get()) listener.onLocalIceCandidate(candidate)
                }

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
                    if (disposed.get()) return
                    Log.d(tag, "ICE connection state: $newState")
                    val mapped = when (newState) {
                        PeerConnection.IceConnectionState.NEW,
                        PeerConnection.IceConnectionState.CHECKING -> WebRtcConnectionStatus.CONNECTING
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> WebRtcConnectionStatus.CONNECTED
                        PeerConnection.IceConnectionState.DISCONNECTED -> WebRtcConnectionStatus.RECONNECTING
                        PeerConnection.IceConnectionState.FAILED -> WebRtcConnectionStatus.FAILED
                        PeerConnection.IceConnectionState.CLOSED -> WebRtcConnectionStatus.CLOSED
                    }
                    listener.onConnectionStatusChanged(mapped)
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack && !disposed.get()) {
                        remoteVideoTrack = track
                        track.setEnabled(true)
                        remoteRenderer?.let { track.addSink(it) }
                        listener.onRemoteVideoTrackAvailable(track)
                    }
                }

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack && !disposed.get()) {
                        remoteVideoTrack = track
                        track.setEnabled(true)
                        remoteRenderer?.let { track.addSink(it) }
                        listener.onRemoteVideoTrackAvailable(track)
                    }
                }

                override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
                override fun onAddStream(p0: MediaStream?) = Unit
                override fun onRemoveStream(p0: MediaStream?) = Unit
                override fun onDataChannel(p0: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
            }) ?: return Result.failure(IllegalStateException("Could not create PeerConnection"))

            peerConnection = pc

            // Local Audio Track
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            val aSource = pcFactory.createAudioSource(audioConstraints)
            audioSource = aSource
            val aTrack = pcFactory.createAudioTrack("vyro_audio_0", aSource)
            aTrack.setEnabled(true)
            localAudioTrack = aTrack
            pc.addTrack(aTrack, listOf("vyro_stream"))

            // Local Video Track (only when video call)
            if (enableVideo) {
                setupLocalVideo(pcFactory, pc)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to initialize WebRTC", e)
            listener.onMediaError(e.localizedMessage ?: "WebRTC init failed")
            Result.failure(e)
        }
    }

    private fun setupLocalVideo(pcFactory: PeerConnectionFactory, pc: PeerConnection) {
        val capturer = createCameraCapturer()
        if (capturer == null) {
            hasAnyCamera = false
            listener.onMediaError("No camera available on this device")
            return
        }
        hasAnyCamera = true
        videoCapturer = capturer
        val texHelper = SurfaceTextureHelper.create("VyroCaptureThread", eglBase.eglBaseContext)
        surfaceTextureHelper = texHelper
        val vSource = pcFactory.createVideoSource(capturer.isScreencast)
        videoSource = vSource
        capturer.initialize(texHelper, context.applicationContext, vSource.capturerObserver)
        try {
            capturer.startCapture(640, 480, 24)
        } catch (e: Exception) {
            listener.onMediaError(e.localizedMessage ?: "Camera capture failed")
        }
        val vTrack = pcFactory.createVideoTrack("vyro_video_0", vSource)
        vTrack.setEnabled(true)
        localVideoTrack = vTrack
        localRenderer?.let {
            it.setMirror(isFrontCamera)
            vTrack.addSink(it)
        }
        pc.addTrack(vTrack, listOf("vyro_stream"))
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(context)) {
            Camera2Enumerator(context)
        } else {
            Camera1Enumerator(true)
        }
        val names = enumerator.deviceNames
        val front = names.firstOrNull { enumerator.isFrontFacing(it) }
        if (front != null) {
            isFrontCamera = true
            enumerator.createCapturer(front, null)?.let { return it }
        }
        val back = names.firstOrNull { !enumerator.isFrontFacing(it) }
        if (back != null) {
            isFrontCamera = false
            enumerator.createCapturer(back, null)?.let { return it }
        }
        return null
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        if (disposed.get()) return
        if (localRenderer !== renderer) {
            try { localVideoTrack?.removeSink(localRenderer) } catch (_: Exception) {}
            localRenderer = renderer
            try {
                renderer.init(eglBase.eglBaseContext, null)
            } catch (_: IllegalStateException) {
                // Already initialized
            }
            renderer.setMirror(isFrontCamera)
            renderer.setEnableHardwareScaler(true)
            localVideoTrack?.addSink(renderer)
        }
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        if (disposed.get()) return
        if (remoteRenderer !== renderer) {
            try { remoteVideoTrack?.removeSink(remoteRenderer) } catch (_: Exception) {}
            remoteRenderer = renderer
            try {
                renderer.init(eglBase.eglBaseContext, null)
            } catch (_: IllegalStateException) {
                // Already initialized
            }
            renderer.setMirror(false)
            renderer.setEnableHardwareScaler(true)
            remoteVideoTrack?.addSink(renderer)
        }
    }

    fun createOffer(iceRestart: Boolean = false, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val pc = peerConnection ?: return onError("PeerConnection unavailable")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (enableVideo) "true" else "false"))
            if (iceRestart) {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription) {
                if (disposed.get()) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (!disposed.get()) onSuccess(desc.description)
                    }
                    override fun onSetFailure(error: String?) {
                        if (!disposed.get()) onError(error ?: "Failed to set local offer")
                    }
                }, desc)
            }
            override fun onCreateFailure(error: String?) {
                if (!disposed.get()) onError(error ?: "Failed to create offer")
            }
        }, constraints)
    }

    fun createAnswer(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val pc = peerConnection ?: return onError("PeerConnection unavailable")
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (enableVideo) "true" else "false"))
        }
        pc.createAnswer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(desc: SessionDescription) {
                if (disposed.get()) return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        if (!disposed.get()) onSuccess(desc.description)
                    }
                    override fun onSetFailure(error: String?) {
                        if (!disposed.get()) onError(error ?: "Failed to set local answer")
                    }
                }, desc)
            }
            override fun onCreateFailure(error: String?) {
                if (!disposed.get()) onError(error ?: "Failed to create answer")
            }
        }, constraints)
    }

    fun setRemoteDescription(type: SessionDescription.Type, sdp: String, onDone: (Boolean, String?) -> Unit) {
        val pc = peerConnection ?: return onDone(false, "PeerConnection unavailable")
        val desc = SessionDescription(type, sdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                if (disposed.get()) return
                synchronized(pendingRemoteCandidates) {
                    remoteDescriptionSet = true
                    pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
                    pendingRemoteCandidates.clear()
                }
                onDone(true, null)
            }
            override fun onSetFailure(error: String?) {
                if (!disposed.get()) onDone(false, error ?: "Failed to set remote SDP")
            }
        }, desc)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidateStr: String) {
        if (disposed.get()) return
        val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateStr)
        synchronized(pendingRemoteCandidates) {
            val pc = peerConnection
            if (remoteDescriptionSet && pc != null) {
                pc.addIceCandidate(candidate)
            } else {
                pendingRemoteCandidates.add(candidate)
            }
        }
    }

    fun setMicEnabled(enabled: Boolean) {
        localAudioTrack?.setEnabled(enabled)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun switchCamera(onDone: (isFront: Boolean) -> Unit = {}) {
        val capturer = videoCapturer ?: return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(front: Boolean) {
                isFrontCamera = front
                localRenderer?.setMirror(front)
                onDone(front)
            }
            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(tag, "Camera switch failed: $errorDescription")
            }
        })
    }

    fun isCameraAvailable(): Boolean = hasAnyCamera

    fun dispose() {
        if (!disposed.compareAndSet(false, true)) return
        try {
            localRenderer?.let { localVideoTrack?.removeSink(it) }
            remoteRenderer?.let { remoteVideoTrack?.removeSink(it) }
            localRenderer = null
            remoteRenderer = null
        } catch (_: Exception) {}
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {}
        try {
            videoCapturer?.dispose()
        } catch (_: Exception) {}
        videoCapturer = null
        try { localVideoTrack?.dispose() } catch (_: Exception) {}
        try { localAudioTrack?.dispose() } catch (_: Exception) {}
        try { videoSource?.dispose() } catch (_: Exception) {}
        try { audioSource?.dispose() } catch (_: Exception) {}
        try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
        try { peerConnection?.close() } catch (_: Exception) {}
        try { peerConnection?.dispose() } catch (_: Exception) {}
        try { factory?.dispose() } catch (_: Exception) {}
        try { eglBase.release() } catch (_: Exception) {}
        localVideoTrack = null
        localAudioTrack = null
        remoteVideoTrack = null
        videoSource = null
        audioSource = null
        surfaceTextureHelper = null
        peerConnection = null
        factory = null
    }
}

private open class SimpleSdpObserver : SdpObserver {
    override fun onCreateSuccess(desc: SessionDescription) = Unit
    override fun onSetSuccess() = Unit
    override fun onCreateFailure(error: String?) = Unit
    override fun onSetFailure(error: String?) = Unit
}
