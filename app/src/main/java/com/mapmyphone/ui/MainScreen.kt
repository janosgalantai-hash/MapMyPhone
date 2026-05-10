package com.mapmyphone.ui

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ServerUiState(
    val isRunning: Boolean = false,
    val selectedUri: Uri? = null,
    val selectedPath: String = "Not selected",
    val ipAddress: String = "",
    val port: Int = 8080
)

@Composable
fun MainScreen(
    state: ServerUiState,
    onSelectFolder: () -> Unit,
    onToggleServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        Text(
            text = "Map My Phone",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedButton(
            onClick = onSelectFolder,
            enabled = !state.isRunning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Select Folder")
        }

        Text(
            text = "Selected: ${state.selectedPath}",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusRow("Server", if (state.isRunning) "RUNNING" else "STOPPED")
                StatusRow("IP", state.ipAddress.ifEmpty { "—" })
                StatusRow("Port", state.port.toString())
            }
        }

        Button(
            onClick = onToggleServer,
            enabled = state.selectedUri != null || state.isRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isRunning) MaterialTheme.colorScheme.error
                                 else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(
                text = if (state.isRunning) "STOP SERVER" else "START SERVER",
                fontWeight = FontWeight.SemiBold
            )
        }

        if (state.isRunning && state.ipAddress.isNotEmpty()) {
            val netUseCmd = "net use X: \\\\${state.ipAddress}@${state.port}\\DavWWWRoot /persistent:yes"

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Connect from PC — run once in CMD:",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = netUseCmd,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "X: will then appear as a network drive in File Explorer.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
