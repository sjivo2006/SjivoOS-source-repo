// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import dev.idroid.panel.PanelView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.IosPanelClient
import com.example.data.NativeRuntimeManager
import com.example.data.tr
import com.example.ui.SjivoUiState
import com.example.ui.components.KernelConsoleCard
import com.example.ui.components.SjivoLogoBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KirinAmber
import dev.idroid.panel.DisplayLink
import kotlinx.coroutines.delay
import java.io.File
import java.nio.ByteBuffer

/**
 * Full-screen live display surface for real iOS booted by libikernel.so + libgpuhost.so.
 * Renders zero-copy GPU frames via dev.idroid.panel.DisplayLink (libidroidpanel.so),
 * with automatic software framebuffer (IDFB) fallback over panel.sock and multi-touch input forwarding.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun RealIosDisplayScreen(
    uiState: SjivoUiState,
    onExitSession: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val panelSockPath = uiState.realPanelSocket.ifBlank {
        File(context.filesDir, "sjivoos/panel.sock").absolutePath
    }
    val useGpuLink = uiState.realUseGpuDisplayLink && DisplayLink.LOADED
    val refreshHz = uiState.realRefreshHz.coerceIn(30, 165)

    var panelConnected by remember { mutableStateOf(false) }
    var guestPowerOn by remember { mutableStateOf(true) }
    var guestHz by remember { mutableIntStateOf(refreshHz) }
    var swFrameCount by remember { mutableLongStateOf(0L) }
    var gpuFrameCount by remember { mutableLongStateOf(0L) }
    var layerShown by remember { mutableStateOf(false) }
    var panelW by remember(uiState.realPanelWidth) { mutableIntStateOf(uiState.realPanelWidth.coerceAtLeast(390)) }
    var panelH by remember(uiState.realPanelHeight) { mutableIntStateOf(uiState.realPanelHeight.coerceAtLeast(844)) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var showLogs by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var gpuLogTail by remember { mutableStateOf("") }

    // Intercept Android back button / swipe gesture to prevent accidental exits from iOS
    BackHandler(enabled = true) {
        showExitConfirmDialog = true
    }

    val ownerToken = remember { PanelView(context) }
    val surfaceHolderRef = remember { mutableStateOf<SurfaceHolder?>(null) }
    val surfaceSize = remember { intArrayOf(0, 0) }
    val swBitmapRef = remember { mutableStateOf<Bitmap?>(null) }
    val swLock = remember { Any() }
    val panelRectRef = remember { RectF(0f, 0f, 1f, 1f) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }

    fun computeFitRect(surfW: Int, surfH: Int, imgW: Int, imgH: Int): RectF {
        if (surfW <= 0 || surfH <= 0 || imgW <= 0 || imgH <= 0) {
            return RectF(0f, 0f, surfW.coerceAtLeast(1).toFloat(), surfH.coerceAtLeast(1).toFloat())
        }
        val scale = minOf(surfW.toFloat() / imgW.toFloat(), surfH.toFloat() / imgH.toFloat())
        val dw = imgW * scale
        val dh = imgH * scale
        val left = (surfW - dw) / 2f
        val top = (surfH - dh) / 2f
        return RectF(left, top, left + dw, top + dh)
    }

    fun updateGpuPanelBounds(surfW: Int, surfH: Int, imgW: Int, imgH: Int) {
        val r = computeFitRect(surfW, surfH, imgW, imgH)
        panelRectRef.set(r)
        if (useGpuLink && surfW > 0 && surfH > 0) {
            DisplayLink.panel(
                ownerToken,
                r.left.toInt(),
                r.top.toInt(),
                r.width().toInt().coerceAtLeast(1),
                r.height().toInt().coerceAtLeast(1),
                0,
                guestPowerOn
            )
            DisplayLink.alpha(ownerToken, 1f)
            DisplayLink.frameRate(ownerToken, guestHz.toFloat())
        }
    }

    val panelClient = remember(panelSockPath, useGpuLink) {
        IosPanelClient(
            socketFile = File(panelSockPath),
            useGpuDisplayLink = useGpuLink,
            onConnectionChanged = { connected -> panelConnected = connected },
            onPowerChanged = { on, hz ->
                guestPowerOn = on
                if (hz > 0) guestHz = hz
                if (useGpuLink) {
                    DisplayLink.panel(
                        ownerToken,
                        panelRectRef.left.toInt(),
                        panelRectRef.top.toInt(),
                        panelRectRef.width().toInt().coerceAtLeast(1),
                        panelRectRef.height().toInt().coerceAtLeast(1),
                        0,
                        on
                    )
                }
            },
            onSoftwareFrame = { width, height, rgba ->
                swFrameCount += 1L
                if (width != panelW || height != panelH) {
                    panelW = width
                    panelH = height
                }
                val holder = surfaceHolderRef.value ?: return@IosPanelClient
                synchronized(swLock) {
                    var bmp = swBitmapRef.value
                    if (bmp == null || bmp.width != width || bmp.height != height) {
                        bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        swBitmapRef.value = bmp
                    }
                    bmp.copyPixelsFromBuffer(ByteBuffer.wrap(rgba))
                    val canvas = runCatching { holder.lockCanvas() }.getOrNull()
                    if (canvas != null) {
                        try {
                            canvas.drawColor(AndroidColor.BLACK)
                            val dst = computeFitRect(canvas.width, canvas.height, width, height)
                            panelRectRef.set(dst)
                            canvas.drawBitmap(bmp, Rect(0, 0, width, height), dst, paint)
                        } finally {
                            runCatching { holder.unlockCanvasAndPost(canvas) }
                        }
                    }
                }
            }
        )
    }

    val view = androidx.compose.ui.platform.LocalView.current
    val activity = context as? android.app.Activity
    DisposableEffect(view) {
        view.keepScreenOn = true
        runCatching { activity?.startLockTask() }
        onDispose {
            view.keepScreenOn = false
            runCatching { activity?.stopLockTask() }
        }
    }

    DisposableEffect(Unit) {
        val audio = dev.idroid.panel.AudioLink()
        audio.start(context, File(context.filesDir, "sjivoos/audio.sock"))
        onDispose { audio.stop() }
    }

    DisposableEffect(panelClient) {
        com.example.data.VolumeKeyBridge.handler = { up, down ->
            panelClient?.pressConsumerKey(if (up) 0xE9 else 0xEA, down)
        }
        onDispose { com.example.data.VolumeKeyBridge.handler = null }
    }

    DisposableEffect(panelClient, ownerToken) {
        panelClient.start()
        onDispose {
            panelClient.stop()
            DisplayLink.surface(ownerToken, null, null)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            elapsedSec += 1L
            if (useGpuLink) {
                gpuFrameCount = DisplayLink.frames()
                if (DisplayLink.onScreen(ownerToken)) layerShown = true
            }
            if (!layerShown && swFrameCount == 0L) {
                gpuLogTail = NativeRuntimeManager.readLogTail(context, "gpu-host.log", 700)
            }
        }
    }

    BackHandler {
        when {
            showLogs -> showLogs = false
            showControls -> showControls = false
            else -> showControls = true // Wstecz nie zamyka iOS
        }
    }

    val hasAnyFrame = layerShown || gpuFrameCount > 0L || swFrameCount > 0L

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Real SurfaceView for zero-copy DisplayLink (GPU) and IDFB Bitmap fallback (CPU)
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("real_ios_surface_view"),
            factory = { ctx ->
                dev.idroid.panel.PanelView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            surfaceHolderRef.value = holder
                            if (useGpuLink) {
                                DisplayLink.surface(this@apply, this@apply, holder.surface)
                            }
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            surfaceHolderRef.value = holder
                            surfaceSize[0] = width
                            surfaceSize[1] = height
                            if (useGpuLink) {
                                DisplayLink.surface(this@apply, this@apply, holder.surface)
                                DisplayLink.panel(this@apply, 0, 0, width, height, 0, true)
                                DisplayLink.alpha(this@apply, 1f)
                                DisplayLink.frameRate(this@apply, refreshHz.toFloat())
                                updateGpuPanelBounds(width, height, panelW, panelH)
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            surfaceHolderRef.value = null
                            if (useGpuLink) {
                                DisplayLink.surface(this@apply, this@apply, null)
                            }
                        }
                    })

                    setOnTouchListener { _, event ->
                        val rect = panelRectRef
                        val rw = rect.width().coerceAtLeast(1f)
                        val rh = rect.height().coerceAtLeast(1f)
                        val action = event.actionMasked
                        val nanos = event.eventTime * 1_000_000L

                        when (action) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                                val idx = event.actionIndex
                                val id = event.getPointerId(idx).coerceIn(0, 9)
                                val x = ((event.getX(idx) - rect.left) / rw).coerceIn(0f, 1f)
                                val y = ((event.getY(idx) - rect.top) / rh).coerceIn(0f, 1f)
                                panelClient.sendTouch(nanos, id, IosPanelClient.TOUCH_DOWN, x, y)
                            }
                            MotionEvent.ACTION_MOVE -> {
                                for (i in 0 until event.pointerCount) {
                                    val id = event.getPointerId(i).coerceIn(0, 9)
                                    val x = ((event.getX(i) - rect.left) / rw).coerceIn(0f, 1f)
                                    val y = ((event.getY(i) - rect.top) / rh).coerceIn(0f, 1f)
                                    panelClient.sendTouch(nanos, id, IosPanelClient.TOUCH_MOVE, x, y)
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                                val idx = event.actionIndex
                                val id = event.getPointerId(idx).coerceIn(0, 9)
                                val x = ((event.getX(idx) - rect.left) / rw).coerceIn(0f, 1f)
                                val y = ((event.getY(idx) - rect.top) / rh).coerceIn(0f, 1f)
                                panelClient.sendTouch(nanos, id, IosPanelClient.TOUCH_UP, x, y)
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                for (i in 0 until event.pointerCount) {
                                    val id = event.getPointerId(i).coerceIn(0, 9)
                                    val x = ((event.getX(i) - rect.left) / rw).coerceIn(0f, 1f)
                                    val y = ((event.getY(i) - rect.top) / rh).coerceIn(0f, 1f)
                                    panelClient.sendTouch(nanos, id, IosPanelClient.TOUCH_CANCEL, x, y)
                                }
                            }
                        }
                        true
                    }
                }
            }
        )

        // Real Kernel Boot Overlay (shown ONLY until first real iOS frame arrives!)
        AnimatedVisibility(
            visible = !hasAnyFrame && !showLogs,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE804070D))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SjivoLogoBadge(size = 72.dp)
                    Text(
                        text = tr("Uruchamianie prawdziwego iOS…", "Booting real iOS…"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "${uiState.realDriverLabel} · ${panelW}×${panelH} @ ${guestHz}Hz · ${elapsedSec}s",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ElectricCyan
                        )
                        Text(
                            text = when {
                                panelConnected -> tr(
                                    "Połączono z panel.sock — oczekiwanie na pierwszą klatkę z launchd/SpringBoard…",
                                    "Connected to panel.sock — waiting for first frame from launchd/SpringBoard…"
                                )
                                else -> tr(
                                    "Łączenie z libikernel.so (/sbin/launchd)…",
                                    "Connecting to libikernel.so (/sbin/launchd)…"
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xCC0A101D),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "ikernel.log",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                color = ElectricCyan,
                                fontWeight = FontWeight.Bold
                            )
                            val recent = uiState.logs.filter {
                                it.tag == "IKERNEL" || it.tag == "BOOT-REAL" || it.tag == "RUNTIME" || it.tag == "PERF"
                            }.take(6).reversed()
                            if (recent.isEmpty()) {
                                Text(
                                    text = tr("Brak wyjścia z libikernel.so jeszcze…", "Waiting for libikernel.so output…"),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            } else {
                                recent.forEach { log ->
                                    Text(
                                        text = "[${log.tag}] ${log.message}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = Color(0xFFE2E8F0),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (gpuLogTail.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "gpu-host.log",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = KirinAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = gpuLogTail.takeLast(450),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { showLogs = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1E293B)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Terminal, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(tr("Pełny log", "Full log"), color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { onExitSession() }
                                .testTag("real_ios_abort_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xCCEF4444)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.ExitToApp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(tr("Zakończ", "Stop"), color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Island Overlay at top-center
        if (uiState.settings.dynamicIslandEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .clickable { showControls = !showControls }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (hasAnyFrame) EmeraldOk else KirinAmber)
                    )
                    Text(
                        text = if (hasAnyFrame) "iOS Live · ${guestHz} Hz" else "sjikernel booting…",
                        color = Color.White,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showExitConfirmDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showExitConfirmDialog = false },
                title = { Text(tr("Wyjście z sesji iOS", "Exit iOS session")) },
                text = { Text(tr("Czy na pewno chcesz zamknąć aktywną sesję systemu iOS i powrócić do menu głównego?", "Are you sure you want to stop the active iOS session and return to the main menu?")) },
                confirmButton = {
                    androidx.compose.material3.Button(onClick = {
                        showExitConfirmDialog = false
                        onExitSession()
                    }) { Text(tr("Zakończ sesję", "Stop session")) }
                },
                dismissButton = {
                    androidx.compose.material3.OutlinedButton(onClick = { showExitConfirmDialog = false }) {
                        Text(tr("Kontynuuj iOS", "Continue iOS"))
                    }
                }
            )
        }

        // watchOS Digital Crown & Side Button Controls
        val isWatchOS = uiState.activeProfile?.name?.contains("Watch", ignoreCase = true) == true ||
            uiState.activeProfile?.name?.contains("watchOS", ignoreCase = true) == true
        if (isWatchOS) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp, 60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { panelClient.tapConsumerKey(IosPanelClient.USAGE_HOME) },
                        color = KirinAmber,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Crown",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(34.dp, 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { panelClient.tapConsumerKey(IosPanelClient.USAGE_POWER) },
                        color = Color.DarkGray,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Side",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Compact floating controls pill at top-end (never covers the real iOS screen!)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(10.dp)
        ) {
            if (!showControls) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { showControls = true }
                        .testTag("real_ios_controls_fab"),
                    shape = CircleShape,
                    color = Color(0x99060A14),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = tr("Sterowanie sesją iOS", "iOS session controls"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xE0090D16),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .padding(start = 6.dp, end = 4.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (hasAnyFrame) EmeraldOk else KirinAmber)
                        )
                        Text(
                            text = if (useGpuLink) "GPU:${gpuFrameCount}" else "CPU:${swFrameCount}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = Color.White,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        IconButton(onClick = { panelClient.tapConsumerKey(IosPanelClient.USAGE_HOME) }) {
                            Icon(Icons.Rounded.Home, contentDescription = "Home", tint = Color.White)
                        }
                        IconButton(onClick = { panelClient.tapConsumerKey(IosPanelClient.USAGE_POWER) }) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power", tint = Color.White)
                        }
                        IconButton(onClick = { showLogs = true; showControls = false }) {
                            Icon(Icons.Rounded.Terminal, contentDescription = tr("Logi", "Logs"), tint = ElectricCyan)
                        }
                        IconButton(onClick = onExitSession) {
                            Icon(Icons.Rounded.ExitToApp, contentDescription = tr("Wyjdź", "Exit"), tint = Color(0xFFF87171))
                        }
                        IconButton(onClick = { showControls = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = tr("Ukryj", "Hide"), tint = Color(0xFF94A3B8))
                        }
                    }
                }
            }
        }

        // Full Live Logs Drawer
        AnimatedVisibility(
            visible = showLogs,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE0050811))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Konsola prawdziwego iOS", "Real iOS Console"),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { showLogs = false }) {
                                Icon(Icons.Rounded.Close, contentDescription = tr("Zamknij", "Close"))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KernelConsoleCard(
                                logs = uiState.logs,
                                maxLines = 80,
                                onClear = onClearLogs,
                                showFilters = true
                            )
                        }
                    }
                }
            }
        }
    }
}
