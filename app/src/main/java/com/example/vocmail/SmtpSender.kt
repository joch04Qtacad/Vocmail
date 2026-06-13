package com.example.vocmail

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.*
import javax.activation.DataHandler
import javax.activation.DataSource
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeBodyPart
import javax.mail.internet.MimeMessage
import javax.mail.internet.MimeMultipart
import javax.mail.util.ByteArrayDataSource

class SmtpSender(private val context: Context) {

    private fun getSmtpProperties(host: String, port: String): Properties {
        return Properties().apply {
            put("mail.smtp.host", host)
            put("mail.smtp.port", port)
            put("mail.smtp.auth", "true")
            put("mail.smtp.timeout", "10000")
            put("mail.smtp.connectiontimeout", "10000")
            
            if (port == "465") {
                put("mail.smtp.ssl.enable", "true")
                put("mail.smtp.socketFactory.port", port)
                put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory")
                put("mail.smtp.socketFactory.fallback", "false")
            } else {
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "false")
            }
            
            // Helpful for debugging
            // put("mail.debug", "true")
        }
    }

    suspend fun sendEmail(
        host: String,
        port: String,
        user: String,
        pass: String,
        recipientEmail: String,
        subject: String,
        body: String,
        attachments: List<Uri>
    ) = withContext(Dispatchers.IO) {
        val props = getSmtpProperties(host, port)

        val session = Session.getInstance(props, object : Authenticator() {
            override fun getPasswordAuthentication(): PasswordAuthentication {
                return PasswordAuthentication(user, pass)
            }
        })

        try {
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(user))
                addRecipient(Message.RecipientType.TO, InternetAddress(recipientEmail))
                this.subject = subject

                val multipart = MimeMultipart("mixed")

                // Text body
                val textPart = MimeBodyPart()
                textPart.setText(body, "utf-8")
                multipart.addBodyPart(textPart)

                // Attachments
                attachments.forEach { uri ->
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val bytes = inputStream.readBytes()
                        val type = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        val source: DataSource = ByteArrayDataSource(bytes, type)
                        val filePart = MimeBodyPart().apply {
                            dataHandler = DataHandler(source)
                            fileName = uri.lastPathSegment ?: "photo.jpg"
                            disposition = Part.ATTACHMENT
                        }
                        multipart.addBodyPart(filePart)
                    }
                }

                setContent(multipart)
            }

            Transport.send(message)
            Log.d("SmtpSender", "Email sent successfully via $host:$port")
        } catch (e: Exception) {
            Log.e("SmtpSender", "Failed to send email", e)
            throw e
        }
    }

    suspend fun testConnection(
        host: String,
        port: String,
        user: String,
        pass: String
    ) = withContext(Dispatchers.IO) {
        val props = getSmtpProperties(host, port)

        val session = Session.getInstance(props, object : Authenticator() {
            override fun getPasswordAuthentication(): PasswordAuthentication {
                return PasswordAuthentication(user, pass)
            }
        })

        val transport = session.getTransport("smtp")
        try {
            transport.connect()
            Log.d("SmtpSender", "Connection test successful for $host:$port")
        } finally {
            transport.close()
        }
    }
}
