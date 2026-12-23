package com.thecrow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** 1.27 intelligence desktop apps: real windows over crow127Tool itself. */
val CROW127_DESKTOP_APPS: List<DesktopApp> = listOf(
    DesktopApp("selfverify", "Self Verify", Icons.Filled.FactCheck, Color(0xFF9BE7C4)),
    DesktopApp("skilllab", "Skill Lab", Icons.Filled.Psychology, Color(0xFFB388E0)),
    DesktopApp("knowledge", "Knowledge Graph", Icons.Filled.Hub, Color(0xFF7CE7D4)),
    DesktopApp("agenda127", "Agenda", Icons.Filled.EventNote, Color(0xFFFFC46B)),
    DesktopApp("backup127", "Encrypted Backup", Icons.Filled.Backup, Color(0xFFE85D5D)),
    DesktopApp("resources127", "Resource Manager", Icons.Filled.Memory, Color(0xFF5DB9E8))
)

@Composable
fun Crow127DesktopApp(store: CrowStore, appId: String, open: (String) -> Unit): Boolean {
    val app = CROW127_DESKTOP_APPS.firstOrNull { it.id == appId } ?: return false
    Column(Modifier.fillMaxSize().background(Panel)) {
        Row(Modifier.fillMaxWidth().background(Panel2)
            .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(app.icon, null, tint = app.tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(app.label, color = Bone, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            Text("ذكاء الغراب 1.27", color = Dim, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxSize()) {
            key(appId) {
                when (appId) {
                    "selfverify" -> C127SelfVerifyApp(store)
                    "skilllab" -> C127SkillLabApp(store)
                    "knowledge" -> C127KnowledgeApp(store)
                    "agenda127" -> C127AgendaApp(store)
                    "backup127" -> C127BackupApp(store)
                    "resources127" -> C127ResourcesApp(store)
                }
            }
        }
    }
    return true
}

@Composable
private fun c127Field(value: String, onChange: (String) -> Unit, label: String,
                      password: Boolean = false, minLines: Int = 1) {
    OutlinedTextField(value = value, onValueChange = onChange,
        label = { Text(label, color = Dim) }, modifier = Modifier.fillMaxWidth(),
        minLines = minLines, singleLine = minLines == 1,
        visualTransformation = if (password) PasswordVisualTransformation()
            else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Bone, unfocusedTextColor = Bone,
            focusedBorderColor = Blood, unfocusedBorderColor = Dim,
            cursorColor = Blood, focusedContainerColor = Panel2,
            unfocusedContainerColor = Panel2))
}

@Composable
private fun c127Buttons(vararg actions: Pair<String, () -> Unit>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { i, (label, act) ->
            if (i == 0) Button(onClick = act, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Blood,
                    contentColor = Bone), shape = RoundedCornerShape(10.dp)) {
                Text(label, fontSize = 12.sp) }
            else OutlinedButton(onClick = act, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)) {
                Text(label, color = Bone, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun c127Output(busy: Boolean, out: String) {
    if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = Blood, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp)); Text("ينفّذ فعلياً…", color = Dim, fontSize = 12.sp)
    }
    if (out.isNotBlank()) SelectionContainer {
        Text(out, color = Bone, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(Panel2)
                .border(1.dp, Dim.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(10.dp))
    }
}

@Composable
private fun c127Page(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

/** Run a real 1.27 tool from its desktop window; the tap is آرام's consent. */
@Composable
private fun rememberC127Runner(store: CrowStore):
        Pair<Boolean, (String, JSONObject, (String) -> Unit) -> Unit> {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val run: (String, JSONObject, (String) -> Unit) -> Unit = { name, args, done ->
        if (!busy) {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    try {
                        crow127Tool(store, name, args, { _, _ -> true }, {})
                            ?: "أداة غير معروفة: $name"
                    } catch (e: Throwable) {
                        "تعذّر: ${e.message ?: e.javaClass.simpleName}"
                    }
                }
                busy = false; done(result)
            }
        }
    }
    return busy to run
}

@Composable
private fun C127SelfVerifyApp(store: CrowStore) {
    var path by remember { mutableStateOf("workspace/") }
    var contains by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    c127Page {
        Text("تحقق بدليل قبل ادعاء النجاح: ملف وبصمته ونصه، الشبكة، وسجل التحققات.",
            color = Dim, fontSize = 13.sp)
        c127Field(path, { path = it }, "مسار داخل كمبيوتر الغراب")
        c127Field(contains, { contains = it }, "نص يجب أن يوجد (اختياري)")
        c127Buttons(
            "تحقق من الملف" to { run("self_verify", JSONObject()
                .put("action", "file").put("path", path)
                .put("contains", contains)) { out = it } },
            "الشبكة" to { run("self_verify", JSONObject()
                .put("action", "network")) { out = it } },
            "السجل" to { run("self_verify", JSONObject()
                .put("action", "log")) { out = it } })
        c127Output(busy, out)
    }
}

@Composable
private fun C127SkillLabApp(store: CrowStore) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var whenToUse by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    fun args(action: String) = JSONObject().put("action", action)
        .put("name", name).put("description", desc)
        .put("instructions", instructions).put("when_to_use", whenToUse)
    c127Page {
        Text("اصنع مهارة من نجاح حقيقي: اختبر جودتها أولاً ثم احفظها مفعّلة.",
            color = Dim, fontSize = 13.sp)
        c127Field(name, { name = it }, "اسم المهارة")
        c127Field(desc, { desc = it }, "وصفها")
        c127Field(instructions, { instructions = it }, "تعليماتها التنفيذية", minLines = 3)
        c127Field(whenToUse, { whenToUse = it }, "متى تُستعمل")
        c127Buttons(
            "اختبر" to { run("skill_lab", args("test")) { out = it } },
            "احفظ مفعّلة" to { run("skill_lab", args("create")) { out = it } },
            "المكتبة" to { run("skill_library", JSONObject()
                .put("action", "stats")) { out = it } })
        c127Output(busy, out)
    }
}

@Composable
private fun C127KnowledgeApp(store: CrowStore) {
    var query by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    c127Page {
        Text("علاقات مشاريعك وأخطاء الغراب وتفضيلاتك وملفاته ومهاراته في رسم واحد.",
            color = Dim, fontSize = 13.sp)
        c127Field(query, { query = it }, "ابحث عن عقدة: مشروع/مهارة/قاعدة")
        c127Buttons(
            "ابنِ الرسم" to { run("knowledge_graph", JSONObject()
                .put("action", "build")) { out = it } },
            "استعلم" to { run("knowledge_graph", JSONObject()
                .put("action", "query").put("query", query)) { out = it } },
            "إحصاء" to { run("knowledge_graph", JSONObject()
                .put("action", "stats")) { out = it } })
        Spacer(Modifier.height(2.dp))
        c127Buttons(
            "بحث ملفات بالمعنى" to { run("semantic_files", JSONObject()
                .put("action", "search").put("query", query)) { out = it } },
            "فهرس الملفات" to { run("semantic_files", JSONObject()
                .put("action", "index")) { out = it } })
        c127Output(busy, out)
    }
}

@Composable
private fun C127AgendaApp(store: CrowStore) {
    var title by remember { mutableStateOf("") }
    var project by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    c127Page {
        Text("جدول الغراب الذاتي: مشاريع وأولويات ومتابعات مستحقة.",
            color = Dim, fontSize = 13.sp)
        c127Field(title, { title = it }, "بند جديد")
        c127Field(project, { project = it }, "المشروع (اختياري)")
        c127Buttons(
            "أضف" to { run("agenda", JSONObject().put("action", "add")
                .put("title", title).put("project", project)
                .put("priority", "high")) { out = it } },
            "اليوم" to { run("agenda", JSONObject()
                .put("action", "today")) { out = it } },
            "الكل" to { run("agenda", JSONObject()
                .put("action", "list")) { out = it } })
        c127Buttons(
            "متابعات مستحقة" to { run("agenda", JSONObject()
                .put("action", "followup")) { out = it } },
            "مراقبة استباقية" to { run("proactive_watch", JSONObject()
                .put("action", "check")) { out = it } })
        c127Output(busy, out)
    }
}

@Composable
private fun C127BackupApp(store: CrowStore) {
    var password by remember { mutableStateOf("") }
    var file by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    c127Page {
        Text("نسخة مشفرة AES-GCM بذاكرة الغراب ومشاريعه ومهاراته، دون أي أسرار. " +
            "كلمة السر لا تُحفظ أبداً؛ بدونها لا تُفتح النسخة.",
            color = Dim, fontSize = 13.sp)
        c127Field(password, { password = it }, "كلمة سر النسخة (8+ أحرف)", password = true)
        c127Field(file, { file = it }, "اسم ملف النسخة للتحقق/الاستعادة")
        c127Buttons(
            "صدّر مشفرة" to { run("encrypted_backup", JSONObject()
                .put("action", "export").put("password", password)) { out = it } },
            "القائمة" to { run("encrypted_backup", JSONObject()
                .put("action", "list")) { out = it } })
        c127Buttons(
            "تحقق" to { run("encrypted_backup", JSONObject()
                .put("action", "verify").put("password", password)
                .put("file", file)) { out = it } },
            "استعد" to { run("encrypted_backup", JSONObject()
                .put("action", "restore").put("password", password)
                .put("file", file)) { out = it } })
        c127Output(busy, out)
    }
}

@Composable
private fun C127ResourcesApp(store: CrowStore) {
    var out by remember { mutableStateOf("") }
    val (busy, run) = rememberC127Runner(store)
    c127Page {
        Text("ذاكرة وبطارية وشبكة وتخزين حقيقية من نظام الهاتف، وتوصية توازٍ آمنة.",
            color = Dim, fontSize = 13.sp)
        c127Buttons(
            "الحالة" to { run("resource_manager", JSONObject()
                .put("action", "status")) { out = it } },
            "التوصية" to { run("resource_manager", JSONObject()
                .put("action", "recommend")) { out = it } })
        c127Buttons(
            "ملف قصد آرام" to { run("intent_profile", JSONObject()
                .put("action", "show")) { out = it } },
            "قواعد الأخطاء" to { run("error_rules", JSONObject()
                .put("action", "list")) { out = it } })
        c127Output(busy, out)
    }
}
