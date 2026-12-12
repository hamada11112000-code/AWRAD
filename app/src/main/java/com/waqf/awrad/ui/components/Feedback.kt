package com.waqf.awrad.ui.components

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.waqf.awrad.data.CountFeedback

/**
 * ما يُحسُّ به عند العدّ: هزّةٌ أو نقرةٌ أو لا شيء. موضعٌ واحدٌ له، فيستوي
 * القارئُ وعدّادُ الأوراد.
 *
 * **ولمَ لا نكتفي بـ`View.performHapticFeedback` و`playSoundEffect`؟**
 * لأنّهما يتبعان إعدادَي «اهتزاز اللمس» و«أصوات اللمس» في النظام، وكثيرٌ من
 * الأجهزة — وMIUI على الخصوص — تُطفئهما افتراضيًّا، فيضغط المستخدمُ ولا يحسّ
 * شيئًا ويظنّ الخللَ فينا. وقد وقع هذا فعلًا على Redmi K20.
 *
 * فالهزّةُ من `Vibrator` مباشرةً (وصلاحيةُ `VIBRATE` معلنةٌ في البيان)،
 * والنقرةُ نغمةٌ قصيرةٌ من `ToneGenerator` على مجرى التنبيهات — فتعملان وإن
 * أُطفئ اهتزازُ اللمس وأصواتُه، وتسكتان بإسكات الجهاز أو إنزال صوته.
 */
class CountFeedbacker internal constructor(
    private val vibrator: Vibrator?,
    private val tone: ToneGenerator?,
    private val mode: CountFeedback,
) {
    /** عدّةٌ واحدة. */
    fun tick() {
        when (mode) {
            CountFeedback.VIBRATE -> vibrate(TICK_MS)
            CountFeedback.TICK -> tone?.startTone(ToneGenerator.TONE_PROP_BEEP, TONE_MS)
            CountFeedback.NONE -> Unit
        }
    }

    /**
     * تمامُ العدد. هزّةٌ أطولُ **مهما كان الاختيار**: فهي ليست صوتَ عدٍّ، بل
     * إعلامٌ بانتهاء الوِرد يبلغ المستخدمَ وبصرُه في غير الشاشة.
     */
    fun done() {
        vibrate(DONE_MS)
        if (mode == CountFeedback.TICK) tone?.startTone(ToneGenerator.TONE_PROP_ACK, TONE_MS * 2)
    }

    private fun vibrate(ms: Long) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        runCatching {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private companion object {
        const val TICK_MS = 18L
        const val DONE_MS = 160L
        const val TONE_MS = 45
    }
}

/**
 * يُنشئ [CountFeedbacker] ويُطلق مُولّدَ النغمة عند الخروج — وهو موردٌ من
 * النظام يبقى محجوزًا إن لم يُطلق.
 */
@Composable
fun rememberCountFeedback(mode: CountFeedback): CountFeedbacker {
    val context = LocalContext.current
    val vibrator = remember(context) { context.vibrator() }
    // لا يُنشأ مُولّدُ النغمة إلا لمن اختار النقرة
    val tone = remember(mode) {
        if (mode == CountFeedback.TICK) {
            runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull()
        } else null
    }
    DisposableEffect(tone) { onDispose { runCatching { tone?.release() } } }
    return remember(vibrator, tone, mode) { CountFeedbacker(vibrator, tone, mode) }
}

private fun Context.vibrator(): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
    }
}.getOrNull()
