package com.example.data

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * Play-Policy compliant WorkManager background sync worker supporting BOTH Supabase PostgreSQL
 * and quota-safe Firebase Firestore fallback.
 */
class BdEntBackgroundSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!BdEntNotificationHelper.isAlertsEnabled(ctx)) {
            return Result.success()
        }

        val currentUser = Firebase.auth.currentUser ?: return Result.success()
        val uid = currentUser.uid
        val lang = AppLanguageStore.load(ctx)

        PrimaryDataStore.awaitInitialized(ctx)
        val repository = BdEntRepository(ctx)
        val access = try {
            repository.resolveCurrentUserAccess()
        } catch (ex: Exception) {
            Log.w(TAG, "Background access resolution failed", ex)
            return Result.success()
        }

        if (access !is AccessResolution.Authorized) {
            return Result.success()
        }

        BdEntNotificationHelper.ensureChannels(ctx)

        val isAdmin = access.role == StaffRole.ADMIN
        val isBootstrapOwner = access.isMainAdmin
        val allowedGroups = access.allowedLocationGroups()

        val (recentOrders, recentMessages) = fetchRecentDual(ctx, uid, isAdmin) ?: return Result.success()

        processOrderNotifications(
            ctx = ctx,
            orders = recentOrders,
            uid = uid,
            lang = lang,
            isAdmin = isAdmin,
            isBootstrapOwner = isBootstrapOwner,
            allowedGroups = allowedGroups
        )

        processChatNotifications(
            ctx = ctx,
            messages = recentMessages,
            uid = uid,
            lang = lang
        )

        BdEntNotificationHelper.saveLastBackgroundSyncMillis(ctx, uid, System.currentTimeMillis())
        return Result.success()
    }

    private suspend fun fetchRecentDual(
        ctx: Context,
        uid: String,
        isAdmin: Boolean
    ): Pair<List<Order>, List<ChatMessage>>? {
        if (SupabaseConfig.isConfigured) {
            val sbResult = SupabaseClient.fetchRecentOrdersAndChat(orderLimit = 20, chatLimit = 20)
            if (sbResult.isSuccess) {
                return sbResult.getOrNull()
            }
            Log.d(TAG, "Supabase background check unavailable, trying Firestore fallback")
        }
        return try {
            val db = FirestoreSyncProvider.getDatabase(ctx)
            val ordersQuery = if (isAdmin) {
                db.collection("orders")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .limit(15)
            } else {
                db.collection("orders")
                    .whereEqualTo("createdByUid", uid)
                    .limit(15)
            }
            val orders = ordersQuery.get().await()
                .toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val messages = db.collection("chat_messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(15)
                .get()
                .await()
                .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            orders to messages
        } catch (ex: Exception) {
            handleFirestoreError(ex, OperationType.LIST, "orders|chat_messages")
            if (FirestoreSyncProvider.isQuotaExceededError(ex)) {
                Log.d(TAG, "Firestore background poll skipped due to daily quota limit")
            }
            null
        }
    }

    private fun processOrderNotifications(
        ctx: Context,
        orders: List<Order>,
        uid: String,
        lang: AppLanguage,
        isAdmin: Boolean,
        isBootstrapOwner: Boolean,
        allowedGroups: Set<OrderLocationGroup>
    ) {
        val scopedOrders = orders
            .filter { order -> isAdmin || order.createdByUid == uid }
            .filter { order ->
                if (isBootstrapOwner) {
                    true
                } else {
                    val grp = order.resolvedLocationGroup()
                    if (grp != null) {
                        grp in allowedGroups
                    } else {
                        allowedGroups.size >= OrderLocationGroup.entries.size
                    }
                }
            }

        val prevSeenMs = BdEntNotificationHelper.getLastSeenOrderMillis(ctx, uid)
        val maxOrderTs = scopedOrders.maxOfOrNull { order ->
            maxOf(
                order.updatedAt?.toDate()?.time ?: 0L,
                order.createdAt?.toDate()?.time ?: 0L
            )
        } ?: 0L

        if (prevSeenMs <= 0L) {
            BdEntNotificationHelper.saveLastSeenOrderMillis(
                ctx,
                uid,
                maxOf(maxOrderTs, System.currentTimeMillis())
            )
            return
        }

        val freshOrders = scopedOrders.filter { order ->
            val createdMs = order.createdAt?.toDate()?.time ?: 0L
            val updatedMs = order.updatedAt?.toDate()?.time ?: createdMs
            val effectiveTs = maxOf(updatedMs, createdMs)
            val isNewSelfCreated = order.createdByUid == uid && abs(updatedMs - createdMs) < 5_000L
            effectiveTs > prevSeenMs && !isNewSelfCreated
        }.sortedBy {
            maxOf(it.updatedAt?.toDate()?.time ?: 0L, it.createdAt?.toDate()?.time ?: 0L)
        }

        freshOrders.takeLast(5).forEach { order ->
            val createdMs = order.createdAt?.toDate()?.time ?: 0L
            val updatedMs = order.updatedAt?.toDate()?.time ?: createdMs
            val effectiveTs = maxOf(updatedMs, createdMs).takeIf { it > 0L } ?: System.currentTimeMillis()
            val isLikelyNew = abs(updatedMs - createdMs) < 10_000L
            val docType = order.resolvedDocumentType()
            val category = when (docType) {
                OrderDocumentType.ESTIMATE -> NotificationCategory.ESTIMATE
                OrderDocumentType.PURCHASE_ORDER -> NotificationCategory.PI
                else -> NotificationCategory.ORDER
            }
            val title = if (isLikelyNew) {
                when (docType) {
                    OrderDocumentType.ESTIMATE -> biText(lang, "New Sale Estimate: ${order.orderNumber}", "नया सेल एस्टीमेट: ${order.orderNumber}")
                    OrderDocumentType.PURCHASE_ORDER -> biText(lang, "New PI Created: ${order.orderNumber}", "नया PI बना: ${order.orderNumber}")
                    OrderDocumentType.DELIVERY_NOTE -> biText(lang, "New Delivery Note: ${order.orderNumber}", "नया डिलीवरी नोट: ${order.orderNumber}")
                    OrderDocumentType.ORDER -> biText(lang, "New Sale Order: ${order.orderNumber}", "नया सेल ऑर्डर: ${order.orderNumber}")
                }
            } else {
                biText(
                    lang,
                    "${docType.label} Updated (${order.resolvedStatus().label}): ${order.orderNumber}",
                    "${docType.label} अपडेट (${order.resolvedStatus().localizedLabel(lang)}): ${order.orderNumber}"
                )
            }
            val bySuffix = order.createdByName.trim().takeIf { it.isNotEmpty() }?.let { " • $it" }.orEmpty()
            val body = "${order.partyName} • ${BdEntFormatter.formatInr(order.grandTotal)}$bySuffix"
            val notifItem = AppNotificationItem(
                id = "bg_order_${order.id}_$effectiveTs",
                category = category,
                title = title,
                body = body,
                timestampMillis = effectiveTs,
                targetTab = BdEntNotificationHelper.TAB_ORDERS,
                targetOrderId = order.id,
                isRead = false
            )
            BdEntNotificationHelper.appendNotificationHistory(ctx, uid, notifItem)
            BdEntNotificationHelper.postSystemNotification(
                context = ctx,
                channelId = BdEntNotificationHelper.CHANNEL_ORDERS,
                title = title,
                body = body,
                targetTab = BdEntNotificationHelper.TAB_ORDERS,
                targetOrderId = order.id
            )
        }

        if (maxOrderTs > prevSeenMs) {
            BdEntNotificationHelper.saveLastSeenOrderMillis(ctx, uid, maxOrderTs)
        }
    }

    private fun processChatNotifications(
        ctx: Context,
        messages: List<ChatMessage>,
        uid: String,
        lang: AppLanguage
    ) {
        val prevSeenChatMs = BdEntNotificationHelper.getLastSeenChatMillis(ctx, uid)
        val maxChatTs = messages.maxOfOrNull { it.createdMillis() } ?: 0L

        if (prevSeenChatMs <= 0L) {
            BdEntNotificationHelper.saveLastSeenChatMillis(
                ctx,
                uid,
                maxOf(maxChatTs, System.currentTimeMillis())
            )
            return
        }

        val freshMsgs = messages
            .filter { it.senderUid != uid && it.createdMillis() > prevSeenChatMs }
            .sortedBy { it.createdMillis() }

        freshMsgs.takeLast(5).forEach { msg ->
            val sender = msg.senderName.ifBlank { biText(lang, "Team Member", "टीम सदस्य") }
            val preview = when {
                msg.text.isNotBlank() -> msg.text.take(120)
                msg.hasPhoto() -> biText(lang, "Sent a photo", "एक फोटो भेजा")
                msg.hasAudio() -> biText(lang, "Sent a voice message (${msg.audioDurationSec}s)", "वॉइस मैसेज भेजा (${msg.audioDurationSec}s)")
                else -> biText(lang, "New team message", "नया टीम मैसेज")
            }
            val ts = msg.createdMillis().takeIf { it > 0L } ?: System.currentTimeMillis()
            val isOrderChat = msg.isOrderChatMessage()
            val orderTag = msg.orderNumber.ifBlank { biText(lang, "Order", "ऑर्डर") }
            val title = if (isOrderChat) {
                biText(lang, "Order Chat ($orderTag): $sender", "ऑर्डर चैट ($orderTag): $sender")
            } else {
                biText(lang, "Team Chat: $sender", "टीम चैट: $sender")
            }
            val body = if (isOrderChat && msg.orderPartyName.isNotBlank()) {
                "${msg.orderPartyName} • $preview"
            } else {
                preview
            }
            val channelId = if (isOrderChat) {
                BdEntNotificationHelper.CHANNEL_ORDER_CHAT
            } else {
                BdEntNotificationHelper.CHANNEL_CHAT
            }
            val targetTab = if (isOrderChat) {
                BdEntNotificationHelper.TAB_ORDER_CHAT
            } else {
                BdEntNotificationHelper.TAB_CHAT
            }
            val targetOrderId = if (isOrderChat) msg.orderId else null
            val notifItem = AppNotificationItem(
                id = "bg_chat_${msg.id}",
                category = NotificationCategory.CHAT,
                title = title,
                body = body,
                timestampMillis = ts,
                targetTab = targetTab,
                targetOrderId = targetOrderId,
                isRead = false
            )
            BdEntNotificationHelper.appendNotificationHistory(ctx, uid, notifItem)
            BdEntNotificationHelper.postSystemNotification(
                context = ctx,
                channelId = channelId,
                title = title,
                body = body,
                targetTab = targetTab,
                targetOrderId = targetOrderId
            )
        }

        if (maxChatTs > prevSeenChatMs) {
            BdEntNotificationHelper.saveLastSeenChatMillis(ctx, uid, maxChatTs)
        }
    }

    companion object {
        private const val TAG = "BdEntBgSyncWorker"
    }
}
