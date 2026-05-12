package com.your.chatmedia.data

import android.content.Context
import org.webrtc.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WebRTCManager(private val context: Context) {
    private val peerConnectionFactory: PeerConnectionFactory
    private val eglBase: EglBase = EglBase.create()
    
    private var localPeerConnection: PeerConnection? = null
    private var localVideoTrack: VideoTrack? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoSource: VideoSource? = null
    private var localAudioSource: AudioSource? = null
    
    private val _localVideoSink = MutableStateFlow<VideoSink?>(null)
    val localVideoSink: StateFlow<VideoSink?> = _localVideoSink.asStateFlow()
    
    private val _remoteVideoSink = MutableStateFlow<VideoSink?>(null)
    val remoteVideoSink: StateFlow<VideoSink?> = _remoteVideoSink.asStateFlow()
    
    private val _connectionState = MutableStateFlow<PeerConnectionState>(PeerConnectionState.NEW)
    val connectionState: StateFlow<PeerConnectionState> = _connectionState.asStateFlow()
    
    private val webSocketManager = WebSocketManager()
    
    init {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .createInitializationOptions()
        )
        
        val options = PeerConnectionFactory.Options()
        
        val encoderFactory = DefaultVideoEncoderFactory(
            eglBase.eglBaseContext,
            true,
            true
        )
        
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        
        peerConnectionFactory = PeerConnectionFactory.builder()
            .setOptions(options)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }
    
    fun initializeLocalMedia(isAudioEnabled: Boolean = true, isVideoEnabled: Boolean = true) {
        // Инициализация видео
        if (isVideoEnabled) {
            localVideoSource = peerConnectionFactory.createVideoSource(false)
            localVideoTrack = peerConnectionFactory.createVideoTrack("ARDAMSv0", localVideoSource)
            
            // Запуск камеры
            val surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
            val cameraCapturer = Camera2Enumerator(context).run {
                deviceNames.find { isFrontFacing(it) }?.let {
                    createCapturer(it, surfaceTextureHelper)
                }
            }
            
            cameraCapturer?.let {
                localVideoSource?.capturer = it
                localVideoTrack?.addSink(object : VideoSink {
                    override fun onFrame(frame: VideoFrame) {
                        _localVideoSink.value = this
                    }
                })
            }
        }
        
        // Инициализация аудио
        if (isAudioEnabled) {
            localAudioSource = peerConnectionFactory.createAudioSource(MediaConstraints())
            localAudioTrack = peerConnectionFactory.createAudioTrack("ARDAMSa0", localAudioSource)
        }
    }
    
    fun createPeerConnection(): PeerConnection? {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302")
                .createIceServer()
        )
        
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConfiguration.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        
        val peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {
                when (p0) {
                    PeerConnection.IceConnectionState.CONNECTED -> {
                        _connectionState.value = PeerConnectionState.CONNECTED
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _connectionState.value = PeerConnectionState.DISCONNECTED
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _connectionState.value = PeerConnectionState.FAILED
                    }
                    else -> {}
                }
            }
            
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(p0: IceCandidate?) {
                p0?.let { candidate ->
                    webSocketManager.sendIceCandidate(
                        targetUserId = "", // Будет установлено при соединении
                        candidate = candidate.sdp
                    )
                }
            }
            
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(p0: MediaStream?) {
                p0?.videoTracks?.get(0)?.let { videoTrack ->
                    videoTrack.addSink(object : VideoSink {
                        override fun onFrame(frame: VideoFrame) {
                            _remoteVideoSink.value = this
                        }
                    })
                }
            }
            
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {
                p0?.track()?.let { track ->
                    if (track is VideoTrack) {
                        track.addSink(object : VideoSink {
                            override fun onFrame(frame: VideoFrame) {
                                _remoteVideoSink.value = this
                            }
                        })
                    }
                }
            }
        })
        
        localPeerConnection = peerConnection
        
        // Добавление локальных треков
        localAudioTrack?.let { peerConnection.addTrack(it, listOf("ARDAMS")) }
        localVideoTrack?.let { peerConnection.addTrack(it, listOf("ARDAMS")) }
        
        return peerConnection
    }
    
    fun createOffer(): String? {
        val peerConnection = localPeerConnection ?: return null
        
        return try {
            val sdpFuture = peerConnection.createOffer(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {
                    p0?.let { desc ->
                        peerConnection.setLocalDescription(object : SdpObserver {
                            override fun onCreateSuccess(p0: SessionDescription?) {}
                            override fun onSetSuccess() {
                                webSocketManager.sendOffer(
                                    targetUserId = "", // Будет установлено
                                    offer = desc.description
                                )
                            }
                            override fun onCreateFailure(p0: String?) {}
                            override fun onSetFailure(p0: String?) {}
                        }, desc)
                    }
                }
                
                override fun onSetSuccess() {}
                override fun onCreateFailure(p0: String?) {}
                override fun onSetFailure(p0: String?) {}
            }, MediaConstraints())
            
            null
        } catch (e: Exception) {
            null
        }
    }
    
    fun handleOffer(offer: String, targetUserId: String): String? {
        val peerConnection = localPeerConnection ?: return null
        
        return try {
            val sessionDescription = SessionDescription(SessionDescription.Type.OFFER, offer)
            peerConnection.setRemoteDescription(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {
                    createAnswer(targetUserId)
                }
                override fun onCreateFailure(p0: String?) {}
                override fun onSetFailure(p0: String?) {}
            }, sessionDescription)
            
            null
        } catch (e: Exception) {
            null
        }
    }
    
    private fun createAnswer(targetUserId: String): String? {
        val peerConnection = localPeerConnection ?: return null
        
        return try {
            peerConnection.createAnswer(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {
                    p0?.let { desc ->
                        peerConnection.setLocalDescription(object : SdpObserver {
                            override fun onCreateSuccess(p0: SessionDescription?) {}
                            override fun onSetSuccess() {
                                webSocketManager.sendAnswer(targetUserId, desc.description)
                            }
                            override fun onCreateFailure(p0: String?) {}
                            override fun onSetFailure(p0: String?) {}
                        }, desc)
                    }
                }
                
                override fun onSetSuccess() {}
                override fun onCreateFailure(p0: String?) {}
                override fun onSetFailure(p0: String?) {}
            }, MediaConstraints())
            
            null
        } catch (e: Exception) {
            null
        }
    }
    
    fun handleAnswer(answer: String) {
        val peerConnection = localPeerConnection ?: return
        
        try {
            val sessionDescription = SessionDescription(SessionDescription.Type.ANSWER, answer)
            peerConnection.setRemoteDescription(object : SdpObserver {
                override fun onCreateSuccess(p0: SessionDescription?) {}
                override fun onSetSuccess() {}
                override fun onCreateFailure(p0: String?) {}
                override fun onSetFailure(p0: String?) {}
            }, sessionDescription)
        } catch (e: Exception) {
            // Обработка ошибки
        }
    }
    
    fun handleIceCandidate(candidate: String) {
        val peerConnection = localPeerConnection ?: return
        
        try {
            val iceCandidate = IceCandidate("0", 0, candidate)
            peerConnection.addIceCandidate(iceCandidate)
        } catch (e: Exception) {
            // Обработка ошибки
        }
    }
    
    fun toggleAudio(isEnabled: Boolean) {
        localAudioTrack?.setEnabled(isEnabled)
        webSocketManager.toggleAudio(isEnabled)
    }
    
    fun toggleVideo(isEnabled: Boolean) {
        localVideoTrack?.setEnabled(isEnabled)
        webSocketManager.toggleVideo(isEnabled)
    }
    
    fun dispose() {
        localPeerConnection?.close()
        localPeerConnection = null
        
        localVideoSource?.dispose()
        localAudioSource?.dispose()
        
        peerConnectionFactory.dispose()
        eglBase.release()
        
        webSocketManager.disconnect()
    }
}
