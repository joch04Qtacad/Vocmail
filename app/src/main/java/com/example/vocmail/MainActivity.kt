package com.example.vocmail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vocmail.ui.theme.VocMailTheme

class MainActivity : ComponentActivity() {
    private lateinit var notificationHelper: NotificationHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notificationHelper = NotificationHelper(this)
        enableEdgeToEdge()
        setContent {
            VocMailTheme {
                VocMailScreen()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        notificationHelper.showPersistentNotification()
    }

    override fun onResume() {
        super.onResume()
        notificationHelper.cancelNotification()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VocMailScreen(viewModel: VocMailViewModel = viewModel()) {
    val context = LocalContext.current
    val mailText by viewModel.mailText.collectAsState()
    val voiceState by viewModel.voiceParser.state.collectAsState()
    val photoResolution by viewModel.photoResolution.collectAsState(initial = 2000)
    var currentScreen by rememberSaveable { mutableStateOf("mail") }

    when (currentScreen) {
        "camera" -> {
            CameraScreen(
                resolution = photoResolution,
                onPhotoCaptured = { uri ->
                    viewModel.addPhoto(uri)
                },
                onBack = { currentScreen = "mail" }
            )
            return
        }
        "settings" -> {
            SettingsScreen(
                onBack = { currentScreen = "mail" },
                viewModel = viewModel
            )
            return
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Handle permissions
    }
    
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("VocMail") },
                actions = {
                    IconButton(onClick = {
                        viewModel.clearAll()
                        Toast.makeText(context, "Message effacé", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Abandonner")
                    }
                    IconButton(onClick = { currentScreen = "settings" }) {
                        Icon(Icons.Default.Settings, contentDescription = "Paramètres")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bouton Envoyer (à GAUCHE)
                    val isSending by viewModel.isSending.collectAsState()
                    Button(
                        onClick = { viewModel.sendEmail(context) },
                        modifier = Modifier.weight(1f).padding(8.dp),
                        enabled = !isSending,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text("ENVOIE")
                        }
                    }

                    // Bouton Photo (à DROITE, même aspect)
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                currentScreen = "camera"
                            } else {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                            }
                        },
                        modifier = Modifier.weight(1f).padding(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("PHOTO")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize()
        ) {
            OutlinedTextField(
                value = mailText,
                onValueChange = { viewModel.updateText(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = { Text("Votre message (dictée vocale)") },
                placeholder = { Text("Appuyez sur le micro pour dicter...") }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Bouton de dictée (Micro)
            Button(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        if (voiceState.isSpeaking) {
                            viewModel.voiceParser.stopListening()
                        } else {
                            viewModel.startListening()
                        }
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    }
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (voiceState.isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(if (voiceState.isSpeaking) "ARRÊTER DICTÉE" else "COMMENCER DICTÉE")
            }
            
            if (voiceState.error != null) {
                Text(voiceState.error!!, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
