package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AlertRuleEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.UserDataRepository
import com.example.model.CustomScreenerStrategy
import com.example.model.JournalTradeStatus
import com.example.model.PortfolioHolding
import com.example.model.ScreenerCondition
import com.example.model.ScreenerMetric
import com.example.model.ScreenerOperator
import com.example.model.TradeJournalRecord
import com.example.model.UserPortfolio
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val watchlistCodes: List<String> = UserPreferencesRepository.DEFAULT_WATCHLIST.toList(),
    val portfolioCapitalRial: Long = 1_000_000_000L,
    val riskPerTradePct: Double = 2.0,
    val refreshIntervalSeconds: Long = 30L,
    val darkThemeEnabled: Boolean = false,
    val backgroundAlertsEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TradeJournalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val insCode: String = "",
    val symbol: String = "",
    val shares: Long = 0L,
    val entryPrice: Long = 0L,
    val stopLossPrice: Long = 0L,
    val targetPrice: Long = 0L,
    val exitPrice: Long? = null,
    val status: String = "OPEN",
    val note: String = "",
    val openedAtMillis: Long = 0L,
    val closedAtMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AlertRuleDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val insCode: String = "",
    val symbol: String = "",
    val minPumpScore: Long = 65L,
    val minSignalScore: Long = 72L,
    val notifyOnQueueBreak: Boolean = true,
    val enabled: Boolean = true,
    val lastTriggeredMillis: Long = 0L,
    val targetPriceAbove: Long = 0L,
    val targetPriceBelow: Long = 0L,
    val minVolumeRatio: Double = 0.0,
    val notifyOnBlockTrade: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomScreenerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val conditions: List<Map<String, Any>> = emptyList(),
    val onlyCodeToCode: Boolean = false,
    val excludeLowLiquidity: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PortfolioDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val watchlistCodes: List<String> = emptyList(),
    val holdings: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreUserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : UserDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val tradeDocIdByLocalId = ConcurrentHashMap<Long, String>()
    private val screenerDocIdByLocalId = ConcurrentHashMap<Long, String>()

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("کاربر باید با حساب گوگل وارد شده باشد.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("شناسه کاربر فعال تغییر کرده است.")
        }
        return uid
    }

    private suspend fun awaitWriteOrQueuedLocally(task: Task<*>) {
        // Firestore immediately commits writes to its local persistence queue and triggers snapshot
        // listeners; bounding the server ACK wait prevents UI actions from hanging when Google is blocked.
        withTimeoutOrNull(2_500L) {
            task.await()
        }
    }

    private fun stablePositiveId(docId: String): Long {
        var h = 1125899906842597L
        for (ch in docId) {
            h = 31L * h + ch.code.toLong()
        }
        val positive = h and Long.MAX_VALUE
        return if (positive == 0L) 1L else positive
    }

    override suspend fun ensureUserProfileInitialized(
        userId: String,
        displayName: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            if (cached?.exists() == true) {
                return Result.success(Unit)
            }
            val snapshot = withTimeoutOrNull(3_500L) { docRef.get().await() }
                ?: return Result.success(Unit)
            if (!snapshot.exists()) {
                val safeName = displayName?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "watchlistCodes" to UserPreferencesRepository.DEFAULT_WATCHLIST.toList(),
                    "portfolioCapitalRial" to 1_000_000_000L,
                    "riskPerTradePct" to 2.0,
                    "refreshIntervalSeconds" to 30L,
                    "darkThemeEnabled" to false,
                    "backgroundAlertsEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                awaitWriteOrQueuedLocally(docRef.set(payload))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                Result.success(Unit)
            } else {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override fun observeUserProfile(userId: String): Flow<UserProfileDoc> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfileDoc(id = uid, userId = uid)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun updateWatchlist(userId: String, watchlistCodes: List<String>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val sanitized = watchlistCodes
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(200)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "watchlistCodes" to sanitized,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePortfolioSettings(
        userId: String,
        capitalRial: Long,
        riskPct: Double
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeCapital = capitalRial.coerceIn(10_000_000L, 100_000_000_000_000L)
            val safeRisk = riskPct.coerceIn(0.25, 10.0)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "portfolioCapitalRial" to safeCapital,
                            "riskPerTradePct" to safeRisk,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateRefreshInterval(userId: String, seconds: Int): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeSeconds = if (seconds in setOf(0, 15, 30, 60)) seconds.toLong() else 30L
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "refreshIntervalSeconds" to safeSeconds,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateDarkTheme(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "darkThemeEnabled" to enabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateBackgroundAlertsEnabled(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid)
                    .update(
                        mapOf(
                            "backgroundAlertsEnabled" to enabled,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Trade Journal ---

    override fun observeTradeJournal(userId: String): Flow<List<TradeJournalRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/tradeJournal"
        emitAll(
            db.collection("users").document(uid).collection("tradeJournal")
                .orderBy("openedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            TradeJournalDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        val localId = stablePositiveId(doc.id)
                        tradeDocIdByLocalId[localId] = doc.id
                        val status = JournalTradeStatus.entries.firstOrNull { it.name == item.status }
                            ?: JournalTradeStatus.OPEN
                        TradeJournalRecord(
                            id = localId,
                            insCode = item.insCode,
                            symbol = item.symbol,
                            shares = item.shares,
                            entryPrice = item.entryPrice,
                            stopLossPrice = item.stopLossPrice,
                            targetPrice = item.targetPrice,
                            exitPrice = item.exitPrice,
                            status = status,
                            note = item.note,
                            openedAtMillis = item.openedAtMillis,
                            closedAtMillis = item.closedAtMillis
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addTradeJournal(
        userId: String,
        insCode: String,
        symbol: String,
        shares: Long,
        entryPrice: Long,
        stopLossPrice: Long,
        targetPrice: Long,
        note: String
    ): Result<Unit> {
        var docPath = "users/$userId/tradeJournal"
        return try {
            val uid = requireUserId(userId)
            val safeInsCode = insCode.trim().take(40)
            val safeSymbol = symbol.trim().take(40)
            require(safeInsCode.isNotEmpty()) { "شناسه نماد نمی‌تواند خالی باشد." }
            require(safeSymbol.isNotEmpty()) { "نام نماد نمی‌تواند خالی باشد." }
            require(shares in 1L..1_000_000_000_000L) { "تعداد سهم نامعتبر است." }
            require(entryPrice in 1L..1_000_000_000_000L) { "قیمت ورود نامعتبر است." }

            val docRef = db.collection("users").document(uid).collection("tradeJournal").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "insCode" to safeInsCode,
                "symbol" to safeSymbol,
                "shares" to shares,
                "entryPrice" to entryPrice,
                "stopLossPrice" to stopLossPrice.coerceIn(0L, 1_000_000_000_000L),
                "targetPrice" to targetPrice.coerceIn(0L, 1_000_000_000_000L),
                "status" to JournalTradeStatus.OPEN.name,
                "note" to note.trim().take(500),
                "openedAtMillis" to System.currentTimeMillis().coerceAtLeast(1L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWriteOrQueuedLocally(docRef.set(payload))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun closeTradeJournal(userId: String, localId: Long, exitPrice: Long): Result<Unit> {
        val docId = tradeDocIdByLocalId[localId]
        var docPath = "users/$userId/tradeJournal/${docId ?: localId}"
        return try {
            val uid = requireUserId(userId)
            val resolvedDocId = requireNotNull(docId) { "سند معامله یافت نشد." }
            require(exitPrice in 1L..1_000_000_000_000L) { "قیمت خروج نامعتبر است." }
            val docRef = db.collection("users").document(uid)
                .collection("tradeJournal").document(resolvedDocId)
            docPath = docRef.path
            awaitWriteOrQueuedLocally(
                docRef.update(
                    mapOf(
                        "status" to JournalTradeStatus.CLOSED.name,
                        "exitPrice" to exitPrice,
                        "closedAtMillis" to System.currentTimeMillis().coerceAtLeast(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTradeJournal(userId: String, localId: Long): Result<Unit> {
        val docId = tradeDocIdByLocalId[localId]
        var docPath = "users/$userId/tradeJournal/${docId ?: localId}"
        return try {
            val uid = requireUserId(userId)
            val resolvedDocId = requireNotNull(docId) { "سند معامله یافت نشد." }
            val docRef = db.collection("users").document(uid)
                .collection("tradeJournal").document(resolvedDocId)
            docPath = docRef.path
            awaitWriteOrQueuedLocally(docRef.delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Alert Rules ---

    override fun observeAlertRules(userId: String): Flow<List<AlertRuleEntity>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/alertRules"
        emitAll(
            db.collection("users").document(uid).collection("alertRules")
                .orderBy("symbol", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            AlertRuleDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        AlertRuleEntity(
                            insCode = item.insCode.ifEmpty { doc.id },
                            symbol = item.symbol,
                            minPumpScore = item.minPumpScore.toInt().coerceIn(0, 100),
                            minSignalScore = item.minSignalScore.toInt().coerceIn(0, 100),
                            notifyOnQueueBreak = item.notifyOnQueueBreak,
                            enabled = item.enabled,
                            lastTriggeredMillis = item.lastTriggeredMillis,
                            targetPriceAbove = item.targetPriceAbove.coerceAtLeast(0L),
                            targetPriceBelow = item.targetPriceBelow.coerceAtLeast(0L),
                            minVolumeRatio = item.minVolumeRatio.coerceIn(0.0, 1000.0),
                            notifyOnBlockTrade = item.notifyOnBlockTrade
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun upsertAlertRule(
        userId: String,
        rule: AlertRuleEntity
    ): Result<Unit> {
        val safeInsCode = rule.insCode.trim().take(40)
        var docPath = "users/$userId/alertRules/$safeInsCode"
        return try {
            val uid = requireUserId(userId)
            require(safeInsCode.isNotEmpty() && safeInsCode.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "شناسه نماد برای قانون هشدار نامعتبر است."
            }
            val safeSymbol = rule.symbol.trim().take(40).ifEmpty { safeInsCode }
            val docRef = db.collection("users").document(uid)
                .collection("alertRules").document(safeInsCode)
            docPath = docRef.path
            val existing = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
                ?: withTimeoutOrNull(2_000L) { docRef.get().await() }
            if (existing?.exists() == true) {
                awaitWriteOrQueuedLocally(
                    docRef.update(
                        mapOf(
                            "symbol" to safeSymbol,
                            "minPumpScore" to rule.minPumpScore.coerceIn(0, 100).toLong(),
                            "minSignalScore" to rule.minSignalScore.coerceIn(0, 100).toLong(),
                            "notifyOnQueueBreak" to rule.notifyOnQueueBreak,
                            "enabled" to rule.enabled,
                            "lastTriggeredMillis" to rule.lastTriggeredMillis.coerceAtLeast(0L),
                            "targetPriceAbove" to rule.targetPriceAbove.coerceIn(0L, 1_000_000_000_000L),
                            "targetPriceBelow" to rule.targetPriceBelow.coerceIn(0L, 1_000_000_000_000L),
                            "minVolumeRatio" to rule.minVolumeRatio.coerceIn(0.0, 1000.0),
                            "notifyOnBlockTrade" to rule.notifyOnBlockTrade,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } else {
                awaitWriteOrQueuedLocally(
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "insCode" to safeInsCode,
                            "symbol" to safeSymbol,
                            "minPumpScore" to rule.minPumpScore.coerceIn(0, 100).toLong(),
                            "minSignalScore" to rule.minSignalScore.coerceIn(0, 100).toLong(),
                            "notifyOnQueueBreak" to rule.notifyOnQueueBreak,
                            "enabled" to rule.enabled,
                            "lastTriggeredMillis" to rule.lastTriggeredMillis.coerceAtLeast(0L),
                            "targetPriceAbove" to rule.targetPriceAbove.coerceIn(0L, 1_000_000_000_000L),
                            "targetPriceBelow" to rule.targetPriceBelow.coerceIn(0L, 1_000_000_000_000L),
                            "minVolumeRatio" to rule.minVolumeRatio.coerceIn(0.0, 1000.0),
                            "notifyOnBlockTrade" to rule.notifyOnBlockTrade,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAlertRule(userId: String, insCode: String): Result<Unit> {
        val safeInsCode = insCode.trim().take(40)
        var docPath = "users/$userId/alertRules/$safeInsCode"
        return try {
            val uid = requireUserId(userId)
            require(safeInsCode.isNotEmpty()) { "شناسه نماد نامعتبر است." }
            val docRef = db.collection("users").document(uid)
                .collection("alertRules").document(safeInsCode)
            docPath = docRef.path
            awaitWriteOrQueuedLocally(docRef.delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Custom Screeners ---

    override fun observeCustomScreeners(userId: String): Flow<List<CustomScreenerStrategy>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/customScreeners"
        emitAll(
            db.collection("users").document(uid).collection("customScreeners")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            CustomScreenerDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        val localId = stablePositiveId(doc.id)
                        screenerDocIdByLocalId[localId] = doc.id
                        val parsedConditions = item.conditions.mapNotNull { condMap ->
                            val metricName = condMap["metric"] as? String ?: return@mapNotNull null
                            val opName = condMap["op"] as? String ?: return@mapNotNull null
                            val threshold = (condMap["threshold"] as? Number)?.toDouble()
                                ?: return@mapNotNull null
                            val metric = ScreenerMetric.entries.firstOrNull { it.name == metricName }
                                ?: return@mapNotNull null
                            val op = ScreenerOperator.entries.firstOrNull { it.name == opName }
                                ?: return@mapNotNull null
                            ScreenerCondition(metric, op, threshold)
                        }
                        if (parsedConditions.isEmpty()) return@mapNotNull null
                        CustomScreenerStrategy(
                            id = localId,
                            name = item.name,
                            conditions = parsedConditions,
                            onlyCodeToCode = item.onlyCodeToCode,
                            excludeLowLiquidity = item.excludeLowLiquidity
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addCustomScreener(
        userId: String,
        name: String,
        conditions: List<ScreenerCondition>,
        onlyCodeToCode: Boolean
    ): Result<Long> {
        var docPath = "users/$userId/customScreeners"
        return try {
            val uid = requireUserId(userId)
            val safeName = name.trim().take(80)
            require(safeName.isNotEmpty()) { "نام فیلتر نمی‌تواند خالی باشد." }
            val safeConditions = conditions.take(15)
            require(safeConditions.isNotEmpty()) { "حداقل یک شرط باید تعریف شود." }

            val docRef = db.collection("users").document(uid)
                .collection("customScreeners").document()
            docPath = docRef.path
            val conditionMaps = safeConditions.map { c ->
                mapOf(
                    "metric" to c.metric.name,
                    "op" to c.operator.name,
                    "threshold" to c.threshold
                )
            }
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "conditions" to conditionMaps,
                "onlyCodeToCode" to onlyCodeToCode,
                "excludeLowLiquidity" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWriteOrQueuedLocally(docRef.set(payload))
            val localId = stablePositiveId(docRef.id)
            screenerDocIdByLocalId[localId] = docRef.id
            Result.success(localId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteCustomScreener(userId: String, localId: Long): Result<Unit> {
        val docId = screenerDocIdByLocalId[localId]
        var docPath = "users/$userId/customScreeners/${docId ?: localId}"
        return try {
            val uid = requireUserId(userId)
            val resolvedDocId = requireNotNull(docId) { "فیلتر سفارشی یافت نشد." }
            val docRef = db.collection("users").document(uid)
                .collection("customScreeners").document(resolvedDocId)
            docPath = docRef.path
            awaitWriteOrQueuedLocally(docRef.delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Named Portfolios & Multi-Watchlists ---

    override fun observePortfolios(userId: String): Flow<List<UserPortfolio>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/portfolios"
        emitAll(
            db.collection("users").document(uid).collection("portfolios")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            PortfolioDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        val parsedHoldings = item.holdings.mapNotNull { map ->
                            val insCode = (map["insCode"] as? String)?.trim()?.take(40)
                                ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                            val symbol = (map["symbol"] as? String)?.trim()?.take(40)
                                ?.takeIf { it.isNotEmpty() } ?: insCode
                            val shares = (map["shares"] as? Number)?.toLong()?.takeIf { it > 0L }
                                ?: return@mapNotNull null
                            val avgPrice = (map["avgPrice"] as? Number)?.toLong()?.takeIf { it > 0L }
                                ?: return@mapNotNull null
                            PortfolioHolding(
                                insCode = insCode,
                                symbol = symbol,
                                shares = shares,
                                avgPrice = avgPrice
                            )
                        }
                        UserPortfolio(
                            id = doc.id,
                            name = item.name.ifBlank { "پرتفوی" },
                            watchlistCodes = item.watchlistCodes.distinct(),
                            holdings = parsedHoldings
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createPortfolio(
        userId: String,
        name: String,
        initialWatchlist: List<String>
    ): Result<String> {
        var docPath = "users/$userId/portfolios"
        return try {
            val uid = requireUserId(userId)
            val safeName = name.trim().take(60)
            require(safeName.isNotEmpty()) { "نام پرتفوی نمی‌تواند خالی باشد." }
            val safeWatchlist = initialWatchlist.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(200)
            val docRef = db.collection("users").document(uid).collection("portfolios").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "watchlistCodes" to safeWatchlist,
                "holdings" to emptyList<Map<String, Any>>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWriteOrQueuedLocally(docRef.set(payload))
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePortfolioWatchlist(
        userId: String,
        portfolioId: String,
        watchlistCodes: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/portfolios/$portfolioId"
        return try {
            val uid = requireUserId(userId)
            val safeWatchlist = watchlistCodes.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(200)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid).collection("portfolios").document(portfolioId)
                    .update(
                        mapOf(
                            "watchlistCodes" to safeWatchlist,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updatePortfolioHoldings(
        userId: String,
        portfolioId: String,
        holdings: List<PortfolioHolding>
    ): Result<Unit> {
        val docPath = "users/$userId/portfolios/$portfolioId"
        return try {
            val uid = requireUserId(userId)
            val sanitizedHoldings = holdings
                .filter { it.insCode.isNotBlank() && it.shares > 0L && it.avgPrice > 0L }
                .take(100)
                .map { h ->
                    mapOf(
                        "insCode" to h.insCode.trim().take(40),
                        "symbol" to h.symbol.trim().take(40).ifEmpty { h.insCode.take(40) },
                        "shares" to h.shares.coerceIn(1L, 1_000_000_000_000L),
                        "avgPrice" to h.avgPrice.coerceIn(1L, 1_000_000_000_000L)
                    )
                }
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid).collection("portfolios").document(portfolioId)
                    .update(
                        mapOf(
                            "holdings" to sanitizedHoldings,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deletePortfolio(userId: String, portfolioId: String): Result<Unit> {
        val docPath = "users/$userId/portfolios/$portfolioId"
        return try {
            val uid = requireUserId(userId)
            awaitWriteOrQueuedLocally(
                db.collection("users").document(uid).collection("portfolios").document(portfolioId)
                    .delete()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
