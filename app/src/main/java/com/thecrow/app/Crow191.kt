package com.thecrow.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 1.91: Aram — «حين افتح صفحة التعديل يجب ان استطيع التعديل
// في نفس الخانة وليس اسفل القائمة». Root: tapping «تعديل» on a
// skill opened the shared form at the very bottom of the list,
// below install/add rows, so he had to hunt for it. The edit form
// now renders inside the opened skill's own card; the bottom form
// is only for adding a new skill. General rule for every editable
// settings slot: editing happens in place, never at list bottom.
const val CROW191_EDIT_IN_PLACE = true

/** True when the edit form belongs inside this open slot. */
fun crow191EditInThisSlot(openId: String?, editingId: String?,
                          slotId: String): Boolean =
    CROW191_EDIT_IN_PLACE && openId == slotId && editingId == slotId

/** The bottom form is for a brand-new entry only. */
fun crow191BottomFormIsNewOnly(showForm: Boolean,
                               editingId: String?): Boolean =
    showForm && editingId == null

/** Shared skill form, rendered in place (edit) or at the add row
 *  (new) — same fields, same save/cancel behaviour as before. */
@Composable
fun Crow191SkillForm(
    editing: Boolean,
    name: String, onName: (String) -> Unit,
    desc: String, onDesc: (String) -> Unit,
    instructions: String, onInstructions: (String) -> Unit,
    whenToUse: String, onWhenToUse: (String) -> Unit,
    onSave: () -> Unit, onCancel: () -> Unit
) {
    Column(Modifier.padding(top = 10.dp)) {
        Text(if (editing) "تعديل مهارة" else "مهارة جديدة",
            fontWeight = FontWeight.Bold, color = Bone)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(name, onName, Modifier.fillMaxWidth(),
            label = { Text("اسم المهارة") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(desc, onDesc, Modifier.fillMaxWidth(),
            label = { Text("الوصف") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(instructions, onInstructions,
            Modifier.fillMaxWidth(),
            label = { Text("التعليمات (ماذا يفعل الغراب فعلياً)") },
            minLines = 2, maxLines = 5)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(whenToUse, onWhenToUse,
            Modifier.fillMaxWidth(),
            label = { Text("متى تُستعمل") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        Row {
            Button(onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blood)) {
                Text(if (editing) "حفظ التعديل" else "إضافة المهارة")
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onCancel) { Text("إلغاء") }
        }
    }
}
