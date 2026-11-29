package com.v2ray.ang.dto.entities

data class SubscriptionItem(
    var remarks: String = "",
    var url: String = "",
    var enabled: Boolean = true,
    val addedTime: Long = System.currentTimeMillis(),
    var lastUpdated: Long = -1,
    // InetPulse: on by default, hourly — the bot moves people to a new server when one is blocked
    var autoUpdate: Boolean = true,
    var updateInterval: Long = 15, // in minutes; InetPulse: a server move must reach friends fast
    var prevProfile: String? = null,
    var nextProfile: String? = null,
    var filter: String? = null,
    var allowInsecureUrl: Boolean = false,
    var userAgent: String? = null,
    var requestHeaders: String? = null,
    var usageInfo: SubscriptionUsageInfo? = null,
)

