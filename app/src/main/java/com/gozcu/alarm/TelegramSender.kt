package com.gozcu.alarm

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

object TelegramSender {
    private val client = OkHttpClient()

    fun sendPhoto(token: String, chatId: String, file: File, caption: String): Boolean {
        if (token.isBlank() || chatId.isBlank() || !file.exists()) return false
        return try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart("caption", caption)
                .addFormDataPart(
                    "photo",
                    file.name,
                    file.asRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                .build()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendPhoto")
                .post(body)
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    fun sendVideo(token: String, chatId: String, file: File, caption: String): Boolean {
        if (token.isBlank() || chatId.isBlank() || !file.exists()) return false
        return try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId)
                .addFormDataPart("caption", caption)
                .addFormDataPart(
                    "video",
                    file.name,
                    file.asRequestBody("video/mp4".toMediaTypeOrNull())
                )
                .build()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendVideo")
                .post(body)
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }
}
