package com.your.chatmedia.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionRequest(
    permissions: List<String>,
    onAllPermissionsGranted: () -> Unit,
    content: @Composable () -> Unit
) {
    val permissionStates = permissions.map { permission ->
        rememberPermissionState(permission) {}
    }
    
    val allPermissionsGranted = permissionStates.all { it.status.isGranted }
    val anyPermissionDenied = permissionStates.any { 
        !it.status.isGranted && !it.status.shouldShowRationale 
    }
    val shouldShowRationale = permissionStates.any { it.status.shouldShowRationale }
    
    LaunchedEffect(allPermissionsGranted) {
        if (allPermissionsGranted) {
            onAllPermissionsGranted()
        }
    }
    
    when {
        allPermissionsGranted -> {
            content()
        }
        shouldShowRationale -> {
            PermissionRationaleDialog(
                onRequestPermission = {
                    permissionStates.forEach { it.launchPermissionRequest() }
                },
                onDismiss = { /* Handle dismiss if needed */ }
            )
        }
        anyPermissionDenied -> {
            PermissionDeniedScreen(
                onRequestPermission = {
                    permissionStates.forEach { it.launchPermissionRequest() }
                }
            )
        }
        else -> {
            LoadingScreen()
        }
    }
}

@Composable
private fun PermissionRationaleDialog(
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Необходимы разрешения")
        },
        text = {
            Text(
                "Для видеозвонков необходим доступ к камере и микрофону. " +
                "Пожалуйста, предоставьте разрешения для продолжения."
            )
        },
        confirmButton = {
            TextButton(onClick = onRequestPermission) {
                Text("Предоставить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun PermissionDeniedScreen(
    onRequestPermission: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Разрешения не предоставлены",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Для работы приложения необходимы разрешения на доступ к камере и микрофону",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Button(onClick = onRequestPermission) {
                Text("Запросить разрешения")
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = "Загрузка...",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
