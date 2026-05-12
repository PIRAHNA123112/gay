package com.your.chatmedia.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.your.chatmedia.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class CallViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application
    private val webSocketManager = WebSocketManager()
    private lateinit var webRTCManager: WebRTCManager
    
    private val _uiState = MutableStateFlow(CallUiState())
    val uiState: StateFlow<CallUiState> = _uiState.asStateFlow()
    
    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()
    
    private val _roomId = MutableStateFlow("")
    val roomId: StateFlow<String> = _roomId.asStateFlow()
    
    init {
        observeWebSocketMessages()
        observeConnectionState()
    }
    
    private fun observeWebSocketMessages() {
        viewModelScope.launch {
            webSocketManager.messages.collect { messages ->
                val latestMessage = messages.lastOrNull()
                latestMessage?.let { message ->
                    when (message.type) {
                        "room_created" -> {
                            _roomId.value = message.roomId ?: ""
                            _uiState.value = _uiState.value.copy(
                                isInRoom = true,
                                isRoomCreator = true,
                                currentRoomId = message.roomId
                            )
                        }
                        "room_joined" -> {
                            _roomId.value = message.roomId ?: ""
                            _uiState.value = _uiState.value.copy(
                                isInRoom = true,
                                isRoomCreator = false,
                                currentRoomId = message.roomId
                            )
                        }
                        "user_joined" -> {
                            if (!_uiState.value.isCallActive && !_uiState.value.isRoomCreator) {
                                // Инициируем звонок если мы не создатель комнаты
                                initializeWebRTC()
                                startCall()
                            }
                        }
                        "offer" -> {
                            message.offer?.let { offer ->
                                handleIncomingOffer(offer, message.targetUserId ?: "")
                            }
                        }
                        "answer" -> {
                            message.answer?.let { answer ->
                                handleIncomingAnswer(answer)
                            }
                        }
                        "ice_candidate" -> {
                            message.candidate?.let { candidate ->
                                handleIceCandidate(candidate)
                            }
                        }
                        "error" -> {
                            _uiState.value = _uiState.value.copy(
                                error = message.message ?: "Произошла ошибка"
                            )
                        }
                    }
                }
            }
        }
    }
    
    private fun observeConnectionState() {
        viewModelScope.launch {
            webSocketManager.connectionState.collect { state ->
                _uiState.value = _uiState.value.copy(
                    connectionState = state
                )
            }
        }
    }
    
    fun connectToServer() {
        webSocketManager.connect()
    }
    
    fun createRoom(userName: String) {
        _userName.value = userName
        webSocketManager.createRoom(userName)
    }
    
    fun joinRoom(roomId: String, userName: String) {
        _userName.value = userName
        _roomId.value = roomId
        webSocketManager.joinRoom(roomId, userName)
    }
    
    fun leaveRoom() {
        webSocketManager.leaveRoom()
        _uiState.value = CallUiState()
        _roomId.value = ""
        if (::webRTCManager.isInitialized) {
            webRTCManager.dispose()
        }
    }
    
    private fun initializeWebRTC() {
        if (!::webRTCManager.isInitialized) {
            webRTCManager = WebRTCManager(context)
            webRTCManager.initializeLocalMedia(
                isAudioEnabled = _uiState.value.isAudioEnabled,
                isVideoEnabled = _uiState.value.isVideoEnabled
            )
        }
    }
    
    private fun startCall() {
        initializeWebRTC()
        webRTCManager.createPeerConnection()
        webRTCManager.createOffer()
        _uiState.value = _uiState.value.copy(isCallActive = true)
    }
    
    private fun handleIncomingOffer(offer: String, targetUserId: String) {
        initializeWebRTC()
        webRTCManager.createPeerConnection()
        webRTCManager.handleOffer(offer, targetUserId)
        _uiState.value = _uiState.value.copy(isCallActive = true)
    }
    
    private fun handleIncomingAnswer(answer: String) {
        if (::webRTCManager.isInitialized) {
            webRTCManager.handleAnswer(answer)
        }
    }
    
    private fun handleIceCandidate(candidate: String) {
        if (::webRTCManager.isInitialized) {
            webRTCManager.handleIceCandidate(candidate)
        }
    }
    
    fun toggleAudio() {
        val newState = !_uiState.value.isAudioEnabled
        _uiState.value = _uiState.value.copy(isAudioEnabled = newState)
        
        if (::webRTCManager.isInitialized) {
            webRTCManager.toggleAudio(newState)
        }
    }
    
    fun toggleVideo() {
        val newState = !_uiState.value.isVideoEnabled
        _uiState.value = _uiState.value.copy(isVideoEnabled = newState)
        
        if (::webRTCManager.isInitialized) {
            webRTCManager.toggleVideo(newState)
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    override fun onCleared() {
        super.onCleared()
        webSocketManager.disconnect()
        if (::webRTCManager.isInitialized) {
            webRTCManager.dispose()
        }
    }
}

data class CallUiState(
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isInRoom: Boolean = false,
    val isRoomCreator: Boolean = false,
    val isCallActive: Boolean = false,
    val isAudioEnabled: Boolean = true,
    val isVideoEnabled: Boolean = true,
    val currentRoomId: String? = null,
    val error: String? = null
)
