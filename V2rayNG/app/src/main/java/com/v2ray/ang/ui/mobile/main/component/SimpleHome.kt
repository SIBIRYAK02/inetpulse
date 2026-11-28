package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import com.v2ray.ang.R
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

/*
 * InetPulse: простой главный экран для друзей — большая кнопка «Подключить», срок подписки,
 * «Продлить» и «Поддержка». Полный экран v2rayNG остаётся по кнопке «Все серверы и настройки».
 */

private val PulseGradient = Brush.linearGradient(
    listOf(Color(0xFF1DB4F0), Color(0xFF3A68F5), Color(0xFF8D2FF2))
)
private val WarnColor = Color(0xFFFFB547)
private const val DAY_MS = 86_400_000.0
private val CardMaxWidth = 420.dp

/** What the simple screen shows; read from MMKV off the main thread. */
internal data class SimpleHomeInfo(
    val loaded: Boolean = false,
    val firstGuid: String? = null,
    val selectedValid: Boolean = false,
    val serverName: String? = null,
    val expireMillis: Long = 0L,
    val supportUrl: String? = null,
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
        val serverName = if (selectedGroupId != null && selectedGuid != null) {
            MmkvManager.decodeServerConfig(selectedGuid)?.remarks
        } else null
        val usage = selectedGroupId?.let { MmkvManager.decodeSubscription(it)?.usageInfo }
            ?: groups.firstNotNullOfOrNull { MmkvManager.decodeSubscription(it.id)?.usageInfo }
        SimpleHomeInfo(
            loaded = true,
            firstGuid = firstGuid,
            selectedValid = selectedGroupId != null,
            serverName = serverName,
            expireMillis = (usage?.expire ?: 0L) * 1000L,
            supportUrl = usage?.supportUrl,
        )
    }

@Composable
fun SimpleHome(
    groups: List<GroupMapItem>,
    selectedGuid: String?,
    isRunning: Boolean,
    onAction: (MainAction) -> Unit,
    onShowAdvanced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val info by produceState(SimpleHomeInfo(), groups, selectedGuid) {
        value = loadSimpleHomeInfo(groups, selectedGuid)
    }
    // Fresh install or a new subscription: choose the first server so «Подключить» works at once.
    LaunchedEffect(info) {
        val first = info.firstGuid
        if (info.loaded && !info.selectedValid && first != null) {
            onAction(MainAction.SelectServer(first))
        }
    }
    val botUrl = stringResource(R.string.inetpulse_bot_url)
    val supportUrl = info.supportUrl ?: botUrl
    val hasServers = info.firstGuid != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isRunning) R.string.inetpulse_status_connected else R.string.inetpulse_status_disconnected
            ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        val serverName = info.serverName
        if (!serverName.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.inetpulse_server, serverName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        ConnectButton(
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
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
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
                OutlinedButton(onClick = { Utils.openUri(context, botUrl) }, modifier = Modifier.weight(1f)) {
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

@Composable
private fun ConnectButton(isRunning: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(
        if (isRunning) R.string.inetpulse_tap_to_disconnect else R.string.inetpulse_tap_to_connect
    )
    val fill = if (isRunning) {
        Modifier.background(PulseGradient)
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    Box(
        modifier = Modifier
            .size(184.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .then(fill)
            .border(3.dp, PulseGradient, CircleShape)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (isRunning) R.drawable.ic_stop_24dp else R.drawable.ic_play_24dp),
            contentDescription = label,
            tint = if (isRunning) Color.White else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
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
