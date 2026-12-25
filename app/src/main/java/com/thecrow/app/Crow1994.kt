package com.thecrow.app

// 1.99.4 (آرام live screenshot): Using Computer badge stayed
// visible while the agent was stopped, not working, and the
// pinned plan sat at a proven failure — «لكنه متوقف لا يعمل».
// Root: done() kept computerActive while a surface was open,
// crow198ComputerInUse ignored `working` for Linux/desktop,
// and linuxActive persisted as a session flag. Using badges
// now mean actual use only: gated on real work in the header,
// cleared at start/done/stop, and late surface events after
// the work ends cannot resurrect them.

const val CROW1994_BATCH = true

/** Badges visible only during actual work, never when idle
 *  or stopped — whatever stale surface/session flags remain.
 *  Pure. */
fun crow1994VisibleBadgeLabels(labels: List<String>,
        working: Boolean, stopped: Boolean): List<String> =
    if (working && !stopped) labels else emptyList()

fun crow1994PromptNote(): String =
    "\nقاعدة 1.99.4 الملزمة من آرام: شارات Using Computer و" +
    "Using Linux وUsing VPN وUsing Tor تظهر فقط أثناء " +
    "الاستعمال الفعلي، وتختفي عند التوقف أو انتهاء العمل — " +
    "لا شارة والوكيل متوقف لا يعمل.\n"
