package com.wild0408.nanxinshiguang.feature.pocketuni.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

@Single
class PocketUniRepository(
    @Named("PocketUniAuth") dataStore: DataStore<Preferences>,
    secureCrypto: SecureCrypto,
    client: PocketUniClient,
) : PocketUniSession(client, AndroidPocketUniStore(dataStore), secureCrypto) {
    val authState get() = auth
    val creditSummary get() = credit
    suspend fun ensureLoaded() = load()
}

/** 沿用现有 DataStore 键及 AndroidKeyStore，升级后不需要重新登录。 */
private class AndroidPocketUniStore(private val dataStore: DataStore<Preferences>) : PocketUniStore {
    private class Field(name: String) {
        private val cipherKey = stringPreferencesKey("pu_" + name + "_ciphertext")
        private val ivKey = stringPreferencesKey("pu_" + name + "_iv")

        fun read(prefs: Preferences): PocketUniCipher? {
            val data = prefs[cipherKey] ?: return null
            val iv = prefs[ivKey] ?: return null
            return PocketUniCipher(data, iv)
        }

        fun write(prefs: MutablePreferences, value: PocketUniCipher?) {
            if (value == null) {
                prefs.remove(cipherKey)
                prefs.remove(ivKey)
            } else {
                prefs[cipherKey] = value.data
                prefs[ivKey] = value.iv
            }
        }
    }

    private val creds = Field("creds")
    private val profile = Field("profile")
    private val credit = Field("credit")

    override suspend fun read(): PocketUniSnapshot? {
        val prefs = dataStore.data.first()
        return PocketUniSnapshot(creds.read(prefs) ?: return null, profile.read(prefs), credit.read(prefs))
    }

    override suspend fun write(snapshot: PocketUniSnapshot?) {
        dataStore.edit { prefs ->
            creds.write(prefs, snapshot?.credentials)
            profile.write(prefs, snapshot?.profile)
            credit.write(prefs, snapshot?.credit)
        }
    }
}
