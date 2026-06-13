package com.example.vocmail

import android.content.Context
import android.net.Uri
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.gmail.Gmail
import com.google.api.services.gmail.GmailScopes
import com.google.api.services.gmail.model.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.*
import javax.activation.DataHandler
import javax.activation.DataSource
import javax.mail.Session
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import android.util.Base64
import java.io.InputStream
import javax.mail.util.ByteArrayDataSource

class GmailSender(private val context: Context) {

    suspend fun sendEmail(
        senderEmail: String,
        recipientEmail: String,
        subject: String,
        body: String,
        attachments: List<Uri>
    ) = withContext(Dispatchers.IO) {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: throw Exception("Non connecté à Google")
        
        val credential = GoogleAccountCredential.usingOAuth2(context, Collections.singleton(GmailScopes.GMAIL_SEND))
        credential.selectedAccount = account.account

        val service = Gmail.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
            .setApplicationName("VocMail")
            .build()

        val mimeMessage = createEmail(recipientEmail, senderEmail, subject, body, attachments)
        val rawMessage = encodeEmail(mimeMessage)
        
        val message = Message().setRaw(rawMessage)
        service.users().messages().send("me", message).execute()
    }

    private fun createEmail(
        to: String,
        from: String,
        subject: String,
        bodyText: String,
        attachments: List<Uri>
    ): MimeMessage {
        val props = Properties()
        val session = Session.getDefaultInstance(props, null)
        val email = MimeMessage(session)

        email.setFrom(InternetAddress(from))
        email.addRecipient(javax.mail.Message.RecipientType.TO, InternetAddress(to))
        email.subject = subject

        val multipart = MimeMultipart("mixed")

        // Text body
        val textPart = MimeBodyPart()
        textPart.setText(bodyText, "utf-8")
        multipart.addBodyPart(textPart)

        // Attachments
        attachments.forEach { uri ->
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val filePart = MimeBodyPart()
                    val bytes = inputStream.readBytes()
                    
                    var type = context.contentResolver.getType(uri)
                    if (type == null) {
                        type = when (uri.path?.substringAfterLast('.', "")) {
                            "jpg", "jpeg" -> "image/jpeg"
                            "png" -> "image/png"
                            else -> "application/octet-stream"
                        }
                    }
                    
                    val source: DataSource = ByteArrayDataSource(bytes, type)
                    filePart.dataHandler = DataHandler(source)
                    filePart.fileName = uri.lastPathSegment ?: "photo.jpg"
                    filePart.disposition = javax.mail.Part.ATTACHMENT
                    multipart.addBodyPart(filePart)
                    inputStream.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        email.setContent(multipart)
        return email
    }

    private fun encodeEmail(mimeMessage: MimeMessage): String {
        val buffer = ByteArrayOutputStream()
        mimeMessage.writeTo(buffer)
        return Base64.encodeToString(buffer.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
    }
}
