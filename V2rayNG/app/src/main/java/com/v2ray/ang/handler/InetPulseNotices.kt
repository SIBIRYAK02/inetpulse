package com.v2ray.ang.handler

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.helper.NotificationHelper
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.util.LogUtil

/**
 * InetPulse: what happens after every subscription update (background every 15 minutes or by hand):
 * - the bot moved friends to a new server → restart a running tunnel on it and say so in a notification;
 * - the admin set a message (Announce header, e.g. «Переезжаем на новый сервер») → show it once.
 * Real push would need Google services; the 15-minute check works without them, also with the app closed.
 */
object InetPulseNotices {
    private const val CHANNEL_ID = "inetpulse_news"
    private const val ID_MOVED = 1101
    private const val ID_ANNOUNCE = 1102

    /** Call right after the subscriptions were updated; [before] is the selected endpoint before the update. */
    fun afterSubscriptionUpdate(context: Context, before: InetPulseReconnect.Endpoint?) {
        val app = context.applicationContext
        if (InetPulseReconnect.needsRestart(before, InetPulseReconnect.selectedEndpoint())) {
            LogUtil.i(AppConfig.TAG, "InetPulse: selected server moved, restarting the tunnel if it runs")
            LauncherManager.restartServiceIfRunning(app) { running ->
                if (running) {
                    show(app, ID_MOVED, app.getString(R.string.inetpulse_moved_title), app.getString(R.string.inetpulse_moved_text))
                }
            }
        }
        showAnnounceOnce(app)
    }

    /** The admin's message of the selected subscription (or of any subscription), if the panel sends one. */
    fun currentAnnounce(): String? {
        val selectedSub = MmkvManager.getSelectServer()?.let { MmkvManager.decodeServerConfig(it)?.subscriptionId }
        val subs = MmkvManager.decodeSubscriptions()
        val preferred = subs.firstOrNull { it.guid == selectedSub }?.subscription?.usageInfo?.announce
        return (preferred ?: subs.firstNotNullOfOrNull { it.subscription.usageInfo?.announce })
            ?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun showAnnounceOnce(context: Context) {
        val text = currentAnnounce()
        val shown = MmkvManager.decodeSettingsString(AppConfig.PREF_INETPULSE_LAST_ANNOUNCE)
        if (text == null) {
            if (!shown.isNullOrEmpty()) MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_LAST_ANNOUNCE, "")
            return
        }
        if (text == shown) return
        MmkvManager.encodeSettings(AppConfig.PREF_INETPULSE_LAST_ANNOUNCE, text)
        show(context, ID_ANNOUNCE, context.getString(R.string.inetpulse_announce_title), text)
    }

    private fun show(context: Context, id: Int, title: String, text: String) {
        try {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
            NotificationHelper.ensureNotificationChannel(
                context = context,
                channelId = CHANNEL_ID,
                channelNameRes = R.string.inetpulse_notice_channel,
                importance = NotificationManager.IMPORTANCE_DEFAULT,
            )
            val open = PendingIntent.getActivity(
                context, id, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_name)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, notification)
        } catch (e: Exception) {
            LogUtil.w(AppConfig.TAG, "InetPulse: notice not shown", e)
        }
    }
}
