package com.waqf.awrad.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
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
            CountFeedback.VIBRATE -> vibrate(TICK_MS, TICK_AMP)
            CountFeedback.TICK -> tone?.startTone(ToneGenerator.TONE_PROP_BEEP, TONE_MS)
            CountFeedback.NONE -> Unit
        }
    }

    /**
     * تمامُ العدد. هزّةٌ أطولُ **مهما كان الاختيار**: فهي ليست صوتَ عدٍّ، بل
     * إعلامٌ بانتهاء الوِرد يبلغ المستخدمَ وبصرُه في غير الشاشة.
     */
    fun done() {
        vibrate(DONE_MS, DONE_AMP)
        if (mode == CountFeedback.TICK) tone?.startTone(ToneGenerator.TONE_PROP_ACK, TONE_MS * 2)
    }

    /**
     * الهزّة. وفيها ثلاثةُ احتياطات، وقعت الحاجةُ إلى كلٍّ منها:
     *
     * **١) «الاستعمال» يُصرَّح به.** `vibrate(effect)` بلا صفاتٍ يُحسب استعمالُه
     * «مجهولًا»، وأندرويد يعامله معاملةَ هزّة اللمس **فيُسكته** إذا أطفأ
     * المستخدمُ «الاهتزاز عند اللمس». وهذا ما كنّا نهرب منه أصلًا، وهو أشبهُ
     * ما يكون بسبب توقّفها بعد حين. فيُصرَّح بأنّه **محاكاةُ جسمٍ ماديّ**
     * (نقرةُ حبّةِ مسبحة) لا هزّةُ لمس، وذاك استعمالٌ لا يَحجبه ذلك المفتاح.
     *
     * **٢) شدّةٌ صريحة.** `DEFAULT_AMPLITUDE` في نبضةٍ قصيرةٍ جدًّا قد تنزل تحت
     * عتبة ما يُحسّ، أو يُسقطها المحرّكُ أصلًا. فتُطلب شدّةٌ معلومة.
     *
     * **٣) بديلٌ قديم.** إن أبى الجهازُ طريقةَ `VibrationEffect` رجعنا إلى
     * الطريقة القديمة بدل أن تذهب الهزّةُ صامتةً كما كان يقع.
     */
    private fun vibrate(ms: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = runCatching {
            VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255))
        }.getOrNull() ?: return
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // **لا `USAGE_TOUCH`**: هو بعينه ما يُسكته مفتاحُ «الاهتزاز عند
                // اللمس». و«محاكاةُ جسمٍ ماديّ» هي وصفُ ما نصنع حقًّا: نقرةُ
                // حبّةِ مسبحة، لا هزّةُ زرٍّ في الواجهة.
                v.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_PHYSICAL_EMULATION),
                )
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(effect, SONIFICATION)
            }
        }.isSuccess
        if (!ok) {
            runCatching {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        }
    }

    private companion object {
        /** أطولُ قليلًا من ١٨ مللي: تلك تنزل أحيانًا تحت عتبة ما يُحسّ. */
        const val TICK_MS = 28L
        const val DONE_MS = 180L
        const val TONE_MS = 45
        const val TICK_AMP = 160
        const val DONE_AMP = 255

        @Suppress("DEPRECATION")
        val SONIFICATION: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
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
