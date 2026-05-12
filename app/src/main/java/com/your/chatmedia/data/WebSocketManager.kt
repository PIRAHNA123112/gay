package com.your.chatmedia.data

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import java.util.concurrent.TimeUnit

class WebSocketManager {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()
    
    private var webSocket: WebSocket? = null
    private val gson = Gson()
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    
    private val _messages = MutableStateFlow<List<WebSocketMessage>>(emptyList())
    val messages: StateFlow<List<WebSocketMessage>> = _messages.asStateFlow()
    
    private val _roomUsers = MutableStateFlow<List<RoomUser>>(emptyList())
    val roomUsers: StateFlow<List<RoomUser>> = _roomUsers.asStateFlow()
    
    private var currentUserId: String? = null
    private var currentRoomId: String? = null
    
    fun connect(serverUrl: String = "wss://gay.amvera.ru") {
        if (_connectionState.value is ConnectionState.Connected) return
        
        val request = Request.Builder()
            .url(serverUrl)
            .build()
        
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionState.value = ConnectionState.Connected
            }
            
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val message = gson.fromJson(text, WebSocketMessage::class.java)
                    handleMessage(message)
                } catch (e: JsonSyntaxException) {
                    // Обработка ошибки парсинга
                }
            }
            
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                _connectionState.value = ConnectionState.Disconnected
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionState.value = ConnectionState.Error(t.message ?: "Unknown error")
            }
        })
    }
    
    fun disconnect() {
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
        currentUserId = null
        currentRoomId = null
    }
    
    fun createRoom(userName: String) {
        val message = mapOf(
            "type" to "create_room",
            "userName" to userName
        )
        sendMessage(message)
    }
    
    fun joinRoom(roomId: String, userName: String) {
        val message = mapOf(
            "type" to "join_room",
            "roomId" to roomId,
            "userName" to userName
        )
        sendMessage(message)
    }
    
    fun leaveRoom() {
        if (currentRoomId != null) {
            val message = mapOf("type" to "leave_room")
            sendMessage(message)
            currentRoomId = null
            _roomUsers.value = emptyList()
        }
    }
    
    fun sendOffer(targetUserId: String, offer: String) {
        val message = mapOf(
            "type" to "offer",
            "targetUserId" to targetUserId,
            "offer" to offer
        )
        sendMessage(message)
    }
    
    fun sendAnswer(targetUserId: String, answer: String) {
        val message = mapOf(
            "type" to "answer",
            "targetUserId" to targetUserId,
            "answer" to answer
        )
        sendMessage(message)
    }
    
    fun sendIceCandidate(targetUserId: String, candidate: String) {
        val message = mapOf(
            "type" to "ice_candidate",
            "targetUserId" to targetUserId,
            "candidate" to candidate
        )
        sendMessage(message)
    }
    
    fun toggleAudio(isEnabled: Boolean) {
        val message = mapOf(
            "type" to "toggle_audio",
            "enabled" to isEnabled
        )
        sendMessage(message)
    }
    
    fun toggleVideo(isEnabled: Boolean) {
        val message = mapOf(
            "type" to "toggle_video",
            "enabled" to isEnabled
        )
        sendMessage(message)
    }
    
    private fun sendMessage(message: Map<String, Any>) {
        webSocket?.send(gson.toJson(message))
    }
    
    private fun handleMessage(message: WebSocketMessage) {
        when (message.type) {
            "connected" -> {
                currentUserId = message.userId
            }
            "room_created", "room_joined" -> {
                currentRoomId = message.roomId
                _messages.value = _messages.value + message
            }
            "user_joined" -> {
                val newUser = RoomUser(
                    id = message.userId ?: "",
                    name = message.userName ?: "Unknown",
                    isAudioEnabled = true,
                    isVideoEnabled = true
                )
                _roomUsers.value = _roomUsers.value + newUser
                _messages.value = _messages.value + message
            }
            "user_left" -> {
                _roomUsers.value = _roomUsers.value.filter { it.id != message.userId }
                _messages.value = _messages.value + message
            }
            "toggle_audio" -> {
                _roomUsers.value = _roomUsers.value.map { user ->
                    if (user.id == message.userId) {
                        user.copy(isAudioEnabled = message.enabled ?: true)
                    } else user
                }
            }
            "toggle_video" -> {
                _roomUsers.value = _roomUsers.value.map { user ->
                    if (user.id == message.userId) {
                        user.copy(isVideoEnabled = message.enabled ?: true)
                    } else user
                }
            }
            "error" -> {
                _connectionState.value = ConnectionState.Error(message.message ?: "Unknown error")
            }
        }
        
        // Добавляем все сообщения в список
        _messages.value = _messages.value + message
    }
}

data class WebSocketMessage(
    val type: String,
    val userId: String? = null,
    val userName: String? = null,
    val roomId: String? = null,
    val targetUserId: String? = null,
    val offer: String? = null,
    val answer: String? = null,
    val candidate: String? = null,
    val enabled: Boolean? = null,
    val userCount: Int? = null,
    val message: String? = null
)

data class RoomUser(
    val id: String,
    val name: String,
    val isAudioEnabled: Boolean,
    val isVideoEnabled: Boolean
)

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connected : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}
