package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class NotificationCategory {
    ORDER,
    ESTIMATE,
    PI,
    CHAT,
    UPDATE
}

data class AppNotificationItem(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val body: String,
    val timestampMillis: Long,
    val targetTab: String,
    val targetOrderId: String? = null,
    val isRead: Boolean = false
)

data class NotificationNavRequest(
    val targetTab: String,
    val targetOrderId: String? = null,
    val nonce: Long = System.nanoTime()
)

/**
 * Real-time & background Android system notification dispatcher and preference helper for BD Enterprises.
 * Handles high-priority NotificationChannels (Orders/Estimates/PI, Team Chat, Catalog Updates),
 * Android 13+ POST_NOTIFICATIONS checks, WorkManager periodic closed-app sync,
 * shared persistent notification history, and deep-link PendingIntents back to MainActivity.
 */
object BdEntNotificationHelper {
    private const val TAG = "BdEntNotifications"
    private const val PREFS_NAME = "bd_ent_notifications_prefs"
    private const val KEY_ALERTS_ENABLED = "alerts_enabled"
    private const val KEY_PERMISSION_ASKED = "post_notif_permission_asked"
    private const val KEY_LAST_SEEN_ORDER_MS = "last_seen_order_ms_"
    private const val KEY_LAST_SEEN_CHAT_MS = "last_seen_chat_ms_"
    private const val KEY_LAST_SEEN_CATALOG_MS = "last_seen_catalog_ms_"
    private const val KEY_LAST_BG_SYNC_MS = "last_bg_sync_ms_"
    private const val KEY_HISTORY_JSON = "notif_history_json_"

    const val WORK_NAME_PERIODIC = "bd_ent_bg_notifications_periodic"
    const val WORK_NAME_IMMEDIATE = "bd_ent_bg_notifications_immediate"

    private const val LEGACY_CHANNEL_ORDERS = "bd_ent_orders"
    private const val LEGACY_VOICE_CHANNEL_ORDERS = "bd_ent_orders_voice_v2"
    private const val LEGACY_VOICE_CHANNEL_ORDER_CHAT = "bd_ent_order_chat_voice_v1"
    const val CHANNEL_ORDERS = "bd_ent_orders_standard_v3"
    const val CHANNEL_ORDER_CHAT = "bd_ent_order_chat_standard_v2"
    const val CHANNEL_CHAT = "bd_ent_chat"
    const val CHANNEL_UPDATES = "bd_ent_updates"

    const val EXTRA_NAV_TAB = "bd_ent_nav_tab"
    const val EXTRA_ORDER_ID = "bd_ent_order_id"

    const val TAB_ORDERS = "ORDERS"
    const val TAB_ORDER_CHAT = "ORDER_CHAT"
    const val TAB_CHAT = "CHAT"
    const val TAB_STOCK = "STOCK"
    const val TAB_PARTIES = "PARTIES"

    private const val MAX_HISTORY_ITEMS = 60
    private val notificationIdSeq = AtomicInteger(2000)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        // Delete legacy & previous custom-voice channels so Android switches immediately to standard alert tones
        listOf(
            LEGACY_CHANNEL_ORDERS,
            LEGACY_VOICE_CHANNEL_ORDERS,
            LEGACY_VOICE_CHANNEL_ORDER_CHAT
        ).forEach { oldId ->
            try {
                manager.deleteNotificationChannel(oldId)
            } catch (_: Exception) {
            }
        }

        val ordersChannel = NotificationChannel(
            CHANNEL_ORDERS,
            "Orders, Sale Estimates & PI",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts for new Sale Orders, Sale Estimates, PIs, and status updates."
            enableVibration(true)
            enableLights(true)
        }

        val orderChatChannel = NotificationChannel(
            CHANNEL_ORDER_CHAT,
            "Order Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when a new message arrives on an order chat."
            enableVibration(true)
            enableLights(true)
        }

        val chatChannel = NotificationChannel(
            CHANNEL_CHAT,
            "Team Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts for new Team Chat messages, photos, and voice notes."
            enableVibration(true)
            enableLights(true)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_UPDATES,
            "Items & Party Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when items or parties are added or updated."
            enableVibration(true)
            enableLights(true)
        }

        manager.createNotificationChannel(ordersChannel)
        manager.createNotificationChannel(orderChatChannel)
        manager.createNotificationChannel(chatChannel)
        manager.createNotificationChannel(updatesChannel)
    }

    fun isAlertsEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ALERTS_ENABLED, true)
    }

    fun setAlertsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ALERTS_ENABLED, enabled).apply()
        if (enabled) {
            scheduleBackgroundNotifications(context)
        } else {
            cancelBackgroundNotifications(context)
        }
    }

    fun wasPermissionAsked(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PERMISSION_ASKED, false)
    }

    fun markPermissionAsked(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PERMISSION_ASKED, true).apply()
    }

    fun getLastSeenOrderMillis(context: Context, uid: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("$KEY_LAST_SEEN_ORDER_MS$uid", 0L)
    }

    fun saveLastSeenOrderMillis(context: Context, uid: String, millis: Long) {
        if (millis <= 0L) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getLong("$KEY_LAST_SEEN_ORDER_MS$uid", 0L)
        if (millis > current) {
            prefs.edit().putLong("$KEY_LAST_SEEN_ORDER_MS$uid", millis).apply()
        }
    }

    fun getLastSeenChatMillis(context: Context, uid: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("$KEY_LAST_SEEN_CHAT_MS$uid", 0L)
    }

    fun saveLastSeenChatMillis(context: Context, uid: String, millis: Long) {
        if (millis <= 0L) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getLong("$KEY_LAST_SEEN_CHAT_MS$uid", 0L)
        if (millis > current) {
            prefs.edit().putLong("$KEY_LAST_SEEN_CHAT_MS$uid", millis).apply()
        }
    }

    fun getLastSeenCatalogMillis(context: Context, uid: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("$KEY_LAST_SEEN_CATALOG_MS$uid", 0L)
    }

    fun saveLastSeenCatalogMillis(context: Context, uid: String, millis: Long) {
        if (millis <= 0L) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getLong("$KEY_LAST_SEEN_CATALOG_MS$uid", 0L)
        if (millis > current) {
            prefs.edit().putLong("$KEY_LAST_SEEN_CATALOG_MS$uid", millis).apply()
        }
    }

    fun getLastBackgroundSyncMillis(context: Context, uid: String): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("$KEY_LAST_BG_SYNC_MS$uid", 0L)
    }

    fun saveLastBackgroundSyncMillis(context: Context, uid: String, millis: Long) {
        if (millis <= 0L) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong("$KEY_LAST_BG_SYNC_MS$uid", millis).apply()
    }

    // --- PERSISTENT NOTIFICATION HISTORY (shared between live UI & closed-app WorkManager worker) ---

    @Synchronized
    fun loadNotificationHistory(context: Context, uid: String): List<AppNotificationItem> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_HISTORY_JSON$uid", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val catRaw = obj.optString("category", NotificationCategory.UPDATE.name)
                    val category = NotificationCategory.entries.firstOrNull { it.name == catRaw }
                        ?: NotificationCategory.UPDATE
                    add(
                        AppNotificationItem(
                            id = obj.optString("id", ""),
                            category = category,
                            title = obj.optString("title", ""),
                            body = obj.optString("body", ""),
                            timestampMillis = obj.optLong("timestampMillis", 0L),
                            targetTab = obj.optString("targetTab", TAB_ORDERS),
                            targetOrderId = obj.optString("targetOrderId", "").takeIf { it.isNotBlank() },
                            isRead = obj.optBoolean("isRead", false)
                        )
                    )
                }
            }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
                .sortedByDescending { it.timestampMillis }
                .take(MAX_HISTORY_ITEMS)
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to parse notification history", ex)
            emptyList()
        }
    }

    @Synchronized
    fun saveNotificationHistory(context: Context, uid: String, items: List<AppNotificationItem>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val trimmed = items
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMillis }
            .take(MAX_HISTORY_ITEMS)
        val arr = JSONArray()
        trimmed.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("category", item.category.name)
                    put("title", item.title)
                    put("body", item.body)
                    put("timestampMillis", item.timestampMillis)
                    put("targetTab", item.targetTab)
                    put("targetOrderId", item.targetOrderId.orEmpty())
                    put("isRead", item.isRead)
                }
            )
        }
        prefs.edit().putString("$KEY_HISTORY_JSON$uid", arr.toString()).apply()
    }

    @Synchronized
    fun appendNotificationHistory(
        context: Context,
        uid: String,
        item: AppNotificationItem
    ): List<AppNotificationItem> {
        val current = loadNotificationHistory(context, uid)
        val updated = (listOf(item) + current.filterNot { it.id == item.id }).take(MAX_HISTORY_ITEMS)
        saveNotificationHistory(context, uid, updated)
        return updated
    }

    // --- CLOSED-APP BACKGROUND WORKMANAGER SCHEDULER ---

    fun scheduleBackgroundNotifications(context: Context) {
        val appContext = context.applicationContext
        if (!isAlertsEnabled(appContext)) return
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodicRequest = PeriodicWorkRequestBuilder<BdEntBackgroundSyncWorker>(
                60, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                WORK_NAME_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicRequest
            )
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to schedule periodic background notification worker", ex)
        }
    }

    fun cancelBackgroundNotifications(context: Context) {
        try {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(WORK_NAME_PERIODIC)
            wm.cancelUniqueWork(WORK_NAME_IMMEDIATE)
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to cancel background notification worker", ex)
        }
    }

    fun triggerImmediateBackgroundCheck(context: Context) {
        val appContext = context.applicationContext
        if (!isAlertsEnabled(appContext)) return
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val oneTimeRequest = OneTimeWorkRequestBuilder<BdEntBackgroundSyncWorker>()
                .setConstraints(constraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                WORK_NAME_IMMEDIATE,
                ExistingWorkPolicy.REPLACE,
                oneTimeRequest
            )
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to enqueue immediate background check", ex)
        }
    }

    fun hasSystemPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun extractNavRequest(intent: Intent?): NotificationNavRequest? {
        val tab = intent?.getStringExtra(EXTRA_NAV_TAB)?.trim().orEmpty()
        if (tab.isEmpty()) return null
        val orderId = intent?.getStringExtra(EXTRA_ORDER_ID)?.takeIf { it.isNotBlank() }
        return NotificationNavRequest(targetTab = tab, targetOrderId = orderId)
    }

    fun postSystemNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        targetTab: String,
        targetOrderId: String? = null
    ) {
        val appContext = context.applicationContext
        if (!isAlertsEnabled(appContext)) return
        if (!hasSystemPermission(appContext)) return

        ensureChannels(appContext)

        val notifId = notificationIdSeq.incrementAndGet()
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TAB, targetTab)
            if (!targetOrderId.isNullOrBlank()) {
                putExtra(EXTRA_ORDER_ID, targetOrderId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val category = when (channelId) {
            CHANNEL_CHAT, CHANNEL_ORDER_CHAT -> NotificationCompat.CATEGORY_MESSAGE
            CHANNEL_ORDERS -> NotificationCompat.CATEGORY_STATUS
            else -> NotificationCompat.CATEGORY_RECOMMENDATION
        }

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(category)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(notifId, notification)
        } catch (sec: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted", sec)
        } catch (ex: Exception) {
            Log.w(TAG, "Unable to post notification", ex)
        }
    }
}
