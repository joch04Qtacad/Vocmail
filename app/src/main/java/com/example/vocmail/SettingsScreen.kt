package com.example.vocmail

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: VocMailViewModel
) {
    val senderEmail by viewModel.senderEmail.collectAsState(initial = "")
    val recipientList by viewModel.recipientList.collectAsState(initial = emptySet())
    val selectedRecipient by viewModel.selectedRecipient.collectAsState(initial = "")
    val resolution by viewModel.photoResolution.collectAsState(initial = 2000)
    val muteBip by viewModel.muteBip.collectAsState(initial = false)
    val userEmail by viewModel.userEmail.collectAsState()
    val mailService by viewModel.mailService.collectAsState(initial = "GMAIL")
    
    val smtpHost by viewModel.smtpHost.collectAsState(initial = "")
    val smtpPort by viewModel.smtpPort.collectAsState(initial = "")
    val smtpUser by viewModel.smtpUser.collectAsState(initial = "")

    val context = androidx.compose.ui.platform.LocalContext.current

    var localSenderEmail by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue(senderEmail)) 
    }
    
    var localSmtpUser by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue(smtpUser)) 
    }
    
    var localSmtpHost by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue(smtpHost)) 
    }
    var localSmtpPort by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue(smtpPort)) 
    }
    var localSmtpPassword by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue(viewModel.getSmtpPassword())) 
    }

    LaunchedEffect(senderEmail, smtpHost, smtpPort, smtpUser) {
        if (localSenderEmail.text != senderEmail) localSenderEmail = TextFieldValue(senderEmail)
        if (localSmtpHost.text != smtpHost) localSmtpHost = TextFieldValue(smtpHost)
        if (localSmtpPort.text != smtpPort) localSmtpPort = TextFieldValue(smtpPort)
        if (localSmtpUser.text != smtpUser) localSmtpUser = TextFieldValue(smtpUser)
    }

    var newRecipient by rememberSaveable(stateSaver = TextFieldValue.Saver) { 
        mutableStateOf(TextFieldValue("")) 
    }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.handleSignInResult(result.data)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Paramètres & Répertoire") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            
            // 1. REPERTOIRE
            Text("Destinataires (Répertoire)", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(
                    value = newRecipient,
                    onValueChange = { newRecipient = it },
                    label = { Text("Ajouter email") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { 
                    if (newRecipient.text.isNotEmpty()) {
                        viewModel.addRecipient(newRecipient.text)
                        newRecipient = TextFieldValue("")
                    }
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Ajouter")
                }
            }

            Box(modifier = Modifier.heightIn(max = 200.dp)) {
                LazyColumn(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    items(recipientList.toList()) { email ->
                        ListItem(
                            headlineContent = { Text(email) },
                            trailingContent = {
                                IconButton(onClick = { viewModel.removeRecipient(email) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Supprimer")
                                }
                            },
                            modifier = Modifier.clickable { viewModel.selectRecipient(email) },
                            colors = if (email == selectedRecipient) 
                                ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                else ListItemDefaults.colors()
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            // 2. RESOLUTION & BIP
            Text("Résolution des photos", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(1280, 2000, 4000).forEach { res ->
                    FilterChip(
                        selected = resolution == res,
                        onClick = { viewModel.setPhotoResolution(res) },
                        label = { 
                            Text(when(res) {
                                1280 -> "Léger"
                                2000 -> "Standard"
                                else -> "Détail"
                            })
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Désactiver le 'bip' de dictée")
                Switch(checked = muteBip, onCheckedChange = { viewModel.setMuteBip(it) })
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            // 3. CONFIGURATION D'ENVOI
            Text("Configuration d'envoi", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                FilterChip(
                    selected = mailService == "GMAIL",
                    onClick = { viewModel.setMailService("GMAIL") },
                    label = { Text("Gmail OAuth") }
                )
                FilterChip(
                    selected = mailService == "SMTP",
                    onClick = { viewModel.setMailService("SMTP") },
                    label = { Text("Autre (SMTP)") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (mailService == "GMAIL") {
                Text("Expéditeur (Vérifié Google)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = if (userEmail != null) TextFieldValue(userEmail!!) else localSenderEmail,
                    onValueChange = { 
                        if (userEmail == null) {
                            localSenderEmail = it
                            viewModel.saveSenderEmail(it.text)
                        }
                    },
                    label = { Text("Email Gmail") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = userEmail == null,
                    supportingText = {
                        if (userEmail != null) {
                            Text("Connecté avec succès", color = MaterialTheme.colorScheme.primary)
                        } else {
                            Text("Utilisez le bouton en bas pour vous connecter")
                        }
                    }
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = { 
                        if (userEmail == null) {
                            signInLauncher.launch(viewModel.googleSignInClient.signInIntent)
                        } else {
                            viewModel.signOut()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (userEmail == null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(if (userEmail == null) "Connecter mon compte Gmail" else "Déconnecter ($userEmail)")
                }
            } else {
                Text("Paramètres SMTP", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = localSmtpUser,
                    onValueChange = { localSmtpUser = it; viewModel.saveSmtpUser(it.text) },
                    label = { Text("Votre Email") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = localSmtpHost,
                    onValueChange = { localSmtpHost = it },
                    label = { Text("Serveur SMTP (ex: smtp.orange.fr)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = localSmtpPort,
                        onValueChange = { localSmtpPort = it },
                        label = { Text("Port") },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = localSmtpPassword,
                        onValueChange = { localSmtpPassword = it },
                        label = { Text("Mot de passe") },
                        modifier = Modifier.weight(2f),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(
                        onClick = { 
                            viewModel.testSmtpConnection(
                                localSmtpHost.text, 
                                localSmtpPort.text, 
                                localSmtpUser.text,
                                localSmtpPassword.text, 
                                context
                            )
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("Tester")
                    }
                    Button(
                        onClick = { 
                            viewModel.saveSmtpSettings(localSmtpHost.text, localSmtpPort.text, localSmtpPassword.text)
                            Toast.makeText(context, "Config SMTP enregistrée", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Sauvegarder")
                    }
                }
            }
        }
    }
}
