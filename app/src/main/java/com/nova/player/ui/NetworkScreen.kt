package com.nova.player.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nova.player.ui.theme.NovaTheme

/**
 * Network Screen
 * For SMB/DLNA/Chromecast network browsing
 */
class NetworkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            NovaTheme {
                NetworkScreen()
            }
        }
    }
}

/**
 * Network Screen Composable
 */
@Composable
fun NetworkScreen() {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Network") },
                navigationIcon = {
                    IconButton(onClick = { /* navigate back */ }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.padding(paddingValues).fillMaxSize()
        ) {
            Text(
                text = "Network Sources",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
            )

            // SMB section
            Card(
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "SMB / Windows Shares",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Button(
                        onClick = { /* browse SMB */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Scan Network for SMB Shares")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // DLNA section
            Card(
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "DLNA / UPnP Devices",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Button(
                        onClick = { /* discover DLNA */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Discover DLNA Devices")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chromecast section
            Card(
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Chromecast Devices",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Button(
                        onClick = { /* cast devices */ },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Connect to Chromecast")
                    }
                }
            }
        }
    }
}
