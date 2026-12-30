package com.mili.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * The Gemini key lives only here, encrypted with a key from the Android keystore.
 * No key is ever compiled into the app.
 */
class MiliPrefs(context: Context) {

    private val app = context.applicationContext
    private val plain: SharedPreferences = app.getSharedPreferences("mili_settings", Context.MODE_PRIVATE)

    private val secure: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(app)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                app,
                "mili_secure",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (t: Throwable) {
            // Keystore can be unavailable on a broken device image; the app still works,
            // it just stores the key in the private app sandbox instead.
            plain
        }
    }

    var apiKey: String
        get() = secure.getString(KEY_API, "").orEmpty()
        set(value) = secure.edit().putString(KEY_API, value.trim()).apply()

    var voice: String
        get() = plain.getString("voice", "Kore") ?: "Kore"
        set(value) {
            plain.edit().putString("voice", value).apply()
        }

    var language: String
        get() = plain.getString("language", "Hindi + English") ?: "Hindi + English"
        set(value) {
            plain.edit().putString("language", value).apply()
        }

    /** 0 = follow system, 1 = light, 2 = dark */
    var themeMode: Int
        get() = plain.getInt("theme_mode", 0)
        set(value) {
            plain.edit().putInt("theme_mode", value).apply()
        }

    var confirmSends: Boolean
        get() = plain.getBoolean("confirm_sends", true)
        set(value) {
            plain.edit().putBoolean("confirm_sends", value).apply()
        }

    var bubbleEnabled: Boolean
        get() = plain.getBoolean("bubble", true)
        set(value) {
            plain.edit().putBoolean("bubble", value).apply()
        }

    var spokenReplies: Boolean
        get() = plain.getBoolean("speak", true)
        set(value) {
            plain.edit().putBoolean("speak", value).apply()
        }

    companion object {
        private const val KEY_API = "api_key"
    }
}
