package com.yimaide.app.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * DeepSeek API 对话模型
 * 对应原版 DeepSeekModel.kt
 * 支持流式和非流式响应
 */
class DeepSeekModel {
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    
    /**
     * 非流式对话 — 一次性返回完整回复
     */
    suspend fun chat(
        messages: List<ChatMessage>,
        systemPrompt: String? = null
    ): Result<String> {
        val endpoint = AiConfigManager.endpoint.trimEnd('/')
        val apiKey = AiConfigManager.apiKey
        val model = AiConfigManager.model
        
        val jsonBody = JSONObject().apply {
            put("model", model)
            put("stream", false)
            put("messages", JSONArray().apply {
                if (!systemPrompt.isNullOrBlank()) {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                messages.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })
            put("temperature", 0.3)
            put("max_tokens", 4096)
        }
        
        val request = Request.Builder()
            .url("$endpoint/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(jsonBody.toString().toRequestBody(JSON_MEDIA))
            .build()
        
        return try {
            val response = client.newCall(request).await()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: return Result.failure(IOException("Empty body"))
                val json = JSONObject(body)
                val content = json.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                Result.success(content)
            } else {
                val errorBody = response.body?.string() ?: "Unknown error"
                if (response.code == 401) {
                    Result.failure(IOException("API Key 无效，请在设置中配置"))
                } else if (response.code == 402) {
                    Result.failure(IOException("余额不足，请充值"))
                } else {
                    Result.failure(IOException("API 错误 (${response.code}): $errorBody"))
                }
            }
        } catch (e: IOException) {
            Result.failure(e)
        }
    }
    
    /**
     * 流式对话 — 逐字返回回复
     * 对应原版 stream 方法
     */
    fun chatStream(
        messages: List<ChatMessage>,
        systemPrompt: String? = null
    ): Flow<String> = flow {
        val endpoint = AiConfigManager.endpoint.trimEnd('/')
        val apiKey = AiConfigManager.apiKey
        val model = AiConfigManager.model
        
        val jsonBody = JSONObject().apply {
            put("model", model)
            put("stream", true)
            put("messages", JSONArray().apply {
                if (!systemPrompt.isNullOrBlank()) {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                messages.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })
            put("temperature", 0.3)
            put("max_tokens", 4096)
        }
        
        val request = Request.Builder()
            .url("$endpoint/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(jsonBody.toString().toRequestBody(JSON_MEDIA))
            .build()
        
        val call = client.newCall(request)
        val response = call.execute()
        
        if (!response.isSuccessful) {
            val errorBody = response.body?.string() ?: ""
            throw IOException("API Error ${response.code}: $errorBody")
        }
        
        val source = response.body?.source() ?: throw IOException("No response body")
        var buffer = ""
        
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (line.startsWith("data: ")) {
                val data = line.removePrefix("data: ").trim()
                if (data == "[DONE]") break
                try {
                    val json = JSONObject(data)
                    val choices = json.optJSONArray("choices")
                    if (choices != null && choices.length() > 0) {
                        val delta = choices.getJSONObject(0).optJSONObject("delta")
                        val content = delta?.optString("content") ?: ""
                        if (content.isNotEmpty()) {
                            emit(content)
                        }
                    }
                } catch (_: Exception) { }
            }
        }
    }
    
    data class ChatMessage(
        val role: String,  // "user" or "assistant"
        val content: String
    )
}

// Extension for OkHttp synchronous call in coroutines
private suspend fun Call.await(): Response {
    return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                cont.resume(response, null)
            }
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWith(Result.failure(e))
            }
        })
        cont.invokeOnCancellation { cancel() }
    }
}