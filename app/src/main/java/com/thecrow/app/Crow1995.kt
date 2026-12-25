package com.thecrow.app

// 1.99.5 (آرام live screenshot): «في الرسالة المثبتة يجب ان
// يظهر يمينها زر x صغير لالغاء تثبيتها». A small × on the
// right of the pinned bar unpins it: the bar disappears and
// the plan message stays in the chat unpinned, while the
// plan itself keeps tracking (unpinning is not cancelling).
// The choice persists per plan id, so reopening does not
// re-pin it, and the next new plan pins normally.

const val CROW1995_BATCH = true

/** Pinned bar shows unless آرام unpinned this exact plan. */
fun crow1995PinnedBarVisible(planId: String,
        unpinnedPlanId: String): Boolean =
    planId.isNotBlank() && planId != unpinnedPlanId

fun crow1995PromptNote(): String =
    "\nقاعدة 1.99.5 الملزمة من آرام: يمين شريط الرسالة " +
    "المثبتة زر × صغير لإلغاء تثبيتها؛ إلغاء التثبيت يخفي " +
    "الشريط فقط ولا يحذف الرسالة ولا يوقف الخطة.\n"
