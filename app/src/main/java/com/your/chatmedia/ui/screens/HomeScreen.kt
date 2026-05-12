package com.your.chatmedia.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.your.chatmedia.viewmodel.CallViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: CallViewModel = viewModel(),
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit
) {
    var userName by remember { mutableStateOf("") }
    var roomId by remember { mutableStateOf("") }
    var isCreatingRoom by remember { mutableStateOf(true) }
    
    val connectionState by viewModel.connectionState.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Заголовок
        Text(
            text = "Видеозвонки",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        
        Text(
            text = "Создайте комнату или присоединитесь к существующей",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        
        // Статус подключения
        ConnectionStatusCard(connectionState.toString())
        
        // Переключатель режима
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { isCreatingRoom = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCreatingRoom) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.surface
                )
            ) {
                Text(
                    "Создать комнату",
                    color = if (isCreatingRoom) 
                        MaterialTheme.colorScheme.onPrimary 
                    else 
                        MaterialTheme.colorScheme.onSurface
                )
            }
            
            Button(
                onClick = { isCreatingRoom = false },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isCreatingRoom) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.surface
                )
            ) {
                Text(
                    "Присоединиться",
                    color = if (!isCreatingRoom) 
                        MaterialTheme.colorScheme.onPrimary 
                    else 
                        MaterialTheme.colorScheme.onSurface
                )
            }
        }
        
        // Форма ввода
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Поле для имени пользователя
                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Ваше имя") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                
                // Поле для ID комнаты (только при присоединении)
                if (!isCreatingRoom) {
                    OutlinedTextField(
                        value = roomId,
                        onValueChange = { roomId = it },
                        label = { Text("ID комнаты") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                }
                
                // Кнопка действия
                Button(
                    onClick = {
                        if (userName.isNotBlank()) {
                            if (isCreatingRoom) {
                                viewModel.createRoom(userName)
                                onCreateRoom()
                            } else {
                                if (roomId.isNotBlank()) {
                                    viewModel.joinRoom(roomId, userName)
                                    onJoinRoom()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = userName.isNotBlank() && (isCreatingRoom || roomId.isNotBlank())
                ) {
                    Text(
                        text = if (isCreatingRoom) "Создать комнату" else "Присоединиться"
                    )
                }
            }
        }
        
        // Информация
        Text(
            text = "Без регистрации — просто введите имя и начните общение!",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConnectionStatusCard(status: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                status.contains("Connected") -> MaterialTheme.colorScheme.primaryContainer
                status.contains("Error") -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .let { modifier ->
                        when {
                            status.contains("Connected") -> 
                                modifier.background(MaterialTheme.colorScheme.primary)
                            status.contains("Error") -> 
                                modifier.background(MaterialTheme.colorScheme.error)
                            else -> 
                                modifier.background(MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
            )
            
            Text(
                text = when {
                    status.contains("Connected") -> "Подключено к серверу"
                    status.contains("Error") -> "Ошибка подключения"
                    else -> "Подключение к серверу..."
                },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
