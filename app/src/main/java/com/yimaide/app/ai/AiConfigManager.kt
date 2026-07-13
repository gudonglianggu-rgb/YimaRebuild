package com.yimaide.app.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * AI 配置管理器 — 管理 API Key 和 Endpoint
 * 对应原版 AiConfigManager.kt
 * 
 * 🔑 你可以在这里修改默认 API 配置
 */
object AiConfigManager {
    
    // ========== 在这里填入你的 API 信息 ==========
    private const val DEFAULT_API_KEY = ""  // 留空则每次提示用户输入
    private const val DEFAULT_API_ENDPOINT = "https://api.deepseek.com"
    private const val DEFAULT_MODEL = "deepseek-chat"
    // ============================================
    
    private const val PREF_NAME = "ai_config_encrypted"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_ENDPOINT = "endpoint"
    private const val KEY_MODEL = "model"
    
    private var prefs: SharedPreferences? = null
    
    fun init(context: Context) {
        if (prefs == null) {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            prefs = EncryptedSharedPreferences.create(
                context,
                PREF_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }
    
    private fun ensureInit() {
        if (prefs == null) throw IllegalStateException("AiConfigManager not initialized")
    }
    
    var apiKey: String
        get() {
            ensureInit()
            return prefs!!.getString(KEY_API_KEY, DEFAULT_API_KEY) ?: DEFAULT_API_KEY
        }
        set(value) {
            ensureInit()
            prefs!!.edit().putString(KEY_API_KEY, value).apply()
        }
    
    var endpoint: String
        get() {
            ensureInit()
            return prefs!!.getString(KEY_ENDPOINT, DEFAULT_API_ENDPOINT) ?: DEFAULT_API_ENDPOINT
        }
        set(value) {
            ensureInit()
            prefs!!.edit().putString(KEY_ENDPOINT, value).apply()
        }
    
    var model: String
        get() {
            ensureInit()
            return prefs!!.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        }
        set(value) {
            ensureInit()
            prefs!!.edit().putString(KEY_MODEL, value).apply()
        }
    
    fun hasApiKey(): Boolean = apiKey.isNotBlank()
}
