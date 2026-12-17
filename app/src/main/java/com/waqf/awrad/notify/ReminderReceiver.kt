package com.waqf.awrad.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.waqf.awrad.data.ContentRepository
import com.waqf.awrad.data.UserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives the daily alarm and posts the notification, and re-arms both alarms after a reboot
 * (an alarm does not survive one).
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val store = UserStore(app)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val s = store.settings.first()
                if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent.action == "android.intent.action.MY_PACKAGE_REPLACED"
                ) {
                    Reminders.rescheduleAll(app, s.morning, s.evening)
                    return@launch
                }
                val which = intent.getStringExtra(Reminders.EXTRA_SESSION)
                if (which != "morning" && which != "evening") {
                    // منبّهٌ بلا هويّة: لا يُفترض أنّه الصباح، فيُعاد ضبطُ الاثنين
                    // ولا يُعرض تنبيهٌ قد يكون في غير وقته.
                    Reminders.rescheduleAll(app, s.morning, s.evening)
                    return@launch
                }
                val morning = which == "morning"
                val r = if (morning) s.morning else s.evening
                // المنبّه صار لمرّةٍ واحدة (انظر Reminders.schedule)، فيُضبط ليومٍ
                // آخر فورَ وقوعه — قبل عرض التنبيه، لئلّا ينقطع إن أخفق العرض.
                Reminders.schedule(app, morning, r)
                if (!r.enabled) return@launch
                // The count comes from the content itself, so the notification never promises
                // a number the session does not hold.
                val items = runCatching {
                    ContentRepository(app).library().categories
                        .firstOrNull { it.id == if (morning) "morning" else "evening" }
                        ?.items.orEmpty()
                }.getOrDefault(emptyList())
                Reminders.post(
                    context = app,
                    morning = morning,
                    r = r,
                    count = items.size,
                    minutes = estimateMinutes(items.sumOf { it.zikr.length }, items.sumOf { it.count.coerceAtLeast(1) }),
                )
            } finally {
                pending.finish()
            }
        }
    }

    /** A rough read time: about 60 letters a second aloud, plus a breath for each repetition. */
    private fun estimateMinutes(letters: Int, repeats: Int): Int =
        ((letters / 60.0 + repeats * 1.2) / 60.0).let { if (it < 1) 1 else Math.round(it).toInt() }
}
