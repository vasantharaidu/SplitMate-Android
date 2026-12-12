package com.splitmate.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

fun Modifier.panguItemEntrance(index: Int): Modifier = composed {
    val experience = LocalPanguExperience.current
    val spec = experience.motionSpec
    val context = LocalContext.current
    val systemMotionEnabled = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }.getOrDefault(true)
    val motionEnabled = systemMotionEnabled && experience.animationIntensity != PanguAnimationIntensity.SUBTLE &&
        experience.interactionMode != PanguMotionMode.INSTANT_RESPONSE
    val delay = if (motionEnabled) (index.coerceAtLeast(0) * 42).coerceAtMost(360) else 0
    val target = 1f
    val alpha by animateFloatAsState(
        targetValue = target,
        animationSpec = if (!motionEnabled) tween(0) else when (spec) {
            PanguMotionSpec.CRISP_EDITORIAL_SNAP -> tween(120, delayMillis = 0)
            PanguMotionSpec.PULSE_TELEMETRY -> tween(420, delayMillis = delay)
            else -> spring(dampingRatio = 0.78f, stiffness = 420f)
        }, label = "panguItemAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (!motionEnabled) tween(0) else if (spec == PanguMotionSpec.FLUID_SPRING) spring(dampingRatio = if (experience.animationIntensity == PanguAnimationIntensity.EXPRESSIVE) 0.55f else 0.72f, stiffness = 360f) else tween(120),
        label = "panguItemScale"
    )
    val slide = when (spec) {
        PanguMotionSpec.KINETIC_SWIPE_FLOW -> 28f
        PanguMotionSpec.FLUID_SPRING -> 18f
        PanguMotionSpec.PULSE_TELEMETRY -> 8f
        PanguMotionSpec.CRISP_EDITORIAL_SNAP -> 0f
    }
    graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale; translationX = if (spec == PanguMotionSpec.KINETIC_SWIPE_FLOW) slide * (1f - alpha) else 0f; translationY = if (spec != PanguMotionSpec.KINETIC_SWIPE_FLOW) slide * (1f - alpha) else 0f }
}

@Composable
fun PanguAnimatedCurrency(amountPaise: Long, modifier: Modifier = Modifier) {
    val spec = LocalPanguExperience.current.motionSpec
    val rupees = BigDecimal.valueOf(amountPaise).divide(BigDecimal(100)).setScale(2, RoundingMode.HALF_UP)
    val formatted = rememberPanguCurrency(rupees)
    AnimatedContent(
        targetState = formatted,
        transitionSpec = {
            val duration = if (spec == PanguMotionSpec.CRISP_EDITORIAL_SNAP) 120 else 260
            (fadeIn(tween(duration)) + scaleIn(initialScale = if (spec == PanguMotionSpec.FLUID_SPRING) .94f else 1f, animationSpec = tween(duration)))
                .togetherWith(fadeOut(tween(duration)))
        },
        label = "panguCurrency",
        modifier = modifier
    ) { value ->
        Text(value, style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun rememberPanguCurrency(value: BigDecimal): String {
    val formatter = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    return formatter.format(value)
}

@Composable
fun PanguExperienceTransition(content: @Composable () -> Unit) {
    val experience = LocalPanguExperience.current
    val key = "${experience.layoutStyle.name}:${experience.navChrome.name}:${experience.typography.hashCode()}"
    AnimatedContent(
        targetState = key,
        transitionSpec = {
            fadeIn(tween(220)) togetherWith fadeOut(tween(160))
        },
        label = "panguExperienceTransition"
    ) { content() }
}
