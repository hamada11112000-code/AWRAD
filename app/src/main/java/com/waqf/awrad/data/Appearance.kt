package com.waqf.awrad.data

/**
 * The five palettes the reader can choose between. [AUTO] follows the phone: «مِحبرة» by day,
 * «ليل» by night. The names are the palettes', not Material's, because each is a whole ground
 * and ink pairing rather than a light/dark variant of one hue.
 */
enum class Palette(val label: String, val note: String) {
    AUTO("تلقائي", "مِحبرة في النهار، وليل في الليل"),
    MIHBARA("مِحبرة", "ورقُ مخطوطٍ دافئ وحبرٌ أخضر"),
    LAYL("ليل", "عمقٌ أخضرُ داكن وذهبٌ خفيف"),
    SAHAR("سَحَر", "نيلٌ قبل الفجر وأُفُقٌ مُشمِس"),
    ZAYTOUN("زَيْتون", "خُضرةُ زيتونٍ باهتة وحبرٌ ترابيّ"),
    NUHAS("نُحاس", "فحمٌ ونحاسٌ مُشعّ، تباينٌ عالٍ"),
}

/**
 * The face the zikr body is set in. Every face here was checked against every codepoint in
 * assets/azkar.json by `tools/check_fonts.py`, because the Uthmanic text needs marks that most
 * Arabic faces lack (U+06E1, U+06DA, U+06E5, …) and the honorific ﷺ is U+FDFA.
 */
enum class ZikrFont(val label: String, val note: String) {
    SANS("حديث", "نوتو سانس عربي — يرسم التشكيل والآيات كاملةً"),
    NASKH("أميري", "نسخٌ كلاسيكيّ"),
    SCHEHERAZADE("شهرزاد", "نسخٌ واسعٌ مريحٌ للتشكيل"),
}

/** A time-of-day reminder: a notification, and optionally a sound the reader picked themselves. */
data class Reminder(
    val enabled: Boolean = false,
    /** Minutes since midnight. */
    val minuteOfDay: Int = 0,
    val sound: Boolean = true,
    /** A persisted `content://` uri from the system picker, or null for the default tone. */
    val soundUri: String? = null,
) {
    val hour get() = minuteOfDay / 60
    val minute get() = minuteOfDay % 60
}

/**
 * ما يُحسُّ به عند كلّ عدّة. والقارئُ يختار، فمنهم من يعدّ في مجلسٍ لا يُرفع فيه
 * صوت، ومنهم من يريد نقرةً مسموعة، ومنهم من لا يريد شيئًا.
 */
enum class CountFeedback(val label: String, val note: String) {
    VIBRATE("هزّة", "هزّةٌ خفيفةٌ عند كل عدّة"),
    TICK("نقرة", "صوتُ نقرةٍ خفيف، على صوت النظام"),
    NONE("بلا", "لا هزّةَ ولا صوت"),
}
