package com.your.chatmedia.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.your.chatmedia.viewmodel.CallViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallScreen(
    viewModel: CallViewModel = viewModel(),
    onLeaveCall: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val roomId by viewModel.roomId.collectAsState()
    
    Box(modifier = Modifier.fillMaxSize()) {
        // Фон
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Верхняя панель с информацией
            TopCallBar(
                roomId = roomId,
                userName = userName,
                isRoomCreator = uiState.isRoomCreator,
                onLeaveCall = onLeaveCall
            )
            
            // Основная область с видео
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Место для удаленного видео
                RemoteVideoArea()
                
                // Место для локального видео (в углу)
                LocalVideoArea()
            }
            
            // Нижняя панель управления
            BottomControls(
                isAudioEnabled = uiState.isAudioEnabled,
                isVideoEnabled = uiState.isVideoEnabled,
                onToggleAudio = { viewModel.toggleAudio() },
                onToggleVideo = { viewModel.toggleVideo() },
                onLeaveCall = {
                    viewModel.leaveRoom()
                    onLeaveCall()
                }
            )
        }
        
        // Индикатор подключения
        ConnectionIndicator(uiState.connectionState.toString())
    }
}

@Composable
private fun TopCallBar(
    roomId: String,
    userName: String,
    isRoomCreator: Boolean,
    onLeaveCall: () -> Unit
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = "Комната: $roomId",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$userName ${if (isRoomCreator) "(создатель)" else "(участник)"}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        actions = {
            IconButton(onClick = onLeaveCall) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Завершить звонок",
                    tint = Color.Red
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Black.copy(alpha = 0.7f),
            titleContentColor = Color.White,
            actionIconContentColor = Color.White
        )
    )
}

@Composable
private fun RemoteVideoArea() {
    Box(
        modifier = Modifier
            .fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Заглушка для удаленного видео
        Card(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.DarkGray
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.Gray
                    )
                    Text(
                        text = "Ожидание собеседника...",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalVideoArea() {
    Box(
        modifier = Modifier
            .padding(16.dp)
            .size(120.dp, 160.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.DarkGray),
        contentAlignment = Alignment.Center
    ) {
        // Заглушка для локального видео
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = Color.Gray
            )
            Text(
                text = "Вы",
                color = Color.White,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun BottomControls(
    isAudioEnabled: Boolean,
    isVideoEnabled: Boolean,
    onToggleAudio: () -> Unit,
    onToggleVideo: () -> Unit,
    onLeaveCall: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Black.copy(alpha = 0.8f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Кнопка микрофона
            FloatingActionButton(
                onClick = onToggleAudio,
                containerColor = if (isAudioEnabled) 
                    Color.Gray.copy(alpha = 0.7f) 
                else 
                    Color.Red,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = if (isAudioEnabled) 
                        Icons.Default.Mic 
                    else 
                        Icons.Default.MicOff,
                    contentDescription = if (isAudioEnabled) 
                        "Выключить микрофон" 
                    else 
                        "Включить микрофон",
                    tint = Color.White
                )
            }
            
            // Кнопка видео
            FloatingActionButton(
                onClick = onToggleVideo,
                containerColor = if (isVideoEnabled) 
                    Color.Gray.copy(alpha = 0.7f) 
                else 
                    Color.Red,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = if (isVideoEnabled) 
                        Icons.Default.Videocam 
                    else 
                        Icons.Default.VideocamOff,
                    contentDescription = if (isVideoEnabled) 
                        "Выключить видео" 
                    else 
                        "Включить видео",
                    tint = Color.White
                )
            }
            
            // Кнопка завершения звонка
            FloatingActionButton(
                onClick = onLeaveCall,
                containerColor = Color.Red,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Завершить звонок",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun ConnectionIndicator(status: String) {
    if (status.contains("Error")) {
        Card(
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.TopCenter),
            colors = CardDefaults.cardColors(
                containerColor = Color.Red
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color.White
                )
                Text(
                    text = "Ошибка подключения",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
