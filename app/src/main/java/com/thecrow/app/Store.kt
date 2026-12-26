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

data class CrowSkill(val id: String, val name: String, val description: String,
                     val instructions: String, val whenToUse: String, val enabled: Boolean = true)

@androidx.compose.runtime.Immutable
data class Msg(val role: String, val text: String, val time: Long = System.currentTimeMillis(),
               val kind: String = "text", val file: String = "", val mime: String = "",
               val reaction: String = "",
               // 1.62 reply quote: the exact message آرام replied to.
               // Defaults keep every old chat.json readable unchanged.
               val quote: String = "", val quoteRole: String = "",
               // 1.72 grouped attachments (several images at once).
               // Defaults keep every old chat.json readable unchanged.
               val files: List<String> = emptyList(),
               val mimes: List<String> = emptyList(),
               // 1.96 pinned work-plan message (Telegram-style).
               // Defaults keep every old chat.json readable.
               val pinned: Boolean = false,
               val planId: String = "")

/** Secrets are encrypted with an AndroidKeyStore AES-GCM key; never written in code or plain prefs. */
class SecretStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("crow_secrets", Context.MODE_PRIVATE)
    // 1.99.67 performance root: the KeyStore was reloaded
    // on EVERY secret get/put, and connected-checks run in
    // composition for 23 connectors — opening apps/settings
    // decrypted through a fresh KeyStore load each time.
    @Volatile private var cachedKey: SecretKey? = null
    private fun key(): SecretKey {
        cachedKey?.let { return it }
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry("crow_master", null) as? KeyStore.SecretKeyEntry)?.let {
            cachedKey = it.secretKey; return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder("crow_master", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        val made = gen.generateKey()
        cachedKey = made; return made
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
    /**
     * Special permanent conversation-memory file in Crow's computer:
     * every message ever (first one included), append-only JSONL,
     * secrets redacted, searchable. Lives in filesDir so app updates
     * (same signing key) never erase it; only uninstall/data-clear does.
     */
    val conversationMemoryFile = File(computer, "memory/conversation-memory.jsonl")
    // 1.99.63: archive seen-set cache (send hang root).
    @Volatile private var archiveSeenCache: HashSet<String>? = null
    @Volatile private var archiveSeenLen: Long = -1L

    /** Azure endpoint is entered by the owner himself; never hardcoded. */
    var azureEndpoint: String
        get() = prefs.getString("azure_endpoint", "") ?: ""
        set(v) = prefs.edit().putString("azure_endpoint", v.trim()).apply()
    /** The only brain model: Azure DeepSeek-V4-Pro, prefilled and editable. */
    var azureModel: String
        get() = prefs.getString("model_azure", "DeepSeek-V4-Pro")?.ifBlank { "DeepSeek-V4-Pro" }
            ?: "DeepSeek-V4-Pro"
        set(v) = prefs.edit().putString("model_azure", v.trim().ifBlank { "DeepSeek-V4-Pro" }).apply()

    /** 1.45: vision is a separate capability from the text brain. Blank
     *  endpoint/model/key fall back to the brain's only when آرام leaves
     *  them empty; support is proven by the vision test, never assumed
     *  from the chat-completions shape (DeepSeek-V4-Pro may be text-only). */
    var visionEndpoint: String
        get() = prefs.getString("vision_endpoint", "") ?: ""
        set(v) = prefs.edit().putString("vision_endpoint", v.trim()).apply()
    var visionModel: String
        get() = prefs.getString("vision_model", "") ?: ""
        set(v) = prefs.edit().putString("vision_model", v.trim()).apply()
    /** Last proven vision compatibility: "", "supported", "unsupported". */
    /** 1.99.15 Crow Power: detected guardian provider/base/
     *  model + verification line (non-secret; key encrypted). */
    var crowPowerProvider: String
        get() = prefs.getString("crow_power_provider", "") ?: ""
        set(v) = prefs.edit().putString("crow_power_provider", v.trim()).apply()
    var crowPowerBase: String
        get() = prefs.getString("crow_power_base", "") ?: ""
        set(v) = prefs.edit().putString("crow_power_base", v.trim()).apply()
    var crowPowerModel: String
        get() = prefs.getString("crow_power_model", "") ?: ""
        set(v) = prefs.edit().putString("crow_power_model", v.trim()).apply()
    var crowPowerVerified: String
        get() = prefs.getString("crow_power_verified", "") ?: ""
        set(v) = prefs.edit().putString("crow_power_verified", v.trim()).apply()
    /** 1.99.26 guardian unread badge: last reply آرام saw. */
    var guardianLastSeenTs: Long
        get() = prefs.getLong("guardian_last_seen_ts", 0L)
        set(v) = prefs.edit().putLong("guardian_last_seen_ts", v).apply()
    var guardianSeenInit: Boolean
        get() = prefs.getBoolean("guardian_seen_init", false)
        set(v) = prefs.edit().putBoolean("guardian_seen_init", v).apply()
    var visionSupport: String
        get() = prefs.getString("vision_support", "") ?: ""
        set(v) = prefs.edit().putString("vision_support", v.trim()).apply()

    fun loadChat(): MutableList<Msg> {
        if (!chatFile.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(chatFile.readText())
            MutableList(arr.length()) { i -> val o = arr.getJSONObject(i)
                Msg(o.optString("role"), o.optString("text"), o.optLong("time"), o.optString("kind", "text"),
                    o.optString("file"), o.optString("mime"), o.optString("reaction"),
                    o.optString("quote"), o.optString("quoteRole"),
                    o.optJSONArray("files")?.let { a ->
                        List(a.length()) { a.optString(it) } } ?: emptyList(),
                    o.optJSONArray("mimes")?.let { a ->
                        List(a.length()) { a.optString(it) } } ?: emptyList(),
                    o.optBoolean("pinned"), o.optString("planId")) }
        } catch (e: Exception) { mutableListOf() }
    }
    @Synchronized fun saveChat(msgs: List<Msg>) {
        try {
            val arr = JSONArray()
            // No cap: the first message and every request stay forever.
            msgs.forEach { arr.put(JSONObject().put("role", it.role).put("text", it.text).put("time", it.time).put("kind", it.kind).put("file", it.file).put("mime", it.mime)
                    .put("reaction", it.reaction)
                    .put("quote", it.quote).put("quoteRole", it.quoteRole)
                    .put("files", JSONArray(it.files))
                    .put("mimes", JSONArray(it.mimes))
                    .put("pinned", it.pinned)
                    .put("planId", it.planId)) }
            val tmp = File(chatFile.parentFile, "chat.json.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(chatFile)) { chatFile.writeText(arr.toString()); tmp.delete() }
            archiveConversation(msgs)
        } catch (e: Throwable) { /* chat persistence must never crash the UI */ }
    }

    /** Append only unseen messages to the permanent memory file. */
    @Synchronized fun archiveConversation(msgs: List<Msg>) {
        try {
            conversationMemoryFile.parentFile?.mkdirs()
            // 1.99.63 send-hang root: seen keys must use
            // the SAME redacted hash as fresh keys (raw
            // vs redacted never matched, so every save
            // re-appended the whole chat forever), and
            // the seen set is cached by file length
            // instead of re-reading the whole permanent
            // memory file on every save.
            val len1963 = if (conversationMemoryFile
                    .exists())
                conversationMemoryFile.length() else 0L
            val seen = if (archiveSeenCache != null &&
                    archiveSeenLen == len1963)
                archiveSeenCache!!
            else {
                val built = HashSet<String>()
                if (conversationMemoryFile.exists())
                    conversationMemoryFile.forEachLine { line ->
                        try {
                            val o = JSONObject(line)
                            built += crow19963ArchiveKey(
                                o.optLong("time"),
                                o.optString("role"),
                                redactSecrets(
                                    o.optString("text")))
                        } catch (e: Throwable) { }
                    }
                archiveSeenCache = built
                archiveSeenLen = len1963
                built
            }
            val fresh = msgs.filter { m ->
                crow19963ArchiveKey(m.time, m.role,
                    redactSecrets(m.text)) !in seen &&
                    m.text.isNotBlank()
            }
            if (fresh.isEmpty()) return
            conversationMemoryFile.appendText(fresh.joinToString("\n") { m ->
                JSONObject().put("role", m.role)
                    .put("text", redactSecrets(m.text))
                    .put("time", m.time).put("kind", m.kind)
                    .put("quote", redactSecrets(m.quote))
                    .put("quoteRole", m.quoteRole).toString()
            } + "\n")
            fresh.forEach { m -> seen += crow19963ArchiveKey(
                m.time, m.role, redactSecrets(m.text)) }
            archiveSeenCache = seen
            archiveSeenLen = conversationMemoryFile.length()
        } catch (e: Throwable) { /* memory must never crash the UI */ }
    }

    /** Every remembered message, oldest first (first message included). */
    fun loadConversationMemory(): List<Msg> {
        val fromArchive = mutableListOf<Msg>()
        try {
            if (conversationMemoryFile.exists())
                conversationMemoryFile.forEachLine { line ->
                    try {
                        val o = JSONObject(line)
                        fromArchive += Msg(o.optString("role"),
                            o.optString("text"), o.optLong("time"),
                            o.optString("kind", "text"),
                            quote = o.optString("quote"),
                            quoteRole = o.optString("quoteRole"))
                    } catch (e: Throwable) { }
                }
        } catch (e: Throwable) { }
        // Merge chat file too (covers messages before this archive existed).
        val merged = (fromArchive + loadChat())
            .distinctBy { it.time.toString() + "|" + it.role + "|" + it.text.hashCode() }
            .sortedBy { it.time }
        return merged
    }

    fun firstUserMessage(): Msg? =
        loadConversationMemory().firstOrNull { it.role == "user" }

    /** Search the whole permanent memory; honest empty when nothing matches. */
    fun searchConversationMemory(query: String, limit: Int = 8): List<Msg> {
        val all = loadConversationMemory()
        if (query.isBlank()) return all.takeLast(limit)
        return all.map { it to memoryScore(query, it.text) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Msg, Int>> { it.second }
                .thenByDescending { it.first.time })
            .take(limit).map { it.first }.sortedBy { it.time }
    }

    /**
     * Recall block injected before every reply: first message, relevant
     * memories for the current request, and an honesty rule. Crow answers
     * about the past from this record only — never invents a memory.
     */
    fun recallFor(userText: String): String {
        val all = loadConversationMemory()
        if (all.isEmpty()) return ""
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
            java.util.Locale.US)
        fun line(m: Msg) = "- [${fmt.format(java.util.Date(m.time))}] " +
            (if (m.role == "user") "آرام" else "الغراب") + ": " +
            redactSecrets(m.text).replace("\n", " ").take(300)
        val first = all.firstOrNull { it.role == "user" }
        val hits = (if (userText.isBlank()) all.takeLast(8)
            else all.map { it to memoryScore(userText, it.text) }
                .filter { it.second > 0 }
                .sortedWith(compareByDescending<Pair<Msg, Int>> {
                    it.second }.thenByDescending { it.first.time })
                .take(8).map { it.first }
                .sortedBy { it.time })
            .filter { it.time != first?.time }
        val sb = StringBuilder()
        sb.append("\n\n[ذاكرة المحادثة الدائمة من ملف كمبيوترك ")
        sb.append("memory/conversation-memory.jsonl — ${all.size} رسالة محفوظة، ")
        sb.append("ارجع لها دائماً ولا تنساها]")
        first?.let { sb.append("\nأول رسالة من آرام: ").append(line(it)) }
        if (hits.isNotEmpty()) {
            sb.append("\nذكريات ذات صلة بطلب آرام الحالي:")
            hits.forEach { sb.append("\n").append(line(it)) }
        } else if (isMemoryQuestion(userText)) {
            sb.append("\nلا توجد ذكرى مطابقة في السجل لهذا السؤال؛ ")
            sb.append("قل بصدق إنك لا تجدها في ذاكرتك ولا تختلق ذكرى أبداً.")
        }
        sb.append("\nقاعدة الذاكرة: ما يخص الماضي أجب عنه من هذا السجل ")
        sb.append("فقط بدقة وتاريخه إن لزم، وإن لم توجد المعلومة قل إنها ")
        sb.append("غير موجودة بذاكرتك بدل اختلاقها.")
        return sb.toString()
    }
    private val skillsFile = File(computer, "memory/skills.json")
    fun loadSkills(): MutableList<CrowSkill> {
        if (!skillsFile.exists()) {
            val defaults = defaultSkills().toMutableList()
            saveSkills(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(skillsFile.readText())
            val loaded = MutableList(arr.length()) { i -> val o = arr.getJSONObject(i)
                CrowSkill(o.optString("id"), o.optString("name"), o.optString("description"),
                    o.optString("instructions"), o.optString("whenToUse"), o.optBoolean("enabled", true)) }
            // Merge in newly shipped default skills without touching آرام's own edits.
            val missing = defaultSkills().filter { d -> loaded.none { it.id == d.id } }
            if (missing.isNotEmpty()) { loaded.addAll(missing); saveSkills(loaded) }
            loaded
        } catch (e: Throwable) { defaultSkills().toMutableList() }
    }
    @Synchronized fun saveSkills(skills: List<CrowSkill>) {
        try {
            skillsFile.parentFile?.mkdirs()
            val arr = JSONArray()
            skills.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)
                .put("description", it.description).put("instructions", it.instructions)
                .put("whenToUse", it.whenToUse).put("enabled", it.enabled)) }
            val tmp = File(skillsFile.parentFile, "skills.json.tmp")
            tmp.writeText(arr.toString())
            if (!tmp.renameTo(skillsFile)) { skillsFile.writeText(arr.toString()); tmp.delete() }
        } catch (e: Throwable) { /* skills persistence must never crash the UI */ }
    }
    /** 1.63: current user's own name (asked first open, editable in
     *  Settings). Blank = not asked yet; developer stays آرام أويال. */
    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(v) = prefs.edit().putString("user_name",
            crow163CleanUserName(v)).apply()
    /** «الموافقة دائماً»: آرام chose to stop repeated approval cards. */
    var approveAlways: Boolean
        get() = prefs.getBoolean("approve_always", false)
        set(v) = prefs.edit().putBoolean("approve_always", v).apply()
    /** GitHub OAuth app client id آرام created once (not a secret). */
    var githubClientId: String
        get() = prefs.getString("github_client_id", "") ?: ""
        set(v) = prefs.edit().putString("github_client_id", v.trim()).apply()
    /** Proactive awareness: pending-task alerts + respectful suggestions. */
    var proactive: Boolean
        get() = prefs.getBoolean("proactive", true)
        set(v) = prefs.edit().putBoolean("proactive", v).apply()
    var pendingTask: String
        get() = prefs.getString("pending_task", "") ?: ""
        set(v) = prefs.edit().putString("pending_task", v.take(300))
            .putLong("pending_since", if (v.isBlank()) 0 else System.currentTimeMillis()).apply()
    val pendingSince: Long get() = prefs.getLong("pending_since", 0)
    /**
     * Durable task checkpoint: if the net drops or the app/process dies
     * mid-task, the task stays saved in Crow's computer and resumes
     * automatically on reconnect/relaunch instead of starting over.
     */
    var checkpointTask: String
        get() = prefs.getString("checkpoint_task", "") ?: ""
        set(v) = prefs.edit().putString("checkpoint_task", v.take(4000)).apply()
    var checkpointAttempt: Int
        get() = prefs.getInt("checkpoint_attempt", 0)
        set(v) = prefs.edit().putInt("checkpoint_attempt", v).apply()
    val checkpointAt: Long get() = prefs.getLong("checkpoint_at", 0)
    fun saveCheckpoint(task: String, attempt: Int) {
        prefs.edit().putString("checkpoint_task", task.take(4000))
            .putInt("checkpoint_attempt", attempt)
            .putLong("checkpoint_at", System.currentTimeMillis()).apply()
    }
    fun clearCheckpoint() {
        prefs.edit().remove("checkpoint_task").remove("checkpoint_attempt")
            .remove("checkpoint_at").apply()
    }
    /** 1.41 durable stop latch: Aram said «توقف» — no loop, typing,
     *  polling, resume or proactive reopening of the stopped work
     *  until his new explicit conversation order clears it. Survives
     *  process death so auto-resume can never resurrect it. */
    var stopLatchAt: Long
        get() = prefs.getLong("crow141_stop_at", 0)
        set(v) = prefs.edit().putLong("crow141_stop_at", v).apply()
    var stopLatchReason: String
        get() = prefs.getString("crow141_stop_reason", "") ?: ""
        set(v) = prefs.edit().putString("crow141_stop_reason",
            v.take(300)).apply()
    /** 1.28 open-task registry pointer: the one task Crow still owes
     *  Aram a result for; survives process death, cleared only when the
     *  result/failure is delivered. */
    val openTaskId: String get() = prefs.getString("open_task_id", "") ?: ""
    val openTaskText: String get() = prefs.getString("open_task_text", "") ?: ""
    /** 1.94 plan lock: the one repo this task is pinned to. */
    var lockedRepo194: String
        get() = prefs.getString("locked_repo_194", "") ?: ""
        set(v) { prefs.edit().putString("locked_repo_194", v)
            .apply() }
    /** 1.99.5: plan id آرام unpinned with the × on the pinned
     *  bar — bar stays hidden for that plan across reopening,
     *  the plan itself keeps tracking. */
    /** 1.99.12: user-message sequence for the 60% suitable-
     *  reaction quota; persisted so the rate holds across
     *  reopening instead of restarting at every launch. */
    var reactionSeq19912: Int
        get() = prefs.getInt("reaction_seq_19912", 0)
        set(v) { prefs.edit()
            .putInt("reaction_seq_19912", v).apply() }
    var plan196UnpinnedId: String
        get() = prefs.getString("plan_196_unpinned_id", "") ?: ""
        set(v) { prefs.edit()
            .putString("plan_196_unpinned_id", v).apply() }
    /** 1.96 pinned work plan state (steps checked on evidence). */
    // 1.99.71 heaviness: plan196 was JSON-parsed on
    // EVERY recomposition (read in composition); cache
    // the parsed plan, invalidated only on write.
    private var plan196Cache: Crow196Plan? = null
    private var plan196CacheRaw: String? = null
    var plan196: Crow196Plan?
        get() {
            val raw = prefs.getString("plan_196", "") ?: ""
            if (raw == plan196CacheRaw) return plan196Cache
            plan196CacheRaw = raw
            plan196Cache = raw.takeIf { it.isNotBlank() }
                ?.let { Crow196Plan.fromJson(it) }
            return plan196Cache
        }
        set(v) {
            plan196Cache = v
            plan196CacheRaw = v?.toJson() ?: ""
            if (v == null) prefs.edit().remove("plan_196").apply()
            else prefs.edit().putString("plan_196", v.toJson())
                .apply()
        }
    val openTaskPhase: String get() = prefs.getString("open_task_phase", "") ?: ""
    val openTaskAt: Long get() = prefs.getLong("open_task_at", 0)
    val openTaskProgressAt: Long get() = prefs.getLong("open_task_progress_at", 0)
    fun saveOpenTask(id: String, task: String) {
        val now = System.currentTimeMillis()
        prefs.edit().putString("open_task_id", id)
            .putString("open_task_text", task.take(4000))
            .putString("open_task_phase", "THINKING")
            .putLong("open_task_at", now)
            .putLong("open_task_progress_at", now).apply()
    }
    fun touchOpenTask(phase: String) {
        if (openTaskId.isBlank()) return
        prefs.edit().putString("open_task_phase", phase)
            .putLong("open_task_progress_at", System.currentTimeMillis()).apply()
    }
    fun clearOpenTask() {
        prefs.edit().remove("open_task_id").remove("open_task_text")
            .remove("open_task_phase").remove("open_task_at")
            .remove("open_task_progress_at").apply()
    }
    var recentRequests: String
        get() = prefs.getString("recent_requests", "") ?: ""
        set(v) = prefs.edit().putString("recent_requests", v.take(2000)).apply()
    var proactiveDay: Int
        get() = prefs.getInt("proactive_day", -1)
        set(v) = prefs.edit().putInt("proactive_day", v).apply()
    var proactiveCount: Int
        get() = prefs.getInt("proactive_count", 0)
        set(v) = prefs.edit().putInt("proactive_count", v).apply()
    /** آرام's own phone number with country code, entered by him, used only
     *  to fill login/signup forms; he enters SMS codes himself. No fake or
     *  borrowed numbers, no verification bypass — ever. */
    var agentPhone: String
        get() = prefs.getString("agent_phone", "") ?: ""
        set(v) = prefs.edit().putString("agent_phone", v.trim()).apply()
    var githubLogin: String
        get() = prefs.getString("github_login", "") ?: ""
        set(v) = prefs.edit().putString("github_login", v.trim()).apply()

    private val lessonsFile = File(computer, "memory/lessons.md")
    /** Error learning: error + cause + future rule, retrieved before similar work. */
    fun recordLesson(error: String, cause: String, rule: String) {
        try {
            lessonsFile.parentFile?.mkdirs()
            val entry = "- خطأ: ${error.take(220)} | السبب: ${cause.take(220)} | قاعدة: ${rule.take(280)}\n"
            val old = if (lessonsFile.exists()) lessonsFile.readText() else ""
            if (!old.contains(entry.trim())) {
                val kept = (old.lines().filter { it.isNotBlank() }.takeLast(59) + entry.trim())
                lessonsFile.writeText(kept.joinToString("\n") + "\n")
            }
        } catch (e: Throwable) { /* learning must never crash the app */ }
    }
    fun readLessons(): String =
        if (lessonsFile.exists()) lessonsFile.readText().takeLast(5000) else ""

    var vpnCountry: String
        get() = prefs.getString("vpn_country", "") ?: ""
        set(v) = prefs.edit().putString("vpn_country", v).apply()
    var mediaProvider: String
        get() = prefs.getString("media_provider", "") ?: ""
        set(v) = prefs.edit().putString("media_provider", v.trim().lowercase()).apply()
    fun loadSchedules(): MutableList<CrowSchedule> {
        val raw = prefs.getString("schedules", "[]") ?: "[]"
        return try { val a = JSONArray(raw); MutableList(a.length()) { i ->
            val o=a.getJSONObject(i); CrowSchedule(o.optString("id"),o.optString("task"),o.optLong("at")) }
            .filter { it.atMillis > System.currentTimeMillis() - 86400000 }.toMutableList()
        } catch (e: Throwable) { mutableListOf() }
    }
    @Synchronized fun saveSchedule(s: CrowSchedule) {
        val list = loadSchedules().filter { it.id != s.id } + s
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("task",it.task).put("at",it.atMillis)) }
        prefs.edit().putString("schedules", a.toString()).apply()
        appendMemory("مهمة مجدولة: ${s.task} — ${scheduleLabel(s.atMillis)}")
    }
    @Synchronized fun removeSchedule(id: String) {
        val list = loadSchedules().filter { it.id != id }
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("task",it.task).put("at",it.atMillis)) }
        prefs.edit().putString("schedules", a.toString()).apply()
    }
    /** Visual memory: what آرام showed/generated, retrievable later. */
    fun rememberVisual(kind: String, description: String) {
        try { val f = File(computer, "memory/visual-memory.md"); f.parentFile?.mkdirs()
            f.appendText("- [$kind] ${description.take(600)}\n")
            val lines=f.readLines().takeLast(80); f.writeText(lines.joinToString("\n")+"\n")
        } catch (e: Throwable) {}
    }
    fun readVisualMemory(): String {
        val f = File(computer, "memory/visual-memory.md")
        return if (f.exists()) f.readText().takeLast(3000) else ""
    }
    fun readMemory(): String = if (memoryFile.exists()) memoryFile.readText().takeLast(6000) else ""
    fun appendMemory(note: String) {
        memoryFile.parentFile?.mkdirs()
        memoryFile.appendText("\n- " + redactSecrets(note).take(500) + "\n")
    }
}


fun defaultSkills(): List<CrowSkill> = listOf(
    CrowSkill("deep-research", "بحث عميق بالمصادر", "بحث إنترنت واسع ومتقاطع قبل الإجابة",
        "ابحث بعدة صياغات، افتح المصادر الأقوى، قارن بينها، واذكر مصادرك. لا تخمّن معلومة حديثة.",
        "عند أي سؤال عن خبر أو معلومة حديثة أو مقارنة أو تحقق"),
    CrowSkill("code-github", "كتابة كود ورفع GitHub", "بناء مشاريع وكود ورفعها لمستودعات آرام",
        "اكتب الكود في حاسوبك، اختبره بالتيرمنال قدر الإمكان، ثم ارفعه إلى GitHub بعد موافقة آرام، واذكر رابط الكوميت.",
        "عند طلب تطبيق أو كود أو تعديل مستودع أو رفع ملفات"),
    CrowSkill("media-creation", "إنشاء وسائط وملفات", "صور وفيديو وصوت وملفات حقيقية في المحادثة",
        "استعمل create_image/create_video/create_audio/create_file فعلياً، وبيّن بصدق إن كان الإنشاء محلياً أو عبر مفتاح المزود.",
        "عند طلب صورة أو فيديو أو صوت أو ملف أو مستند"),
    CrowSkill("attachment-analysis", "تحليل مرفقات وروابط", "فهم صور وملفات وPDF وروابط يرسلها آرام",
        "حلّل المرفق أو محتوى الرابط المرفق بدقة، استخرج النصوص والأخطاء والمطلوب، واذكر المصدر وحدود التحليل.",
        "عند إرسال صورة أو ملف أو PDF أو رابط"),
    CrowSkill("arabic-writing", "كتابة عربية فخمة", "صياغة عربية عراقية قوية وواضحة",
        "اكتب بعربية عراقية سليمة، مباشرة وجريئة، دون حشو أو ردود محفوظة، وطول يناسب الطلب.",
        "عند طلب كتابة أو صياغة أو شرح أو رسالة"),
    CrowSkill("code-engineering", "هندسة كود احترافية", "بحث مستودعات وحزم واختبار كود وبناء مشاريع",
        "ابحث في مستودعات GitHub وحزم PyPI/npm/Maven بأدواتك المجانية، اكتب كوداً نظيفاً في حاسوبك، اختبره بالتيرمنال وRegex وJSON، واذكر ما تحققت منه فعلاً.",
        "عند كتابة كود أو اختيار مكتبة أو إصلاح خطأ برمجي أو بناء مشروع"),
    CrowSkill("programming-mastery", "قاعدة معرفة برمجية عملاقة",
        "Android/Kotlin/Compose/Gradle وأخطاء شائعة وحلولها وقوالب سلامة",
        "قاعدة داخلية: Android (Activity lifecycle, Compose state/recomposition, coroutines/Flow, Room, WorkManager, WebView cookies, permissions, KeyStore, FileProvider), Kotlin (null safety, sealed/data class, extension, inline/reified, delegation), Gradle (AGP/Kotlin/Compose compiler توافق الإصدارات، gradle wrapper ملتزم لا مولّد بالـCI، dependencyResolutionManagement، Chaquopy buildPython نفس إصدار بايثون، ML Kit artifacts)، أخطاء شائعة: unresolved reference=import/dependency ناقص، duplicate class=تعارض نسخ، manifest activity بلا كلاس، ERR_ACCESS_DENIED لملفات WebView المحلية فاستعمل loadDataWithBaseURL، كوميتات متقطعة ممنوعة. عند الحاجة ابحث الوثائق الرسمية (developer.android.com, kotlinlang.org, docs.gradle.org, chaquo.com) بأداة البحث واذكر المصدر. استعمل قوالب معروفة السلامة، افحص imports/المراجع/الأنواع، جمّع واختبر قبل الرفع، حلّل سجلات CI، واسترجع memory/build-errors.md قبل كل بناء.",
        "عند أي برمجة أو بناء تطبيق أو إصلاح خطأ تجميع/CI أو اختيار مكتبة"),
    CrowSkill("reverse-engineering", "هندسة عكسية تحليلية", "تحليل ثابت لملفات APK/ELF/PE يملكها آرام",
        "حلّل الملف المرفوع بأداة analyze_file: بصمات وإنتروبيا وسلاسل وبنية، وفسّر النتائج وحدودها. فقط ملفات يملكها آرام أو مصرّح له بتحليلها.",
        "عند إرفاق APK أو ملف تنفيذي أو مكتبة وطلب تحليلها أو فهم بنيتها"),
    CrowSkill("cybersecurity", "أمن سيبراني دفاعي", "فحص DNS/TLS/ترويسات/CVE لنطاقات مصرّحة",
        "استعمل dns_lookup وrdap_domain وip_info وhttp_headers وtls_check وcve_lookup دفاعياً على ما يملكه آرام أو مصرّح له باختباره في بيئة آمنة، دون تجاوز حواجز أو استغلال ضد الآخرين، واذكر المصدر والحدود.",
        "عند فحص نطاق أو شهادة أو ثغرة CVE أو ترويسات أمان أو معلومات IP"),
    CrowSkill("pro-ui-design", "تصميم واجهات احترافية",
        "نظام تصميم فخم RTL وMaterial 3 وخطوط عربية مميزة لكل واجهة",
        "استعمل أداة design_system أولاً وطبّق نظام تصميم الغراب دائماً: " +
            "ألوان داكنة فخمة بهوية حمراء/ذهبية، مسافات 4/8/16/24، زوايا 16-24، " +
            "تسلسل بصري واضح، RTL كامل، Material 3، خط عربي مميز مرخص OFL " +
            "(Cairo أو Tajawal أو IBM Plex Sans Arabic) مدمجاً في res/font أو " +
            "downloadable fonts، حالات فارغة/تحميل/خطأ مصممة، أهداف لمس 48dp، " +
            "تباين مقروء، وحركة خفيفة. لا واجهة رمادية باهتة ولا نصوص مقصوصة.",
        "عند تصميم أي واجهة أو شاشة أو تطبيق أو موقع أو بطاقة"),
    CrowSkill("pro-app-builder", "إنشاء تطبيقات احترافية كاملة الوظائف",
        "تطبيقات حقيقية تعمل بوظائفها، بلا قوالب وهمية أو أزرار شكلية",
        "كل تطبيق تبنيه ينفّذ وظيفته الحقيقية كاملة: شاشات فعلية، كل زر " +
            "يفعل شيئاً حقيقياً، بيانات محفوظة، حالات خطأ صادقة. قبل التسليم " +
            "شغّل app_quality_gate وتحقق من مسار الاستعمال الفعلي من أول ضغطة " +
            "لآخر نتيجة، وارفض الشاشات الشكلية (وصف + خانة + حفظ). ابنِ وراقب " +
            "CI حتى يخضرّ ولا تدّعِ APK قبل نجاح البناء. معيار الجودة احترافي " +
            "عالٍ قابل للاختبار، بلا وعد مطلق بمطابقة أي منتج آخر.",
        "عند بناء أي تطبيق أو APK أو مشروع أو قالب"),
    CrowSkill("luxury-templates", "قوالب فخمة وخطوط عربية",
        "قوالب جاهزة فخمة: تحميل يوتيوب، ملاحظات، حاسبة، وتصاميم عربية",
        "ابدأ من قوالب الغراب الوظيفية (تحميل يوتيوب بثلاث شاشات، ملاحظات، " +
            "حاسبة) وخصّصها بهوية آرام الفخمة وخط عربي مميز وRTL وMaterial 3. " +
            "إن لم يوجد قالب لوظيفة الطلب اكتب التنفيذ الحقيقي بنفسك بنفس " +
            "نظام التصميم، ولا تسلّم قالباً فارغاً أبداً.",
        "عند طلب قالب أو تصميم فخم أو خط عربي أو تطبيق جاهز")
)
