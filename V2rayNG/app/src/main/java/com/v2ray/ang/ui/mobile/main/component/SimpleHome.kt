package com.v2ray.ang.ui.mobile.main.component

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.extension.toast
import com.v2ray.ang.handler.InetPulseEmbeddedPass
import com.v2ray.ang.handler.InetPulseUpdater
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.UpdateCheckerManager
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/*
 * InetPulse: простой главный экран для друзей — большая кнопка «Подключить», срок подписки,
 * «Продлить» и «Поддержка». Полный экран v2rayNG остаётся по кнопке «Все серверы и настройки».
 */

// Neon colours taken from the app icon: lit tube, its hot core, the unlit tube and the violet haze.
private val NeonCyan = Color(0xFF6BF7F2)
private val NeonCore = Color(0xFFE8FFFE)
private val NeonUnlit = Color(0xFF1A2A3A)
private val NeonHaze = Color(0xFF5B3FD6)
private val WarnColor = Color(0xFFFFB547)
private const val DAY_MS = 86_400_000.0
private val CardMaxWidth = 420.dp
private const val UPDATE_RECHECK_MS = 6 * 60 * 60 * 1000L
private val TopButtonSize = 40.dp

/**
 * Bot link that tells the bot which pass this is: `?start=r_<subId>` (renew) or `h_<subId>` (support).
 * A friend who joined by an invite in the browser has no Telegram bound yet — the bot binds it by the
 * pass instead of greeting them as a newcomer. Falls back to the plain bot link.
 */
internal fun inetPulseBotLink(botUrl: String, subUrl: String?, hosts: String, action: Char): String {
    val sub = subUrl?.trim().orEmpty()
    if (!isOurSubscriptionLink(sub, hosts)) return botUrl
    val subId = sub.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
    if (!Regex("[A-Za-z0-9_-]{4,60}").matches(subId)) return botUrl
    return "$botUrl?start=${action}_$subId"
}

/** A subscription link of our service (hosts from R.string.inetpulse_sub_hosts) — safe to import silently. */
internal fun isOurSubscriptionLink(text: String, hosts: String): Boolean {
    val uri = runCatching { java.net.URI(text) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    if (uri.scheme != "https" || uri.path.isNullOrBlank() || uri.path == "/") return false
    return hosts.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        .any { host == it || host.endsWith(".$it") }
}

/** Last «is there a newer InetPulse» answer, kept for the process so the screen does not ask GitHub on every visit. */
private object InetPulseUpdateCache {
    @Volatile var checkedAt = 0L
    @Volatile var result: CheckUpdateResult? = null
}

private suspend fun findAppUpdate(): CheckUpdateResult? {
    val now = System.currentTimeMillis()
    if (now - InetPulseUpdateCache.checkedAt < UPDATE_RECHECK_MS) return InetPulseUpdateCache.result
    val result = try {
        UpdateCheckerManager.checkForUpdate(false).takeIf { it.hasUpdate && !it.downloadUrl.isNullOrBlank() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: Exception) {
        null   // no network or GitHub unreachable: just no banner
    }
    InetPulseUpdateCache.checkedAt = now
    InetPulseUpdateCache.result = result
    return result
}

/** What the simple screen shows; read from MMKV off the main thread. */
internal data class SimpleHomeInfo(
    val loaded: Boolean = false,
    val firstGuid: String? = null,
    val selectedValid: Boolean = false,
    val expireMillis: Long = 0L,
    val supportUrl: String? = null,
    val subUrl: String? = null,
    val announce: String? = null,
)

private suspend fun loadSimpleHomeInfo(groups: List<GroupMapItem>, selectedGuid: String?): SimpleHomeInfo =
    withContext(Dispatchers.IO) {
        var firstGuid: String? = null
        var selectedGroupId: String? = null
        for (group in groups) {
            val servers = MmkvManager.decodeServerList(group.id)
            if (firstGuid == null && servers.isNotEmpty()) firstGuid = servers.first()
            if (selectedGuid != null && selectedGroupId == null && servers.contains(selectedGuid)) {
                selectedGroupId = group.id
            }
        }
        val subscription = selectedGroupId?.let { MmkvManager.decodeSubscription(it) }
            ?: groups.firstNotNullOfOrNull { MmkvManager.decodeSubscription(it.id)?.takeIf { s -> s.url.isNotBlank() } }
        val usage = subscription?.usageInfo
            ?: groups.firstNotNullOfOrNull { MmkvManager.decodeSubscription(it.id)?.usageInfo }
        SimpleHomeInfo(
            loaded = true,
            firstGuid = firstGuid,
            selectedValid = selectedGroupId != null,
            expireMillis = (usage?.expire ?: 0L) * 1000L,
            supportUrl = usage?.supportUrl,
            subUrl = subscription?.url,
            announce = usage?.announce?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

@Composable
fun SimpleHome(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    isRunning: Boolean,
    status: MainStatus,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onAction: (MainAction) -> Unit,
    onShowAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val info by produceState(SimpleHomeInfo(), groups, selectedGuid) {
        value = loadSimpleHomeInfo(groups, selectedGuid)
    }
    // Fresh install or a new subscription: choose the first server so «Подключить» works at once,
    // and right after the very first pass was added (invite, deep link, clipboard) — connect by itself.
    LaunchedEffect(info) {
        val first = info.firstGuid
        if (info.loaded && !info.selectedValid && first != null) {
            onAction(MainAction.SelectServer(first))
        }
        if (info.loaded && first != null &&
            MmkvManager.decodeSettingsBool(AppConfig.PREF_INETPULSE_AUTOCONNECT, false)
        ) {
            MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_AUTOCONNECT, false)
            if (!isRunning) onAction(MainAction.ToggleService)
        }
    }
    // No pass yet: first take the one the bot wrote into this APK (personal download), otherwise the link
    // the invite page copied to the clipboard (Android lets an app read it only while its window has focus).
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val subHosts = stringResource(R.string.inetpulse_sub_hosts)
    var embeddedChecked by rememberSaveable { mutableStateOf(false) }
    var clipboardChecked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(info.loaded, info.firstGuid) {
        if (!info.loaded || info.firstGuid != null || embeddedChecked) return@LaunchedEffect
        val pass = withContext(Dispatchers.IO) { InetPulseEmbeddedPass.read(context) }
        embeddedChecked = true
        if (pass != null && isOurSubscriptionLink(pass, subHosts) &&
            MmkvManager.decodeSettingsString(AppConfig.PREF_INETPULSE_EMBEDDED_PASS) != pass
        ) {
            MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_EMBEDDED_PASS, pass)
            clipboardChecked = true
            onAction(MainAction.ImportBatchConfig(pass))
        }
    }
    LaunchedEffect(info.loaded, info.firstGuid, windowFocused, embeddedChecked) {
        if (!info.loaded || info.firstGuid != null || !embeddedChecked || clipboardChecked || !windowFocused) {
            return@LaunchedEffect
        }
        clipboardChecked = true
        val text = Utils.getClipboard(context).trim()
        if (isOurSubscriptionLink(text, subHosts)) {
            onAction(MainAction.ImportBatchConfig(text))
        }
    }
    val update by produceState<CheckUpdateResult?>(InetPulseUpdateCache.result) { value = findAppUpdate() }
    val botUrl = stringResource(R.string.inetpulse_bot_url)
    val renewUrl = inetPulseBotLink(botUrl, info.subUrl, subHosts, 'r')
    // Support-Url from the subscription is our bot too — send the pass along so the bot knows who writes.
    val supportUrl = info.supportUrl?.takeUnless { it.trimEnd('/').equals(botUrl, ignoreCase = true) }
        ?: inetPulseBotLink(botUrl, info.subUrl, subHosts, 'h')
    val hasServers = info.firstGuid != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasServers) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                RefreshChip(refreshing = refreshing, onClick = onRefresh)
                PingChip(
                    isRunning = isRunning,
                    status = status,
                    onClick = {
                        if (isRunning) onAction(MainAction.TestCurrentServer)
                        else context.toast(R.string.inetpulse_ping_connect_first)
                    },
                )
            }
        }
        update?.let { found ->
            UpdateBanner(version = found.latestVersion.orEmpty(), githubUrl = found.downloadUrl)
            Spacer(Modifier.height(12.dp))
        }
        info.announce?.let { text ->
            AnnounceBanner(text)
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isRunning) R.string.inetpulse_status_connected else R.string.inetpulse_status_disconnected
            ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(12.dp))
        NeonConnectButton(
            isRunning = isRunning,
            enabled = hasServers,
            onClick = { onAction(MainAction.ToggleService) },
        )
        if (hasServers) {
            Text(
                text = stringResource(
                    if (isRunning) R.string.inetpulse_tap_to_disconnect else R.string.inetpulse_tap_to_connect
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        if (!info.loaded) {
            // Wait for the first read so the «add subscription» card does not flash on start.
        } else if (hasServers) {
            SubscriptionCard(expireMillis = info.expireMillis)
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = CardMaxWidth)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = { Utils.openUri(context, renewUrl) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.inetpulse_renew))
                }
                OutlinedButton(onClick = { Utils.openUri(context, supportUrl) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.inetpulse_support))
                }
            }
        } else {
            NoSubscriptionCard(
                onPaste = { onAction(MainAction.ImportClipboard) },
                onOpenBot = { Utils.openUri(context, botUrl) },
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onShowAdvanced) {
            Text(stringResource(R.string.inetpulse_advanced))
        }
    }
}

/**
 * Round «Обновить» button next to the ping button: downloads the subscription now (new server after a
 * move, new expiry after a payment); the arrow turns while it works. A changed server restarts a running
 * tunnel by itself (InetPulseNotices).
 */
@Composable
private fun RefreshChip(refreshing: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.inetpulse_refresh)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val turn = remember { Animatable(0f) }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            while (true) turn.animateTo(turn.value + 360f, tween(900, easing = LinearEasing))
        } else if (turn.value % 360f != 0f) {
            turn.animateTo(ceil(turn.value / 360f) * 360f, tween(300))
            turn.snapTo(0f)
        }
    }
    Surface(
        onClick = onClick,
        enabled = !refreshing,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
        modifier = Modifier
            .size(TopButtonSize)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh_24dp),
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = turn.value },
            )
        }
    }
}

/** The admin's message from the subscription (Announce header): server move, planned works. */
@Composable
private fun AnnounceBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WarnColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, WarnColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .widthIn(max = CardMaxWidth)
            .fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** How long the ping button stays open with the answer before folding back into a round button. */
internal const val PING_SHOW_MS = 5_000L

/** No answer from the check this long after the tap — stop the spinner instead of turning forever. */
private const val PING_WAIT_MS = 20_000L

/**
 * Answer the ping button should open with: the first connection test that arrived after the tap
 * ([tapStatus] is the status at the moment of the tap, so a result left from an earlier check never
 * opens it again — a new check is always a new [MainStatus.ConnectionTest] object), only while connected.
 */
internal fun pingResultToShow(tapStatus: MainStatus?, isRunning: Boolean, status: MainStatus): ConnectionTestResult? =
    if (tapStatus != null && isRunning && status !== tapStatus) (status as? MainStatus.ConnectionTest)?.result else null

/**
 * Round ping button in the top corner: a tap measures the delay through the tunnel (same check as the
 * status bar of the full screen), the button opens with «120 мс» or «нет ответа» for [PING_SHOW_MS]
 * and folds back into the round stopwatch button.
 */
@Composable
private fun PingChip(isRunning: Boolean, status: MainStatus, onClick: () -> Unit) {
    var tapStatus by remember { mutableStateOf<MainStatus?>(null) }
    var shown by remember { mutableStateOf<ConnectionTestResult?>(null) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(tapStatus, isRunning, status) {
        if (!isRunning) {
            tapStatus = null
            expanded = false
            return@LaunchedEffect
        }
        pingResultToShow(tapStatus, isRunning, status)?.let {
            shown = it
            expanded = true
            tapStatus = null
        }
    }
    LaunchedEffect(tapStatus) {
        if (tapStatus != null) {
            delay(PING_WAIT_MS)
            tapStatus = null
        }
    }
    LaunchedEffect(expanded, shown) {
        if (expanded) {
            delay(PING_SHOW_MS)
            expanded = false
        }
    }
    val testing = tapStatus != null
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val answer = shown
    val answerTint = when {
        answer == null -> neutral
        answer.delayMillis < 0 -> MaterialTheme.colorScheme.error
        answer.delayMillis < 400 -> NeonCyan
        else -> WarnColor
    }
    val answerText = when {
        answer == null -> ""
        answer.delayMillis >= 0 -> stringResource(R.string.inetpulse_ping_ms, answer.delayMillis)
        else -> stringResource(R.string.inetpulse_ping_fail)
    }
    val tint = if (expanded) answerTint else neutral
    val checkLabel = stringResource(R.string.inetpulse_ping_check)
    Surface(
        onClick = {
            if (isRunning) {
                expanded = false
                tapStatus = status
            }
            onClick()
        },
        enabled = !testing,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
        modifier = Modifier
            .height(TopButtonSize)
            .widthIn(min = TopButtonSize)
            .semantics { contentDescription = if (expanded) "$checkLabel: $answerText" else checkLabel },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (testing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = neutral, strokeWidth = 2.dp)
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_stopwatch_24dp),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Text(
                    text = answerText,
                    style = MaterialTheme.typography.labelLarge,
                    color = answerTint,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp, end = 2.dp),
                )
            }
        }
    }
}

/**
 * Round connect button drawn like the app icon: a double ring with a star. Off — dark unlit tubes;
 * on — they light up like an LED strip (short flicker, then a soft steady glow).
 */
@Composable
private fun NeonConnectButton(isRunning: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(
        if (isRunning) R.string.inetpulse_tap_to_disconnect else R.string.inetpulse_tap_to_connect
    )
    val glow = remember { Animatable(if (isRunning) 1f else 0f) }
    LaunchedEffect(isRunning) {
        if (isRunning) {
            glow.animateTo(1f, keyframes {
                durationMillis = 620
                0f at 0
                0.75f at 60
                0.12f at 130
                0.9f at 220
                0.3f at 300
                1f at 440
            })
            while (true) {
                glow.animateTo(0.82f, tween(1700, easing = FastOutSlowInEasing))
                glow.animateTo(1f, tween(1700, easing = FastOutSlowInEasing))
            }
        } else {
            glow.animateTo(0f, tween(260))
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "neonPress")
    Spacer(
        modifier = Modifier
            .size(260.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .semantics { contentDescription = label }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClickLabel = label,
                role = Role.Button,
                onClick = onClick,
            )
            .drawWithCache {
                val emblem = NeonEmblem(size.minDimension / 260f, Offset(size.width / 2f, size.height / 2f))
                onDrawBehind { emblem.draw(this, glow.value) }
            }
    )
}

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Geometry and paints of the emblem in a 260-unit square, built once per size. */
private class NeonEmblem(private val u: Float, private val c: Offset) {
    private val outerR = 96f * u
    private val innerR = 88f * u
    private val ringW = 5f * u
    private val ring2W = 2.6f * u
    private val starW = 4.6f * u
    private val star = starPath(c.x, c.y + 4f * u, 50f * u, 20f * u)
    private val starNative = star.asAndroidPath()
    private val gridClip = Path().apply { addOval(Rect(c, innerR)) }
    private val haze = Brush.radialGradient(
        listOf(NeonHaze.copy(alpha = 0.34f), Color.Transparent), center = c, radius = outerR * 1.3f
    )
    // BlurMaskFilter draws on hardware-accelerated canvases only from Android 9 (API 28); below it
    // the glow falls back to wide translucent strokes. Remove the fallback when minSdk reaches 28.
    private val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
    private val wideGlow = glowPaint(24f * u)
    private val nearGlow = glowPaint(8f * u)

    private fun glowPaint(radius: Float) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
        if (blurSupported) maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
    }

    private fun DrawScope.tubes(color: Color, widthMul: Float) {
        drawCircle(color, radius = outerR, center = c, style = Stroke(width = ringW * widthMul))
        drawCircle(color, radius = innerR, center = c, style = Stroke(width = ring2W * widthMul))
        drawPath(star, color, style = Stroke(width = starW * widthMul, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    private fun DrawScope.nativeTubes(paint: android.graphics.Paint, color: Color, widthMul: Float) {
        paint.color = color.toArgb()
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            paint.strokeWidth = ringW * widthMul
            nc.drawCircle(c.x, c.y, outerR, paint)
            paint.strokeWidth = ring2W * widthMul
            nc.drawCircle(c.x, c.y, innerR, paint)
            paint.strokeWidth = starW * widthMul
            nc.drawPath(starNative, paint)
        }
    }

    fun draw(scope: DrawScope, glow: Float) {
        scope.drawEmblem(glow)
    }

    private fun DrawScope.drawEmblem(glow: Float) {
        val lit = glow > 0.01f
        if (lit) {
            drawCircle(haze, radius = outerR * 1.3f, center = c, alpha = glow)
            clipPath(gridClip) {
                val step = 16f * u
                val line = NeonCyan.copy(alpha = 0.07f * glow)
                var x = c.x - innerR
                while (x <= c.x + innerR) {
                    drawLine(line, Offset(x, c.y - innerR), Offset(x, c.y + innerR), u)
                    x += step
                }
                var y = c.y - innerR
                while (y <= c.y + innerR) {
                    drawLine(line, Offset(c.x - innerR, y), Offset(c.x + innerR, y), u)
                    y += step
                }
            }
        }
        // unlit tubes are always there, a couple of tones lighter than the background
        tubes(NeonUnlit, 1f)
        if (lit) {
            if (blurSupported) {
                nativeTubes(wideGlow, NeonCyan.copy(alpha = 0.55f * glow), 2f)
                nativeTubes(nearGlow, NeonCyan.copy(alpha = 0.85f * glow), 1.4f)
            } else {
                tubes(NeonCyan.copy(alpha = 0.06f * glow), 6f)
                tubes(NeonCyan.copy(alpha = 0.14f * glow), 3.5f)
                tubes(NeonCyan.copy(alpha = 0.3f * glow), 1.8f)
            }
            tubes(NeonCyan.copy(alpha = glow), 1f)
            tubes(NeonCore.copy(alpha = 0.8f * glow), 0.35f)
        }
    }
}

@Composable
private fun SubscriptionCard(expireMillis: Long) {
    if (expireMillis <= 0L) return
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current).get(0) ?: Locale.getDefault()
    val leftMillis = expireMillis - System.currentTimeMillis()
    val days = ceil(leftMillis / DAY_MS).toInt()
    val date = DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(expireMillis))
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .widthIn(max = CardMaxWidth)
            .fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (leftMillis <= 0L) {
                Text(
                    text = stringResource(R.string.inetpulse_sub_expired),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Text(
                    text = stringResource(R.string.inetpulse_sub_until, date),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = context.resources.getQuantityString(R.plurals.inetpulse_days_left, days, days),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (days <= 3) WarnColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/**
 * «Вышла новая версия»: «Обновить» downloads the APK inside the app with a progress bar and opens the
 * system installer by itself. If the download fails — «Ещё раз» or the old way through the browser.
 */
@Composable
private fun UpdateBanner(version: String, githubUrl: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val serverApkUrl = stringResource(R.string.inetpulse_apk_url)
    var progress by remember { mutableStateOf<Int?>(null) }     // null — idle, -1 — size unknown, 0..100
    var apk by remember { mutableStateOf<java.io.File?>(null) }
    var failed by remember { mutableStateOf(false) }

    fun openInBrowser() {
        githubUrl?.let { Utils.openUri(context, it) }
    }

    fun install(file: java.io.File) {
        try {
            InetPulseUpdater.install(context, file)
        } catch (e: Exception) {
            LogUtil.w(AppConfig.TAG, "InetPulse update: installer did not open", e)
            openInBrowser()
        }
    }

    fun start() {
        apk?.takeIf { it.exists() }?.let { install(it); return }
        if (progress != null) return
        failed = false
        progress = 0
        scope.launch {
            try {
                val file = InetPulseUpdater.download(context, InetPulseUpdater.sources(serverApkUrl, githubUrl)) {
                    progress = it
                }
                apk = file
                progress = null
                install(file)
            } catch (cancelled: CancellationException) {
                progress = null
                throw cancelled
            } catch (e: Exception) {
                progress = null
                failed = true
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .widthIn(max = CardMaxWidth)
            .fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val p = progress
                Text(
                    text = when {
                        p != null && p >= 0 -> stringResource(R.string.inetpulse_update_downloading, p)
                        p != null -> stringResource(R.string.inetpulse_update_downloading_nosize)
                        failed -> stringResource(R.string.inetpulse_update_failed)
                        else -> stringResource(R.string.inetpulse_update_title, version)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                )
                if (p == null) {
                    TextButton(onClick = { start() }) {
                        Text(
                            stringResource(
                                when {
                                    apk != null -> R.string.inetpulse_update_install
                                    failed -> R.string.inetpulse_update_retry
                                    else -> R.string.inetpulse_update_button
                                }
                            )
                        )
                    }
                }
            }
            progress?.let { p ->
                if (p >= 0) {
                    LinearProgressIndicator(
                        progress = { p / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, bottom = 4.dp),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, bottom = 4.dp),
                    )
                }
            }
            if (failed && githubUrl != null) {
                TextButton(onClick = { openInBrowser() }) {
                    Text(stringResource(R.string.inetpulse_update_browser))
                }
            }
        }
    }
}

@Composable
private fun NoSubscriptionCard(onPaste: () -> Unit, onOpenBot: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .widthIn(max = CardMaxWidth)
            .fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.inetpulse_no_sub_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.inetpulse_no_sub_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onPaste, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.inetpulse_paste_link))
            }
            OutlinedButton(
                onClick = onOpenBot,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.inetpulse_open_bot))
            }
        }
    }
}
