package com.waqf.awrad.ui.components

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import com.waqf.awrad.data.CountFeedback

/**
 * ما يُحسُّ به عند العدّ. موضعٌ واحدٌ له، فيستوي القارئُ وعدّادُ الأوراد.
 *
 * والنقرةُ صوتُ النظام نفسُه (`SoundEffectConstants.CLICK`) لا ملفٌّ من عندنا:
 * فيسكت إذا أسكت المستخدمُ أصواتَ اللمس في هاتفه، ولا يزيد في حجم التطبيق.
 */
fun View.countTick(mode: CountFeedback) {
    when (mode) {
        CountFeedback.VIBRATE -> performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        CountFeedback.TICK -> playSoundEffect(SoundEffectConstants.CLICK)
        CountFeedback.NONE -> Unit
    }
}

/**
 * تمامُ العدد: هزّةٌ أطولُ تُعلم المستخدمَ أنّ وردَه انتهى **وإن كان بصره في غير**
 * **الشاشة**. وتقع حتى مع «نقرة» و«بلا»، لأنّها إعلامٌ بانتهاء العمل لا صوتُ عدٍّ —
 * غير أنّ «بلا» تُسكت الصوت وتُبقي الهزّة وحدها.
 */
fun View.countDone(mode: CountFeedback) {
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    if (mode == CountFeedback.TICK) playSoundEffect(SoundEffectConstants.CLICK)
}
