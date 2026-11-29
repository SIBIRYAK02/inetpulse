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
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.State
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SweepGradientShader
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.extension.toast
import com.v2ray.ang.handler.InetPulseDevice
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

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
private val TopButtonSize = 36.dp
private val ConnectButtonSize = 290.dp

/** Streak of light that runs around the small buttons while the VPN is on: long fading tail, bright head. */
private val LightColors = listOf(Color.Transparent, Color.Transparent, NeonCyan.copy(alpha = 0.75f), NeonCore, Color.Transparent)
private val LightStops = listOf(0f, 0.68f, 0.9f, 0.97f, 1f)
private const val LIGHT_LAP_MS = 2_800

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
    val deviceLimit: Boolean = false,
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
            deviceLimit = InetPulseDevice.limitReached(),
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
    // Re-read after a manual refresh too: a refused update (device limit) does not change the groups.
    val info by produceState(SimpleHomeInfo(), groups, selectedGuid, refreshing) {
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
    // One shared lap for all small buttons; read only while drawing, so the screen does not recompose per frame.
    val light: State<Float>? = if (isRunning) {
        rememberInfiniteTransition(label = "buttonLight").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(LIGHT_LAP_MS, easing = LinearEasing)),
            label = "buttonLightLap",
        )
    } else {
        null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasServers) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                RefreshChip(refreshing = refreshing, light = light, onClick = onRefresh)
                PingChip(
                    isRunning = isRunning,
                    status = status,
                    light = light,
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
        if (info.deviceLimit) {
            DeviceLimitBanner { Utils.openUri(context, inetPulseBotLink(botUrl, info.subUrl, subHosts, 'd')) }
            Spacer(Modifier.height(8.dp))
        }
        info.announce?.let { text ->
            AnnounceBanner(text)
            Spacer(Modifier.height(8.dp))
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
            SubscriptionLine(expireMillis = info.expireMillis)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallPillButton(stringResource(R.string.inetpulse_renew), light) { Utils.openUri(context, renewUrl) }
                SmallPillButton(stringResource(R.string.inetpulse_support), light) { Utils.openUri(context, supportUrl) }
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
private fun RefreshChip(refreshing: Boolean, light: State<Float>?, onClick: () -> Unit) {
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
            .runningLight(light, CircleShape)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_refresh_24dp),
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = turn.value },
            )
        }
    }
}

/**
 * The panel refused this phone: every device slot of the pass is taken. The button opens the bot with
 * `?start=d_<subId>`, where the friend can add a device to the pass.
 */
@Composable
private fun DeviceLimitBanner(onAdd: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WarnColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, WarnColor.copy(alpha = 0.35f)),
        modifier = Modifier.widthIn(max = CardMaxWidth),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.inetpulse_device_limit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onAdd) {
                Text(stringResource(R.string.inetpulse_device_add), color = WarnColor)
            }
        }
    }
}

/** The admin's message from the subscription (Announce header): server move, planned works. */
@Composable
private fun AnnounceBanner(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WarnColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, WarnColor.copy(alpha = 0.35f)),
        modifier = Modifier.widthIn(max = CardMaxWidth),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
private fun PingChip(isRunning: Boolean, status: MainStatus, light: State<Float>?, onClick: () -> Unit) {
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
            .runningLight(light, RoundedCornerShape(50))
            .semantics { contentDescription = if (expanded) "$checkLabel: $answerText" else checkLabel },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                if (testing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = neutral, strokeWidth = 2.dp)
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_stopwatch_24dp),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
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
 * Round connect button under a glass dome: a double neon ring with the power sign. Off — dark unlit tubes
 * behind the glass; on — they light up like an LED strip (short flicker, then a soft steady glow) and a
 * light reflection slides across the glass once.
 */
@Composable
private fun NeonConnectButton(isRunning: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(
        if (isRunning) R.string.inetpulse_tap_to_disconnect else R.string.inetpulse_tap_to_connect
    )
    val glow = remember { Animatable(if (isRunning) 1f else 0f) }
    val sweep = remember { Animatable(0f) }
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
    LaunchedEffect(isRunning) {
        sweep.snapTo(0f)
        if (isRunning) {
            delay(220)                                   // right after the tubes flicker on
            sweep.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "neonPress")
    Spacer(
        modifier = Modifier
            .size(ConnectButtonSize)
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
                onDrawBehind { emblem.draw(this, glow.value, sweep.value) }
            }
    )
}

/** Power sign: an open ring with the gap at the top and a bar dropping into it. */
private fun powerPath(c: Offset, u: Float): Path = Path().apply {
    val r = 40f * u
    val cy = c.y + 6f * u
    arcTo(Rect(Offset(c.x, cy), r), startAngleDegrees = -58f, sweepAngleDegrees = 296f, forceMoveTo = true)
    moveTo(c.x, cy - r - 8f * u)
    lineTo(c.x, cy - 4f * u)
}

/** Geometry and paints of the emblem in a 260-unit square, built once per size. */
private class NeonEmblem(private val u: Float, private val c: Offset) {
    private val outerR = 96f * u
    private val innerR = 88f * u
    private val ringW = 5f * u
    private val ring2W = 2.6f * u
    private val iconW = 5.2f * u
    private val icon = powerPath(c, u)
    private val iconNative = icon.asAndroidPath()
    private val gridClip = Path().apply { addOval(Rect(c, innerR)) }
    private val haze = Brush.radialGradient(
        listOf(NeonHaze.copy(alpha = 0.34f), Color.Transparent), center = c, radius = outerR * 1.3f
    )

    // Glass dome over the whole emblem: dark depth at the edge, a soft glare on top, a thin bright rim.
    private val glassR = outerR + 12f * u
    private val glassClip = Path().apply { addOval(Rect(c, glassR)) }
    private val glassDepth = Brush.radialGradient(
        0f to Color.White.copy(alpha = 0.05f),
        0.62f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.32f),
        center = Offset(c.x, c.y - glassR * 0.3f),
        radius = glassR * 1.3f,
    )
    private val glareTop = c.y - glassR * 0.93f
    private val glareBottom = c.y - glassR * 0.2f
    private val glare = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0f)), startY = glareTop, endY = glareBottom
    )
    private val rim = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.03f), Color.White.copy(alpha = 0.14f)),
        startY = c.y - glassR,
        endY = c.y + glassR,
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
        drawPath(icon, color, style = Stroke(width = iconW * widthMul, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    private fun DrawScope.nativeTubes(paint: android.graphics.Paint, color: Color, widthMul: Float) {
        paint.color = color.toArgb()
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            paint.strokeWidth = ringW * widthMul
            nc.drawCircle(c.x, c.y, outerR, paint)
            paint.strokeWidth = ring2W * widthMul
            nc.drawCircle(c.x, c.y, innerR, paint)
            paint.strokeWidth = iconW * widthMul
            nc.drawPath(iconNative, paint)
        }
    }

    fun draw(scope: DrawScope, glow: Float, sweep: Float) {
        scope.drawEmblem(glow, sweep)
    }

    private fun DrawScope.drawEmblem(glow: Float, sweep: Float) {
        val lit = glow > 0.01f
        if (lit) drawCircle(haze, radius = outerR * 1.3f, center = c, alpha = glow)
        drawCircle(glassDepth, radius = glassR, center = c)
        if (lit) {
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
        drawGlass(glow, sweep)
    }

    /** Front surface of the glass: glare, rim, the neon reflected low in the dome, the one-off light sweep. */
    private fun DrawScope.drawGlass(glow: Float, sweep: Float) {
        val glareHalf = glassR * 0.64f
        drawOval(glare, topLeft = Offset(c.x - glareHalf, glareTop), size = Size(glareHalf * 2f, glareBottom - glareTop))
        drawCircle(rim, radius = glassR, center = c, style = Stroke(width = 1.4f * u))
        if (glow > 0.01f) {
            val r = glassR - 5f * u
            drawArc(
                color = NeonCyan.copy(alpha = 0.16f * glow),
                startAngle = 28f,
                sweepAngle = 124f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 2.4f * u, cap = StrokeCap.Round),
            )
        }
        if (sweep > 0f && sweep < 1f) {
            clipPath(glassClip) {
                val travel = glassR * 2.8f
                val x = c.x - travel / 2f + travel * sweep
                val band = glassR * 0.34f
                rotate(degrees = 24f, pivot = c) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.3f),
                            1f to Color.Transparent,
                            startX = x - band,
                            endX = x + band,
                        ),
                        topLeft = Offset(x - band, c.y - glassR * 1.6f),
                        size = Size(band * 2f, glassR * 3.2f),
                    )
                }
            }
        }
    }
}

/** Date skeleton for the subscription line: the year only when the term ends in another year. */
internal fun subscriptionDateSkeleton(expireMillis: Long, nowMillis: Long): String {
    val year = { ms: Long -> Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR) }
    return if (year(expireMillis) == year(nowMillis)) "dMMMM" else "dMMMMy"
}

/** Subscription term in one short line: «Подписка до 1 декабря · осталось 2 дня». */
@Composable
private fun SubscriptionLine(expireMillis: Long) {
    if (expireMillis <= 0L) return
    val context = LocalContext.current
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current).get(0) ?: Locale.getDefault()
    val now = System.currentTimeMillis()
    val leftMillis = expireMillis - now
    val expiredText = stringResource(R.string.inetpulse_sub_expired)
    val errorColor = MaterialTheme.colorScheme.error
    val days = ceil(leftMillis / DAY_MS).toInt()
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, subscriptionDateSkeleton(expireMillis, now))
    val untilText = stringResource(R.string.inetpulse_sub_until, SimpleDateFormat(pattern, locale).format(Date(expireMillis)))
    val leftColor = if (days <= 3) WarnColor else MaterialTheme.colorScheme.onSurfaceVariant
    val text = if (leftMillis <= 0L) {
        buildAnnotatedString { withStyle(SpanStyle(color = errorColor)) { append(expiredText) } }
    } else {
        val left = context.resources.getQuantityString(R.plurals.inetpulse_days_left, days, days)
            .replaceFirstChar { it.lowercase(locale) }
        buildAnnotatedString {
            append(untilText)
            append("  ·  ")
            withStyle(SpanStyle(color = leftColor)) { append(left) }
        }
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.widthIn(max = CardMaxWidth),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

/** Small «Продлить» / «Поддержка» pill; light runs around it while the VPN is on. */
@Composable
private fun SmallPillButton(text: String, light: State<Float>?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .height(38.dp)
            .runningLight(light, RoundedCornerShape(50)),
    ) {
        Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Text(text = text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * While the VPN is on ([light] is the lap 0..1, null when off) a short streak of neon runs around the
 * button's edge. The lap is read only while drawing, so the button is redrawn, not recomposed, per frame.
 */
private fun Modifier.runningLight(light: State<Float>?, shape: Shape): Modifier =
    if (light == null) this else drawWithCache {
        val outline = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val stroke = Stroke(width = 1.6.dp.toPx())
        val center = Offset(size.width / 2f, size.height / 2f)
        val turn = android.graphics.Matrix()
        onDrawWithContent {
            drawContent()
            val shader = SweepGradientShader(center, LightColors, LightStops)
            turn.setRotate(light.value * 360f, center.x, center.y)
            shader.setLocalMatrix(turn)
            drawPath(outline, ShaderBrush(shader), style = stroke)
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
