package com.waqf.awrad.ui.awrad

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waqf.awrad.data.Wird
import com.waqf.awrad.data.ar
import com.waqf.awrad.ui.components.PatternBackground
import com.waqf.awrad.ui.components.ProgressRing
import com.waqf.awrad.ui.theme.AwradTheme
import com.waqf.awrad.ui.theme.family
import com.waqf.awrad.ui.theme.Brand

/** Full-screen tasbeeh counter for one wird: tap anywhere to count. */
@Composable
fun WirdCounterScreen(
    wird: Wird,
    count: Int,
    haptics: Boolean,
    onIncrement: () -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val c = AwradTheme.colors
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.5f), label = "press")
    val done = count >= wird.target
    val motion = AwradTheme.motion
    val scope = rememberCoroutineScope()

    // The same gesture as the reader: the ripple starts where the finger landed, and the ring
    // takes one pulse. See ui/reader/ReaderScreen.kt.
    val ripple = remember { Animatable(1f) }
    var rippleAt by remember { mutableStateOf(Offset.Zero) }
    val pulse = remember { Animatable(0f) }

    PatternBackground(Modifier.fillMaxSize()) {
        if (motion && ripple.value < 1f) {
            val prog = ripple.value
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = c.aura.copy(alpha = c.aura.alpha * (1f - prog)),
                    radius = size.maxDimension * 1.05f * prog,
                    center = rippleAt,
                )
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(wird.id, wird.target, haptics) {
                    detectTapGestures { at ->
                        if (done) return@detectTapGestures
                        if (haptics) {
                            view.performHapticFeedback(
                                if (count + 1 >= wird.target) HapticFeedbackConstants.LONG_PRESS
                                else HapticFeedbackConstants.KEYBOARD_TAP
                            )
                        }
                        if (motion) {
                            rippleAt = at
                            scope.launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(620)) }
                            scope.launch { pulse.snapTo(0f); pulse.animateTo(1f, tween(340)) }
                        }
                        onIncrement()
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = c.gold) }
                Spacer(Modifier.weight(1f))
                IconButton(onUndo, enabled = count > 0) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, "تراجع", tint = c.gold.copy(alpha = if (count > 0) 1f else 0.3f))
                }
                IconButton(onReset, enabled = count > 0) {
                    Icon(Icons.Rounded.Refresh, "إعادة", tint = c.gold.copy(alpha = if (count > 0) 1f else 0.3f))
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    wird.text,
                    fontFamily = AwradTheme.zikrFont.family(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    lineHeight = 50.sp,
                    color = c.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(36.dp))
                // 0→1 once per count: swell a little, then settle.
                val swell = if (!motion || pulse.value >= 1f) 1f
                else 1f + 0.06f * kotlin.math.sin(pulse.value * Math.PI).toFloat()
                ProgressRing(
                    fraction = count.toFloat() / wird.target,
                    modifier = Modifier
                        .size(230.dp)
                        .scale(scale * swell),
                    stroke = 9.dp,
                    color = c.gold,
                ) {
                    Box(
                        Modifier
                            .size(186.dp)
                            .clip(RoundedCornerShape(50))
                            .background(c.card.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (done) "✓" else (wird.target - count).ar(),
                                color = if (done) c.gold else c.ink,
                                fontSize = 60.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                if (done) "تمّ الورد بحمد اللّه" else "من ${wird.target.ar()}",
                                color = c.gold,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
            Text(
                if (done) "تقبّل اللّه منك" else "اضغط في أيّ موضع للعدّ",
                Modifier.padding(bottom = 28.dp),
                color = c.mute,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
