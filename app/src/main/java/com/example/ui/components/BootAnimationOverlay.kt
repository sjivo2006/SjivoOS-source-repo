package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BootStyle
import com.example.data.HostTelemetry
import com.example.data.NativeRuntimeReport
import com.example.data.tr
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import com.example.ui.theme.SapphireBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SjivoBootSplash(
    bootStyle: BootStyle,
    telemetry: HostTelemetry?,
    runtimeReport: NativeRuntimeReport?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (bootStyle == BootStyle.APPLE_CLASSIC) {
        val alphaAnim = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            alphaAnim.animateTo(1f, tween(durationMillis = 1200, easing = FastOutSlowInEasing))
            delay(800L)
            alphaAnim.animateTo(0f, tween(durationMillis = 600))
            onFinished()
        }
        Box(
            modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "",
                    fontSize = 72.sp,
                    color = Color.White,
                    modifier = Modifier.alpha(alphaAnim.value)
                )
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier.widthIn(max = 180.dp).height(3.dp).alpha(alphaAnim.value),
                    color = Color.White,
                    trackColor = Color.DarkGray
                )
            }
        }
        return
    }

    if (bootStyle == BootStyle.CYBERPUNK) {
        val anim = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            anim.animateTo(1f, tween(durationMillis = 1800, easing = LinearEasing))
            onFinished()
        }
        Box(
            modifier.fillMaxSize().background(Color(0xFF020408)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "SJIVO-OS // CYBERNETIC KERNEL",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyan
                )
                Text(
                    text = "XNU SECCOMP HYPERVISOR ACTIVE [${(anim.value * 100).toInt()}%]",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = EmeraldOk
                )
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { anim.value },
                    modifier = Modifier.widthIn(max = 220.dp).height(4.dp),
                    color = ElectricCyan,
                    trackColor = Color(0xFF0F172A)
                )
            }
        }
        return
    }

    if (bootStyle == BootStyle.DYNAMIC_WAVE) {
        val anim = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            anim.animateTo(1f, tween(durationMillis = 1500, easing = FastOutSlowInEasing))
            onFinished()
        }
        Box(
            modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    modifier = Modifier.size((120 + anim.value * 80).dp, 40.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = anim.value))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "SjivoOS",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { anim.value },
                    modifier = Modifier.widthIn(max = 160.dp).height(2.dp),
                    color = ElectricCyan,
                    trackColor = Color.DarkGray
                )
            }
        }
        return
    }

    if (bootStyle == BootStyle.MINIMAL) {
        val bar = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            bar.animateTo(1f, tween(durationMillis = 1600, easing = LinearEasing))
            onFinished()
        }
        androidx.compose.foundation.layout.Box(
            modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { bar.value },
                color = androidx.compose.ui.graphics.Color.White
            )
        }
        return
    }

    val progress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.72f) }
    val contentAlpha = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    var visibleLines by remember { mutableIntStateOf(0) }

    val infinite = rememberInfiniteTransition(label = "sjivo_boot_ring")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val verboseLines = remember(telemetry, runtimeReport) {
        val soc = telemetry?.socLabel ?: "ARM64 Host"
        val abi = telemetry?.primaryAbi ?: "arm64-v8a"
        val ram = if (telemetry != null) "${telemetry.availableRamMb}/${telemetry.totalRamMb} MB" else "probing…"
        val vk = if (telemetry?.vulkanSupported == true) telemetry.vulkanVersionLabel else "pending"
        val bins = if (runtimeReport?.allBinariesPresent == true) "14/14 OK" else "checking"
        val rootfs = if (runtimeReport?.hasPreparedRootfs == true) "/sbin/launchd READY" else "IPSW required"
        listOf(
            "[0.000] sjikernel: SjivoOS v0.2 beta booting…",
            "[0.042] host: $soc · ABI $abi",
            "[0.118] mem: RAM arena probe ($ram free)",
            "[0.204] vgpu: Vulkan $vk pipeline ready",
            "[0.312] runtime: tiann/iDroid libs [$bins]",
            "[0.440] fs: rootfs state -> $rootfs",
            "[0.580] ui: starting Compose shell…"
        )
    }

    LaunchedEffect(bootStyle) {
        val totalMs = if (bootStyle == BootStyle.VERBOSE) 2500 else 2100
        launch {
            contentAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            progress.animateTo(1f, tween(totalMs, easing = FastOutSlowInEasing))
        }
        val stepDelay = (totalMs - 260) / verboseLines.size.coerceAtLeast(1)
        for (i in 1..verboseLines.size) {
            visibleLines = i
            delay(stepDelay.toLong())
        }
        delay(220)
        exitAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0E1B33),
                        Color(0xFF060A13),
                        Color(0xFF020409)
                    ),
                    radius = 1200f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("sjivo_boot_splash")
    ) {
        // Subtle ambient scanline / dot grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 56.dp.toPx()
            val dotColor = ElectricCyan.copy(alpha = 0.055f)
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated Silicon Ring + Logo
            Box(
                modifier = Modifier.size(168.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 8.dp.toPx()
                    val innerRadius = outerRadius - 14.dp.toPx()

                    // Soft radial glow behind logo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ElectricCyan.copy(alpha = 0.24f * glowPulse),
                                SapphireBlue.copy(alpha = 0.09f * glowPulse),
                                Color.Transparent
                            ),
                            center = center,
                            radius = outerRadius * 1.15f
                        ),
                        radius = outerRadius * 1.15f,
                        center = center
                    )

                    // Subtle static track
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Tick marks around perimeter
                    val tickCount = 24
                    for (i in 0 until tickCount) {
                        val angleRad = (i * (360.0 / tickCount) - 90.0) * PI / 180.0
                        val active = i <= (progress.value * tickCount).toInt()
                        val r0 = outerRadius - if (i % 6 == 0) 6.dp.toPx() else 3.dp.toPx()
                        val r1 = outerRadius + 2.dp.toPx()
                        drawLine(
                            color = if (active) ElectricCyan.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f),
                            start = Offset(
                                center.x + (r0 * cos(angleRad)).toFloat(),
                                center.y + (r0 * sin(angleRad)).toFloat()
                            ),
                            end = Offset(
                                center.x + (r1 * cos(angleRad)).toFloat(),
                                center.y + (r1 * sin(angleRad)).toFloat()
                            ),
                            strokeWidth = if (i % 6 == 0) 2.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Rotating cyan & sapphire sweep arcs
                    rotate(degrees = ringRotation, pivot = center) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(Color.Transparent, ElectricCyan, SapphireBlue, Color.Transparent),
                                center = center
                            ),
                            startAngle = 0f,
                            sweepAngle = 210f,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                            size = Size(outerRadius * 2f, outerRadius * 2f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Counter-rotating inner progress arc
                    rotate(degrees = -ringRotation * 0.65f, pivot = center) {
                        drawArc(
                            color = KirinAmber.copy(alpha = 0.55f),
                            startAngle = 40f,
                            sweepAngle = 85f * progress.value.coerceAtLeast(0.15f),
                            useCenter = false,
                            topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                            size = Size(innerRadius * 2f, innerRadius * 2f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }

                Box(modifier = Modifier.scale(logoScale.value)) {
                    SjivoLogoBadge(size = 86.dp)
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "SjivoOS",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "v0.2 beta · ARM64 · by SJIVO",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan.copy(alpha = 0.9f),
                letterSpacing = 0.8.sp
            )

            Spacer(Modifier.height(28.dp))

            // Glowing horizontal progress bar
            Column(
                modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.value.coerceIn(0.02f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(SapphireBlue, ElectricCyan, Color.White)
                                )
                            )
                    )
                }
                Text(
                    text = "${(progress.value * 100).toInt()}%",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }

            // Optional Verbose (-v) kernel boot output
            if (bootStyle == BootStyle.VERBOSE) {
                Spacer(Modifier.height(20.dp))
                Surface(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC04070D),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        verboseLines.take(visibleLines).forEachIndexed { idx, line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = when {
                                    line.contains("READY") || line.contains("OK") -> EmeraldOk
                                    idx == visibleLines - 1 -> ElectricCyan
                                    else -> Color(0xFFCBD5E1)
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Bottom bar: tagline + skip button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tr(
                    "Silnik tiann/iDroid · @sjivo2006.techtok",
                    "tiann/iDroid engine · @sjivo2006.techtok"
                ),
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B),
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onFinished() }
                    .testTag("skip_boot_animation_button"),
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = tr("Pomiń", "Skip"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = tr("Pomiń animację startu", "Skip boot animation"),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
