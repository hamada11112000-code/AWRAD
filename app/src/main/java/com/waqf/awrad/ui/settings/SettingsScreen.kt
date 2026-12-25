@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.waqf.awrad.ui.settings

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.waqf.awrad.data.ar
import com.waqf.awrad.data.arabicDigits
import com.waqf.awrad.notify.Reminders
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waqf.awrad.data.CountFeedback
import com.waqf.awrad.data.Library
import com.waqf.awrad.data.Palette
import com.waqf.awrad.data.Reminder
import com.waqf.awrad.data.Settings
import com.waqf.awrad.data.ThemeMode
import com.waqf.awrad.data.ZikrFont
import com.waqf.awrad.ui.components.Emblem
import com.waqf.awrad.ui.components.rememberCountFeedback
import com.waqf.awrad.ui.components.WaqfSealBackground
import com.waqf.awrad.ui.theme.AwradTheme
import com.waqf.awrad.ui.theme.family
import com.waqf.awrad.ui.theme.sizeFactor
import com.waqf.awrad.ui.theme.swatch

@Composable
fun SettingsScreen(
    settings: Settings,
    library: Library?,
    versionName: String,
    onTheme: (ThemeMode) -> Unit,
    onPalette: (Palette) -> Unit,
    onZikrFont: (ZikrFont) -> Unit,
    onFontScale: (Float) -> Unit,
    onCountFeedback: (CountFeedback) -> Unit,
    onDoubleTapNext: (Boolean) -> Unit,
    onAutoAdvance: (Boolean) -> Unit,
    onMotion: (Boolean) -> Unit,
    onTapAnywhere: (Boolean) -> Unit,
    onReminder: (Boolean, Reminder) -> Unit,
    onTestReminder: (Boolean) -> Unit,
) {
    val c = AwradTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("الإعدادات", style = MaterialTheme.typography.displaySmall, color = c.ink, modifier = Modifier.padding(horizontal = 4.dp))

        Card {
            Text("المظهر", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to "تلقائي", ThemeMode.LIGHT to "فاتح", ThemeMode.DARK to "ليلي").forEach { (m, label) ->
                    val sel = settings.theme == m
                    Text(
                        label,
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) c.accent else c.card)
                            .clickable { onTheme(m) }
                            .padding(vertical = 10.dp),
                        color = if (sel) Color.White else c.ink,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        Card {
            Text("اللون", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(
                "لكلّ ثيمٍ ورقُه وحبرُه. و«تلقائي» يتبع الهاتف.",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute,
            )
            Spacer(Modifier.height(10.dp))
            PaletteGrid(settings.palette, onPalette)
        }

        Card {
            Text("خطّ الذكر", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(
                "واجهةُ التطبيق بخطّ ريدكس برو. أمّا نصّ الذكر فله خطُّه، لأنّ ريدكس لا يرسم ﷺ " +
                    "ولا علاماتَ الرسم العثماني، فكلُّ خطٍّ هنا مُختبَرٌ على كلّ حرفٍ في الكتاب.",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute,
            )
            Spacer(Modifier.height(10.dp))
            ZikrFont.entries.forEach { f ->
                val sel = settings.zikrFont == f
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (sel) c.accentSoft else c.card)
                        .clickable { onZikrFont(f) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.label, style = MaterialTheme.typography.titleSmall, color = c.ink)
                        Text(f.note, style = MaterialTheme.typography.labelSmall, color = c.mute)
                    }
                    Text(
                        "ﷺ",
                        fontFamily = f.family(),
                        fontSize = (22 * f.sizeFactor()).sp,
                        color = if (sel) c.accent else c.inkSoft,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Card {
            Text("حجم خط الأذكار", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(
                "سبحان اللّه وبحمده",
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                fontFamily = AwradTheme.zikrFont.family(),
                fontSize = (24 * settings.fontScale).sp,
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            Slider(
                value = settings.fontScale,
                onValueChange = onFontScale,
                valueRange = 0.8f..1.6f,
                steps = 7,
                colors = SliderDefaults.colors(thumbColor = c.gold, activeTrackColor = c.accent),
            )
        }

        Card {
            Text("العدّ والحركة", style = MaterialTheme.typography.titleSmall, color = c.ink)
            Spacer(Modifier.height(8.dp))
            ToggleRow("العدّ بالضغط في أيّ موضع من الشاشة", settings.tapAnywhere, onTapAnywhere)
            Spacer(Modifier.height(10.dp))

            Text("ما تُحسّه عند كل عدّة", style = MaterialTheme.typography.bodyMedium, color = c.ink)
            Spacer(Modifier.height(6.dp))
            // الضغطُ على الخيار يُسمعه ويُحسّه في حينه، فلا يحتاج المستخدم أن
            // يخرج إلى العدّاد ليعرف ما اختار.
            // كلُّ خيارٍ له مُحسُّه، فيُجرَّب بالضغط عليه ولو لم يكن مختارًا بعد.
            // ولا تُستدعى `rememberCountFeedback` في لامدا عاديّة: لا يُنادى
            // التركيبيُّ إلا من تركيبيّ، فتُستدعى لكلّ خيارٍ على حدة.
            val vibratePreview = rememberCountFeedback(CountFeedback.VIBRATE)
            val tickPreview = rememberCountFeedback(CountFeedback.TICK)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountFeedback.entries.forEach { f ->
                    val sel = settings.countFeedback == f
                    Text(
                        f.label,
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) c.accent else c.card)
                            .clickable {
                                onCountFeedback(f)
                                when (f) {
                                    CountFeedback.VIBRATE -> vibratePreview.tick()
                                    CountFeedback.TICK -> tickPreview.tick()
                                    CountFeedback.NONE -> Unit
                                }
                            }
                            .padding(vertical = 10.dp),
                        color = if (sel) Color.White else c.ink,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Text(
                settings.countFeedback.note +
                    " — واضغط أيَّ خيارٍ لتجرّبه في حينه. وعند تمام العدد" +
                    " هزّةٌ أطولُ تُعلمك أنّ الوِرد انتهى.",
                style = MaterialTheme.typography.labelSmall,
                color = c.mute,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(10.dp))
            ToggleRow("ضغطتان على وِردٍ تمَّ عدُّه تنقلان إلى أوّل وِردٍ لم يتمّ", settings.doubleTapNext, onDoubleTapNext)
            Spacer(Modifier.height(6.dp))
            ToggleRow("الانتقال تلقائيًا للذكر التالي عند اكتمال العدد", settings.autoAdvance, onAutoAdvance)
            Spacer(Modifier.height(6.dp))
            ToggleRow("الموجة والنبضة عند العدّ", settings.motion, onMotion)
            Text(
                "وإذا أوقف الهاتفُ الحركةَ أُوقفت معه، أيًّا كان هذا الاختيار.",
                style = MaterialTheme.typography.labelSmall,
                color = c.mute,
            )
        }

        ReminderCard(
            title = "أذكار الصباح",
            reminder = settings.morning,
            onChange = { onReminder(true, it) },
            onTest = { onTestReminder(true) },
        )
        ReminderCard(
            title = "أذكار المساء",
            reminder = settings.evening,
            onChange = { onReminder(false, it) },
            onTest = { onTestReminder(false) },
        )

        BatteryHint()

        Card {
            WaqfSealBackground {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Emblem(size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("أوراد", style = MaterialTheme.typography.headlineSmall, color = c.ink)
                            Text("الإصدار $versionName", style = MaterialTheme.typography.labelSmall, color = c.mute)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "وقفٌ للّه تعالى، لا يُباع. نسأل اللّه أن يتقبله وأن ينفع به.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkSoft,
                    )
                    Spacer(Modifier.height(8.dp))
                    val book = library?.book
                    Text(
                        "المحتوى منقول من كتاب «${book?.title?.ifBlank { null } ?: "الصحيح المسند من أذكار اليوم والليلة"}» " +
                            "للشيخ ${book?.author?.ifBlank { null } ?: "مصطفى بن العدوي"}، بأسانيده وتخريجه وأحكامه، " +
                            "مع ذكر رقم الصفحة في الكتاب عند كل ذكر للرجوع إليه.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "الخطوط: ريدكس برو (Readex Pro) للواجهة، ونوتو سانس عربي وأميري وشهرزاد الجديد لنصّ الذكر — كلّها برخصة SIL Open Font License.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute,
                    )
                    // مساحة يظهر فيها الختم تحت آخر سطر: ١٢٠dp بنصّ دليل الهوية
                    Spacer(Modifier.height(120.dp))
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val c = AwradTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .padding(16.dp)
    ) { content() }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = AwradTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White),
        )
    }
}

/** The five palettes as swatches: the ground, and three dots for ink, gold and ring. */
@Composable
private fun PaletteGrid(current: Palette, onPick: (Palette) -> Unit) {
    val c = AwradTheme.colors
    val systemDark = isSystemInDarkTheme()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Palette.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { p ->
                    val s = p.swatch(systemDark)
                    val sel = current == p
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.card)
                            .border(
                                BorderStroke(if (sel) 2.dp else 1.dp, if (sel) c.accent else c.cardBorder),
                                RoundedCornerShape(16.dp),
                            )
                            .clickable { onPick(p) }
                            .padding(3.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(s.background),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "ذِكْر",
                                fontFamily = AwradTheme.zikrFont.family(),
                                fontSize = 19.sp,
                                color = s.ink,
                            )
                            Row(
                                Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                listOf(s.ink, s.gold, s.accent).forEach { dot ->
                                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(dot))
                                }
                            }
                        }
                        Column(Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
                            Text(p.label, style = MaterialTheme.typography.titleSmall, color = c.ink)
                            Text(p.note, style = MaterialTheme.typography.labelSmall, color = c.mute, maxLines = 2)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * One reminder: on or off, its time, and its sound.
 *
 * The sound is a file the reader picks from their own phone. The uri is held with
 * `takePersistableUriPermission`, or the system would stop letting the app read it after a
 * restart and the reminder would fall silent without saying why.
 */
@Composable
private fun ReminderCard(
    title: String,
    reminder: Reminder,
    onChange: (Reminder) -> Unit,
    onTest: () -> Unit,
) {
    val c = AwradTheme.colors
    val context = LocalContext.current
    var askTime by remember { mutableStateOf(false) }

    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onChange(reminder.copy(enabled = true))
    }

    val pickSound = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onChange(reminder.copy(sound = true, soundUri = uri.toString()))
        }
    }

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
                Text(
                    if (reminder.enabled) "ينبّهك ${timeLabel(reminder)}" else "لا تنبيه",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.mute,
                )
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = { on ->
                    if (on && !Reminders.allowed(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onChange(reminder.copy(enabled = on))
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White),
            )
        }

        if (reminder.enabled) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.card)
                    .clickable { askTime = true }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("الوقت", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                Text(timeLabel(reminder), style = MaterialTheme.typography.titleSmall, color = c.accent)
            }
            Spacer(Modifier.height(8.dp))
            ToggleRow("صوت", reminder.sound) { onChange(reminder.copy(sound = it)) }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.accentSoft)
                    .clickable { onTest() }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("جرِّب التنبيه الآن", Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = c.ink)
                Text("اعرِضه", style = MaterialTheme.typography.labelLarge, color = c.accent)
            }
            if (reminder.sound) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.card)
                        .clickable { pickSound.launch(arrayOf("audio/*")) }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("ملفّ الصوت", style = MaterialTheme.typography.bodyMedium, color = c.ink)
                        Text(
                            reminder.soundUri?.let { soundName(context, it) } ?: "نغمة الهاتف الافتراضية",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.mute,
                            maxLines = 1,
                        )
                    }
                    Text("اختر", style = MaterialTheme.typography.labelLarge, color = c.accent)
                }
                if (reminder.soundUri != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "إلى نغمة الهاتف",
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onChange(reminder.copy(soundUri = null)) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.goldInk,
                    )
                }
            }
        }
    }

    if (askTime) {
        val state = rememberTimePickerState(
            initialHour = reminder.hour,
            initialMinute = reminder.minute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { askTime = false },
            confirmButton = {
                TextButton({
                    onChange(reminder.copy(minuteOfDay = state.hour * 60 + state.minute))
                    askTime = false
                }) { Text("تمّ") }
            },
            dismissButton = { TextButton({ askTime = false }) { Text("إلغاء") } },
            text = { TimePicker(state = state) },
        )
    }
}

private fun timeLabel(r: Reminder): String {
    val h12 = if (r.hour % 12 == 0) 12 else r.hour % 12
    val suffix = if (r.hour < 12) "صباحًا" else "مساءً"
    val mm = r.minute.toString().padStart(2, '0').arabicDigits()
    return "${h12.ar()}:$mm $suffix"
}

/** The file's display name from the content provider, or the last path segment as a fallback. */
private fun soundName(context: android.content.Context, uri: String): String {
    val parsed = android.net.Uri.parse(uri)
    val fromProvider = runCatching {
        context.contentResolver.query(parsed, null, null, null, null)?.use { cursor ->
            val col = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (col >= 0 && cursor.moveToFirst()) cursor.getString(col) else null
        }
    }.getOrNull()
    return fromProvider ?: parsed.lastPathSegment ?: "ملفّ مختار"
}

/**
 * تقييدُ البطارية يُسقط المنبّهَ أو يؤخّره، وبعضُ الأجهزة — Xiaomi وHuawei
 * وOppo خاصّةً — تُقيّد كلَّ تطبيقٍ افتراضيًّا. فإن كان التطبيقُ مقيَّدًا بان
 * ذلك هنا، ومعه بابُ الإعدادات، فلا يَحار المستخدمُ لِمَ لا يأتيه التنبيه.
 */
@Composable
private fun BatteryHint() {
    val c = AwradTheme.colors
    val context = LocalContext.current
    // يُعاد الفحصُ كلّما عاد المستخدم من الإعدادات
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var unrestricted by remember { mutableStateOf(Reminders.batteryUnrestricted(context)) }
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                unrestricted = Reminders.batteryUnrestricted(context)
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    if (unrestricted) return

    Card {
        Text("التنبيه قد لا يأتي في وقته", style = MaterialTheme.typography.titleSmall, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text(
            "النظامُ يُقيّد هذا التطبيقَ لتوفير البطارية، فيؤخّر منبّهَه أو يُسقطه. " +
                "وبعضُ الأجهزة تفعل ذلك بكل تطبيقٍ من غير أن تُعلمك. " +
                "ارفع التقييدَ عن «أوراد» ليأتيَك التنبيهُ في وقته.",
            style = MaterialTheme.typography.bodySmall,
            color = c.mute,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "افتح إعدادات البطارية",
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.accent)
                .clickable { Reminders.openBatterySettings(context) }
                .padding(vertical = 11.dp),
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
