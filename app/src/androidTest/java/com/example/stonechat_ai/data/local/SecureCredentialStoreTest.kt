package com.example.stonechat_ai.data.local

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecureCredentialStoreTest {
    @Test
    fun credentialRoundTripUsesCiphertext() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dataStore = PreferenceDataStoreFactory.create {
            File(context.cacheDir, "instrumented-credentials.preferences_pb")
        }
        val store = SecureCredentialStore(dataStore)
        val secret = "instrumented-secret-not-a-real-key"

        store.put("instrumented", secret)

        assertEquals(secret, store.get("instrumented"))
        val stored = dataStore.data.first()[stringPreferencesKey("credential_instrumented")].orEmpty()
        assertFalse(stored.contains(secret))
        store.remove("instrumented")
        assertNull(store.get("instrumented"))
    }
}
