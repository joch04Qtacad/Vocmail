package com.example.vocmail

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {

    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
    private val encryptedPrefs = EncryptedSharedPreferences.create(
        "secure_settings",
        masterKeyAlias,
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        val SENDER_EMAIL = stringPreferencesKey("sender_email")
        val RECIPIENT_LIST = stringSetPreferencesKey("recipient_list")
        val SELECTED_RECIPIENT = stringPreferencesKey("selected_recipient")
        val SAVED_MESSAGE = stringPreferencesKey("saved_message")
        val PHOTO_RESOLUTION = intPreferencesKey("photo_resolution")
        val MUTE_BIP = booleanPreferencesKey("mute_bip")
        val MAIL_SERVICE = stringPreferencesKey("mail_service")
        val SMTP_HOST = stringPreferencesKey("smtp_host")
        val SMTP_PORT = stringPreferencesKey("smtp_port")
        val SMTP_USER = stringPreferencesKey("smtp_user")
    }

    val senderEmail: Flow<String> = context.dataStore.data.map { it[SENDER_EMAIL] ?: "" }
    val smtpUser: Flow<String> = context.dataStore.data.map { it[SMTP_USER] ?: "" }
    val recipientList: Flow<Set<String>> = context.dataStore.data.map { it[RECIPIENT_LIST] ?: emptySet() }
    val selectedRecipient: Flow<String> = context.dataStore.data.map { it[SELECTED_RECIPIENT] ?: "" }
    val savedMessage: Flow<String> = context.dataStore.data.map { it[SAVED_MESSAGE] ?: "" }
    val photoResolution: Flow<Int> = context.dataStore.data.map { it[PHOTO_RESOLUTION] ?: 2000 }
    val muteBip: Flow<Boolean> = context.dataStore.data.map { it[MUTE_BIP] ?: false }
    val mailService: Flow<String> = context.dataStore.data.map { it[MAIL_SERVICE] ?: "GMAIL" }
    val smtpHost: Flow<String> = context.dataStore.data.map { it[SMTP_HOST] ?: "smtp.gmail.com" }
    val smtpPort: Flow<String> = context.dataStore.data.map { it[SMTP_PORT] ?: "587" }

    fun getSmtpPassword(): String = encryptedPrefs.getString("smtp_password", "") ?: ""

    fun saveSmtpPassword(password: String) {
        encryptedPrefs.edit().putString("smtp_password", password).apply()
    }

    suspend fun saveMessage(message: String) {
        context.dataStore.edit { it[SAVED_MESSAGE] = message }
    }

    suspend fun saveSenderEmail(email: String) {
        context.dataStore.edit { it[SENDER_EMAIL] = email }
    }

    suspend fun saveSmtpUser(email: String) {
        context.dataStore.edit { it[SMTP_USER] = email }
    }

    suspend fun addRecipient(email: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[RECIPIENT_LIST] ?: emptySet()
            prefs[RECIPIENT_LIST] = current + email
        }
    }

    suspend fun removeRecipient(email: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[RECIPIENT_LIST] ?: emptySet()
            prefs[RECIPIENT_LIST] = current - email
        }
    }

    suspend fun setSelectedRecipient(email: String) {
        context.dataStore.edit { it[SELECTED_RECIPIENT] = email }
    }

    suspend fun setPhotoResolution(resolution: Int) {
        context.dataStore.edit { it[PHOTO_RESOLUTION] = resolution }
    }

    suspend fun setMuteBip(enabled: Boolean) {
        context.dataStore.edit { it[MUTE_BIP] = enabled }
    }

    suspend fun setMailService(service: String) {
        context.dataStore.edit { it[MAIL_SERVICE] = service }
    }

    suspend fun saveSmtpSettings(host: String, port: String) {
        context.dataStore.edit { prefs ->
            prefs[SMTP_HOST] = host
            prefs[SMTP_PORT] = port
        }
    }
}
