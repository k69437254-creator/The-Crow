package com.thecrow.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Msg(val role: String, val text: String, val time: Long = System.currentTimeMillis(),
               val kind: String = "text", val file: String = "", val mime: String = "")

/** Secrets are encrypted with an AndroidKeyStore AES-GCM key; never written in code or plain prefs. */
class SecretStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("crow_secrets", Context.MODE_PRIVATE)
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry("crow_master", null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder("crow_master", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }
    fun put(name: String, value: String) {
        if (value.isBlank()) { prefs.edit().remove(name).apply(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val enc = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(name, Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(enc, Base64.NO_WRAP)).apply()
    }
    fun get(name: String): String {
        val raw = prefs.getString(name, null) ?: return ""
        return try {
            val (iv, data) = raw.split(":", limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (e: Throwable) { "" }
    }
    fun has(name: String) = prefs.contains(name) // cheap: never decrypt during composition
}

class CrowStore(ctx: Context) {
    val appContext: Context = ctx.applicationContext
    val secrets = SecretStore(ctx)
    private val prefs = ctx.getSharedPreferences("crow_prefs", Context.MODE_PRIVATE)
    val computer: File = File(ctx.filesDir, "crow-computer").apply {
        listOf("workspace", "projects", "logs", "memory").forEach { File(this, it).mkdirs() }
    }
    private val chatFile = File(ctx.filesDir, "chat.json")
    private val memoryFile = File(computer, "memory/memory.md")

    var provider: String
        get() = prefs.getString("provider", "azure") ?: "azure"
        set(v) = prefs.edit().putString("provider", v).apply()
    /** Azure endpoint is entered by the owner himself; never hardcoded. */
    var azureEndpoint: String
        get() = prefs.getString("azure_endpoint", "") ?: ""
        set(v) = prefs.edit().putString("azure_endpoint", v.trim()).apply()
    fun model(p: String): String = prefs.getString("model_$p",
        when (p) { "azure" -> "DeepSeek-V4-Pro"; "deepseek" -> "deepseek-chat"; else -> "gpt-4o-mini" })!!
    fun setModel(p: String, m: String) = prefs.edit().putString("model_$p", m).apply()

    fun loadChat(): MutableList<Msg> {
        if (!chatFile.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(chatFile.readText())
            MutableList(arr.length()) { i -> val o = arr.getJSONObject(i)
                Msg(o.optString("role"), o.optString("text"), o.optLong("time"), o.optString("kind", "text"),
                    o.optString("file"), o.optString("mime")) }
        } catch (e: Exception) { mutableListOf() }
    }
    @Synchronized fun saveChat(msgs: List<Msg>) {
        try {
            val arr = JSONArray()
            msgs.takeLast(500).forEach { arr.put(JSONObject().put("role", it.role).put("text", it.text).put("time", it.time).put("kind", it.kind).put("file", it.file).put("mime", it.mime)) }
            val tmp = File(chatFile.parentFile, "chat.json.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(chatFile)) { chatFile.writeText(arr.toString()); tmp.delete() }
        } catch (e: Throwable) { /* chat persistence must never crash the UI */ }
    }
    fun readMemory(): String = if (memoryFile.exists()) memoryFile.readText().takeLast(6000) else ""
    fun appendMemory(note: String) {
        memoryFile.parentFile?.mkdirs()
        memoryFile.appendText("\n- " + note.take(500) + "\n")
    }
}
