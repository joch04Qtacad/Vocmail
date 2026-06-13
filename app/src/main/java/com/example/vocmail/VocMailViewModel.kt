package com.example.vocmail

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.api.services.gmail.GmailScopes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class VocMailViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsManager = SettingsManager(application)
    val voiceParser = VoiceToTextParser(application)
    private val gmailSender = GmailSender(application)
    private val smtpSender = SmtpSender(application)

    val googleSignInClient: GoogleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(GmailScopes.GMAIL_SEND))
            .build()
        GoogleSignIn.getClient(application, gso)
    }

    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail = _userEmail.asStateFlow()

    val mailService = settingsManager.mailService
    val smtpHost = settingsManager.smtpHost
    val smtpPort = settingsManager.smtpPort

    private val _mailText = MutableStateFlow("")
    val mailText: StateFlow<String> = _mailText.asStateFlow()

    private val _photos = MutableStateFlow<List<Uri>>(emptyList())
    val photos: StateFlow<List<Uri>> = _photos.asStateFlow()

    val senderEmail = settingsManager.senderEmail
    val smtpUser = settingsManager.smtpUser
    val recipientList = settingsManager.recipientList
    val selectedRecipient = settingsManager.selectedRecipient
    val photoResolution = settingsManager.photoResolution
    val muteBip = settingsManager.muteBip

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    init {
        // Check if user is already signed in (Google)
        val lastAccount = GoogleSignIn.getLastSignedInAccount(application)
        _userEmail.value = lastAccount?.email

        // Load saved message on startup
        viewModelScope.launch {
            settingsManager.savedMessage.collectLatest {
                if (_mailText.value.isEmpty()) {
                    _mailText.value = it
                }
            }
        }

        // Collect voice results
        viewModelScope.launch {
            voiceParser.state.collect { state ->
                if (state.spokenText.isNotEmpty() && !state.isSpeaking) {
                    onVoiceResult(state.spokenText)
                }
            }
        }
    }

    fun saveSenderEmail(email: String) {
        viewModelScope.launch { settingsManager.saveSenderEmail(email) }
    }

    fun saveSmtpUser(email: String) {
        viewModelScope.launch { settingsManager.saveSmtpUser(email) }
    }

    fun addRecipient(email: String) {
        viewModelScope.launch { settingsManager.addRecipient(email) }
    }

    fun removeRecipient(email: String) {
        viewModelScope.launch { settingsManager.removeRecipient(email) }
    }

    fun selectRecipient(email: String) {
        viewModelScope.launch { settingsManager.setSelectedRecipient(email) }
    }

    fun setPhotoResolution(resolution: Int) {
        viewModelScope.launch { settingsManager.setPhotoResolution(resolution) }
    }

    fun setMuteBip(enabled: Boolean) {
        viewModelScope.launch { settingsManager.setMuteBip(enabled) }
    }

    fun setMailService(service: String) {
        viewModelScope.launch {
            settingsManager.setMailService(service)
            if (service == "GMAIL" && _userEmail.value != null) {
                saveSenderEmail(_userEmail.value!!)
            }
        }
    }

    fun saveSmtpSettings(host: String, port: String, password: String) {
        viewModelScope.launch {
            settingsManager.saveSmtpSettings(host, port)
            settingsManager.saveSmtpPassword(password)
        }
    }

    fun getSmtpPassword(): String = settingsManager.getSmtpPassword()

    fun testSmtpConnection(host: String, port: String, user: String, pass: String, context: android.content.Context) {
        viewModelScope.launch {
            try {
                smtpSender.testConnection(host, port, user, pass)
                Toast.makeText(context, "Connexion SMTP réussie !", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e("VocMail", "SMTP Test failed", e)
                Toast.makeText(context, "Échec connexion : ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun startListening() {
        viewModelScope.launch {
            val mute = muteBip.first()
            voiceParser.startListening(muteBip = mute)
        }
    }

    fun updateText(newText: String) {
        _mailText.value = newText
        viewModelScope.launch {
            settingsManager.saveMessage(newText)
        }
    }

    fun addPhoto(uri: Uri) {
        _photos.value = _photos.value + uri
        val photoName = uri.lastPathSegment ?: "photo_${_photos.value.size}"
        
        val currentText = _mailText.value
        val separator = if (currentText.isNotEmpty() && !currentText.endsWith("\n")) "\n\n" else ""
        updateText("$currentText${separator}[Photo: $photoName]\n")
    }

    fun clearAll() {
        updateText("")
        _photos.value = emptyList()
    }

    fun sendEmail(context: android.content.Context) {
        viewModelScope.launch {
            _isSending.value = true
            try {
                val service = mailService.first()
                val sender = if (service == "GMAIL") {
                    _userEmail.value ?: senderEmail.first()
                } else {
                    smtpUser.first()
                }

                val recipient = selectedRecipient.first()
                val messageText = _mailText.value
                val attachmentUris = _photos.value

                if (sender.isEmpty() || recipient.isEmpty()) {
                    Toast.makeText(context, "Configurez les emails dans les paramètres", Toast.LENGTH_LONG).show()
                    _isSending.value = false
                    return@launch
                }

                if (service == "GMAIL") {
                    gmailSender.sendEmail(
                        senderEmail = sender,
                        recipientEmail = recipient,
                        subject = "VocMail: Nouveau relevé",
                        body = messageText,
                        attachments = attachmentUris
                    )
                } else if (service == "SMTP") {
                    val host = smtpHost.first()
                    val port = smtpPort.first()
                    val pass = settingsManager.getSmtpPassword()
                    smtpSender.sendEmail(
                        host = host,
                        port = port,
                        user = sender,
                        pass = pass,
                        recipientEmail = recipient,
                        subject = "VocMail: Nouveau relevé",
                        body = messageText,
                        attachments = attachmentUris
                    )
                }
                
                onSendSuccess(context)
                
            } catch (e: Exception) {
                onSendError(context, e)
            } finally {
                _isSending.value = false
            }
        }
    }

    private fun onSendSuccess(context: android.content.Context) {
        updateText("") 
        _photos.value = emptyList()
        Toast.makeText(context, "Email envoyé avec succès !", Toast.LENGTH_SHORT).show()
    }

    private fun onSendError(context: android.content.Context, e: Exception) {
        Log.e("VocMail", "Erreur envoi", e)
        Toast.makeText(context, "Erreur d'envoi : ${e.message}", Toast.LENGTH_LONG).show()
    }

    fun handleSignInResult(data: Intent?) {
        val task = GoogleSignIn.getSignedInAccountFromIntent(data)
        try {
            val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
            _userEmail.value = account?.email
            account?.email?.let { 
                saveSenderEmail(it)
            }
            Toast.makeText(getApplication(), "Connecté : ${account?.email}", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("VocMail", "SignIn error", e)
            Toast.makeText(getApplication(), "Erreur : ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun signOut() {
        googleSignInClient.signOut().addOnCompleteListener {
            _userEmail.value = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceParser.destroy()
    }

    private fun onVoiceResult(text: String) {
        val currentText = _mailText.value
        val newText = if (currentText.isEmpty()) {
            text
        } else if (currentText.endsWith("\n") || currentText.endsWith(" ")) {
            "$currentText$text"
        } else {
            "$currentText $text"
        }
        updateText(newText)
    }
}
