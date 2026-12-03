package com.waqf.awrad.ui.reader

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waqf.awrad.data.Category
import com.waqf.awrad.data.Settings
import com.waqf.awrad.data.ar
import com.waqf.awrad.ui.components.PatternBackground
import com.waqf.awrad.ui.theme.AwradTheme
import com.waqf.awrad.ui.theme.uiFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The reader.
 *
 * Counting is not a small button any more: a tap anywhere on the page counts one, and the ripple
 * starts **at the finger**, so the page answers where it was touched. When the count completes the
 * zikr breathes out upward and the next one breathes in, after a pause long enough to be noticed
 * (see [ADVANCE_MS]) and short enough not to feel like waiting.
 */
private const val ADVANCE_MS = 420L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(
    category: Category,
    startIndex: Int,
    settings: Settings,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onBack: () -> Unit,
) {
    val items = category.items
    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    ) { items.size }
    val counts = remember(category.id) { mutableStateMapOf<Int, Int>() }
    val expanded = remember(category.id) { mutableStateMapOf<Int, Boolean>() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val c = AwradTheme.colors
    val motion = AwradTheme.motion

    // The ripple: one at a time is enough, and a second tap restarts it from the new finger.
    val ripple = remember { Animatable(1f) }
    var rippleAt by remember { mutableStateOf(Offset.Zero) }
    // A single pulse of the ring, and the flash that marks a completed count.
    val pulse = remember { Animatable(0f) }
    var completedAt by remember { mutableStateOf(-1) }

    fun buzz(long: Boolean) {
        if (!settings.haptics) return
        view.performHapticFeedback(
            if (long) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
        )
    }

    /** One count on [page], wherever the finger landed. Returns silently when already complete. */
    fun count(page: Int, at: Offset) {
        val item = items.getOrNull(page) ?: return
        // A verse the book cites as evidence is not counted: it is not asked to be said.
        if (item.isQuote) return
        val target = item.count.coerceAtLeast(1)
        val done = counts[page] ?: 0
        if (done >= target) return
        val now = done + 1
        counts[page] = now
        buzz(now >= target)
        if (motion) {
            rippleAt = at
            scope.launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(620)) }
            scope.launch { pulse.snapTo(0f); pulse.animateTo(1f, tween(340)) }
        }
        if (now >= target) {
            completedAt = page
            if (settings.autoAdvance && page < items.lastIndex) {
                scope.launch {
                    delay(ADVANCE_MS)
                    pager.animateScrollToPage(page + 1)
                }
            }
        }
    }

    LaunchedEffect(pager.currentPage) { if (completedAt != pager.currentPage) completedAt = -1 }

    PatternBackground(Modifier.fillMaxSize()) {
        // The ripple sits under the text and over the ground, so it never dims what is read.
        if (motion && ripple.value < 1f) {
            val p = ripple.value
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = c.aura.copy(alpha = c.aura.alpha * (1f - p)),
                    radius = size.maxDimension * 1.05f * p,
                    center = rippleAt,
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                // The whole page counts. The pager still gets the drag, because a tap gesture
                // does not consume one, and the zikr text keeps its own vertical scroll.
                .then(
                    if (settings.tapAnywhere) Modifier.pointerInput(items.size, settings.haptics) {
                        detectTapGestures(
                            onTap = { count(pager.currentPage, it) },
                            onLongPress = { counts[pager.currentPage] = 0; buzz(true) },
                        )
                    } else Modifier
                )
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderButton(onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = c.gold)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        category.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = uiFamily(category.title),
                        color = c.gold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (items.isNotEmpty()) {
                        Text(
                            "${(pager.currentPage + 1).ar()} من ${items.size.ar()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mute,
                        )
                    }
                }
                val current = items.getOrNull(pager.currentPage)
                val fav = current != null && current.id in favorites
                HeaderButton({ current?.let { onToggleFavorite(it.id) } }) {
                    Icon(
                        if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "المفضلة",
                        tint = if (fav) c.gold else c.mute,
                    )
                }
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد عناصر هنا بعد", color = c.mute, style = MaterialTheme.typography.titleMedium)
                }
                return@Column
            }

            PageIndicator(items.size, pager.currentPage)

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
            ) { page ->
                // The exhale: the finished zikr lifts and fades while the next page slides in.
                val finished = motion && completedAt == page
                val lift by animateFloatAsState(if (finished) 1f else 0f, tween(ADVANCE_MS.toInt()), label = "lift")
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(Modifier.scale(1f - 0.015f * lift)) {
                        ZikrCard(
                            item = items[page],
                            fontScale = settings.fontScale,
                            expanded = expanded[page] == true,
                            onToggleDetails = { expanded[page] = expanded[page] != true },
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        IconButton({ clipboard.setText(AnnotatedString(items[page].displayText)) }) {
                            Icon(Icons.Rounded.ContentCopy, "نسخ", tint = c.mute)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            val page = pager.currentPage
            val item = items[page]
            val target = item.count.coerceAtLeast(1)
            val done = (counts[page] ?: 0).coerceAtMost(target)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (item.isQuote) {
                    // No ring at all: a counter here would invite the reader to recite it.
                    Text(
                        "آيةٌ ساقها الكتابُ استدلالًا · اسحب للتالي",
                        color = c.mute,
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CounterRing(
                        done = done,
                        target = target,
                        showTarget = item.count > 0,
                        pulse = if (motion) pulse.value else 1f,
                        onTap = { at -> count(page, at) },
                        onReset = { counts[page] = 0 },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            done >= target && page < items.lastIndex -> "تَمَّ — والتالي يأتي"
                            done >= target -> "تَمَّ بحمد اللّه"
                            settings.tapAnywhere -> "اضغط في أيّ موضع · واسحب للتنقّل"
                            else -> "اضغط الحلقة · واسحب للتنقّل"
                        },
                        color = if (done >= target) c.gold else c.mute,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = AwradTheme.colors
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.card.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun PageIndicator(total: Int, current: Int) {
    val c = AwradTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (total <= 24) {
            repeat(total) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            when {
                                i == current -> c.gold
                                i < current -> c.accent
                                else -> c.track
                            }
                        )
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(c.track)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((current + 1f) / total)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c.gold)
                )
            }
        }
    }
}

/**
 * The counter. It still takes a tap of its own — some readers aim for it — and it reports where
 * it was touched so the ripple starts there like any other tap. [pulse] runs 0→1 once per count:
 * the ring swells a little and a halo widens and fades around it.
 */
@Composable
private fun CounterRing(
    done: Int,
    target: Int,
    showTarget: Boolean,
    pulse: Float,
    onTap: (Offset) -> Unit,
    onReset: () -> Unit,
) {
    val c = AwradTheme.colors
    val complete = done >= target
    val fraction by animateFloatAsState(done.toFloat() / target, tween(340), label = "arc")
    // 0→1: swell to 1.08 at a third of the way, then settle.
    val swell = if (pulse >= 1f) 1f else 1f + 0.08f * kotlin.math.sin(pulse * Math.PI).toFloat()
    val halo = if (pulse >= 1f) 0f else (1f - pulse)

    Box(
        Modifier
            .size(132.dp)
            .pointerInput(target) {
                detectTapGestures(
                    onTap = { onTap(it) },
                    onLongPress = { onReset() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().scale(swell)) {
            val stroke = 5.dp.toPx()
            val r = (size.minDimension - stroke) / 2f
            val centre = Offset(size.width / 2f, size.height / 2f)
            if (halo > 0f) {
                drawCircle(
                    color = c.gold.copy(alpha = 0.45f * halo),
                    radius = r + stroke + (14.dp.toPx() * (1f - halo)),
                    center = centre,
                    style = Stroke(1.5.dp.toPx()),
                )
            }
            drawCircle(c.track, r, centre, style = Stroke(stroke))
            if (fraction > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(c.accent, c.gold, c.accent)),
                    startAngle = -90f,
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (complete) "✓" else (target - done).ar(),
                color = if (complete) c.gold else c.ink,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                when {
                    complete -> "اكتمل"
                    showTarget -> "من ${target.ar()}"
                    else -> "مرّة"
                },
                color = c.mute,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
