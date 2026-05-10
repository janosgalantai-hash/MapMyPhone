package com.mapmyphone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.mapmyphone.service.SmbServerService
import com.mapmyphone.ui.MainScreen
import com.mapmyphone.ui.ServerUiState
import com.mapmyphone.ui.SplashScreen
import com.mapmyphone.ui.theme.MapMyPhoneTheme
import com.mapmyphone.util.FileAccessHelper

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MapMyPhoneTheme {
                var showSplash by remember { mutableStateOf(true) }

                if (showSplash) {
                    SplashScreen(onComplete = { showSplash = false })
                } else {
                    MainContent()
                }
            }
        }
    }

    @Composable
    private fun MainContent() {
        var uiState by remember { mutableStateOf(ServerUiState(ipAddress = getLocalIpAddress(this))) }

        val folderLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree()
        ) { uri: Uri? ->
            if (uri != null) {
                FileAccessHelper.getUriPermission(this, uri)
                val displayPath = uri.lastPathSegment ?: uri.toString()
                uiState = uiState.copy(selectedUri = uri, selectedPath = displayPath)
            }
        }

        Scaffold { innerPadding ->
            MainScreen(
                state = uiState,
                onSelectFolder = { FileAccessHelper.openDirectoryPicker(folderLauncher) },
                onToggleServer = {
                    if (uiState.isRunning) {
                        stopServer()
                        uiState = uiState.copy(isRunning = false)
                    } else {
                        val uri = uiState.selectedUri ?: return@MainScreen
                        startServer(uri, uiState.ipAddress)
                        uiState = uiState.copy(isRunning = true)
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    private fun startServer(uri: Uri, ip: String) {
        val intent = Intent(this, SmbServerService::class.java).apply {
            action = SmbServerService.ACTION_START
            putExtra(SmbServerService.EXTRA_URI, uri.toString())
            putExtra(SmbServerService.EXTRA_IP, ip)
        }
        startForegroundService(intent)
    }

    private fun stopServer() {
        startService(Intent(this, SmbServerService::class.java).apply {
            action = SmbServerService.ACTION_STOP
        })
    }

    private fun getLocalIpAddress(context: Context): String {
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ip = wifiManager.connectionInfo.ipAddress
        return if (ip == 0) "" else String.format(
            "%d.%d.%d.%d",
            ip and 0xff,
            ip shr 8 and 0xff,
            ip shr 16 and 0xff,
            ip shr 24 and 0xff
        )
    }
}
