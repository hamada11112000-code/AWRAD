package com.waqf.awrad.data

import android.content.Context

/**
 * لونُ خلفيّة النافذة عند الإقلاع.
 *
 * **المشكلة:** ثيمُ النافذة في `res/values` ثابتٌ لا يعرف اللوحةَ التي اختارها
 * القارئ، واللوحةُ محفوظةٌ في DataStore ولا تُقرأ إلا بعد حين. فتُرسم النافذةُ
 * بلونٍ ثم يُرسم فوقها لونُ اللوحة — فيومض البياضُ لحظةً ثم يعود البنّيّ.
 *
 * **والحلّ:** يُحفظ لونُ خلفيّة اللوحة المختارة في `SharedPreferences` — وهي
 * تُقرأ **فورًا** بلا انتظار — فتُصبغ النافذةُ به قبل أن تُرسم أولُ لقطة.
 * فلا يرى القارئ إلا لونَ لوحته.
 */
object WindowTint {

    private const val FILE = "awrad_window"
    private const val KEY = "bg"

    /** يُقرأ في `MainActivity.onCreate` قبل أيّ رسم. */
    fun read(context: Context, fallback: Int): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY, fallback)

    /** يُكتب كلّما تغيّرت اللوحة أو وضعُ الليل. */
    fun write(context: Context, color: Int) {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY, 0) != color) prefs.edit().putInt(KEY, color).apply()
    }
}
