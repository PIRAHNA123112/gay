package com.your.chatmedia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.your.chatmedia.ui.components.PermissionRequest
import com.your.chatmedia.ui.screens.CallScreen
import com.your.chatmedia.ui.screens.HomeScreen
import com.your.chatmedia.ui.theme.ChatmediaTheme
import com.your.chatmedia.viewmodel.CallViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChatmediaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VideoCallApp()
                }
            }
        }
    }
}

@Composable
fun VideoCallApp() {
    val navController = rememberNavController()
    val viewModel: CallViewModel = viewModel()
    
    // Необходимые разрешения
    val permissions = listOf(
        android.Manifest.permission.CAMERA,
        android.Manifest.permission.RECORD_AUDIO,
        android.Manifest.permission.MODIFY_AUDIO_SETTINGS
    )
    
    PermissionRequest(
        permissions = permissions,
        onAllPermissionsGranted = {
            // Подключаемся к серверу при получении разрешений
            LaunchedEffect(Unit) {
                viewModel.connectToServer()
            }
        }
    ) {
        NavHost(
            navController = navController,
            startDestination = "home"
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onCreateRoom = {
                        navController.navigate("call")
                    },
                    onJoinRoom = {
                        navController.navigate("call")
                    }
                )
            }
            
            composable("call") {
                CallScreen(
                    viewModel = viewModel,
                    onLeaveCall = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}