package com.example.data

import com.example.model.AdminAuditLog
import com.example.model.AdminMember
import com.example.model.BatchHistoryEntry
import com.example.model.BillingCycle
import com.example.model.FilenameTemplate
import com.example.billing.ActivePlayPurchase
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.PaymentReceipt
import com.example.model.ReferralClaim
import com.example.model.SavedFilterPreset
import com.example.model.StudioGlobalConfig
import com.example.model.SubscriptionTier
import com.example.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isBootstrappedAdmin(user: FirebaseUser): Boolean {
        return user.isEmailVerified && user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeIsAdmin(user: FirebaseUser): Flow<Boolean> {
        if (isBootstrappedAdmin(user)) {
            return flowOf(true)
        }
        return db.collection("admins").document(user.uid)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(false)
            }
    }

    fun observeGlobalConfig(): Flow<StudioGlobalConfig> = flow {
        requireUserId()
        val docRef = db.collection("app_config").document("global")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        StudioGlobalConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: StudioGlobalConfig()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(StudioGlobalConfig())
                }
        )
    }

    fun generateReferralCode(uid: String, salt: Int = 0): String {
        val input = if (salt == 0) uid else "$uid:$salt"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02X".format(it) }
        return "OVA${hex.take(9)}"
    }

    private fun DocumentSnapshot.toUserAccountOrNull(): UserAccount? {
        val parsed = toObject(
            UserAccount::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: return null
        return if (parsed.userId.isBlank()) parsed.copy(userId = id) else parsed
    }

    private suspend fun pickAvailableReferralCode(uid: String): String {
        for (salt in 0..4) {
            val candidate = generateReferralCode(uid, salt)
            val snap = runCatching {
                db.collection("referral_codes").document(candidate).get().await()
            }.getOrNull()
            if (snap == null || !snap.exists() || snap.getString("userId") == uid) {
                return candidate
            }
        }
        return generateReferralCode(uid)
    }

    suspend fun ensureUserAccount(user: FirebaseUser): Result<Unit> = ensureUserMutex(user.uid).withLock {
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        try {
            val snapshot = try {
                docRef.get(Source.SERVER).await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                docRef.get().await()
            }

            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "OvaAI Creator").take(100)
            val safeEmail = (user.email ?: "").trim().take(200)
            val safePhoto = user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.take(500)
            var activeCode = generateReferralCode(uid)

            if (!snapshot.exists()) {
                activeCode = pickAvailableReferralCode(uid)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("email", safeEmail)
                    put("displayName", safeName)
                    if (safePhoto != null) put("photoUrl", safePhoto)
                    put("tier", SubscriptionTier.FREE.id)
                    put("billingCycle", BillingCycle.MONTHLY.id)
                    put("subscriptionStatus", "active")
                    put("accountStatus", "active")
                    put("autoRenewEnabled", true)
                    put("weeklyUsedCount", 0L)
                    put("referralCode", activeCode)
                    put("referralCount", 0L)
                    put("referralQualified", false)
                    put("lifetimeAccess", false)
                    put("weekStartedAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                val existingCodeFromRace = db.runTransaction { tx ->
                    val currentSnap = tx.get(docRef)
                    if (!currentSnap.exists()) {
                        tx.set(docRef, payload)
                        null
                    } else {
                        currentSnap.getString("referralCode")
                    }
                }.await()
                if (!existingCodeFromRace.isNullOrBlank()) {
                    activeCode = existingCodeFromRace
                }
            } else {
                val existing = snapshot.toUserAccountOrNull()
                val hasValidAnchor = snapshot.getString("userId")?.isNotBlank() == true &&
                    snapshot.getTimestamp("createdAt") != null
                if (existing != null) {
                    if (existing.referralCode.isNotBlank()) {
                        activeCode = existing.referralCode
                    } else if (!existing.isSuspended && hasValidAnchor) {
                        activeCode = pickAvailableReferralCode(uid)
                        docRef.update(
                            mapOf(
                                "referralCode" to activeCode,
                                "referralCount" to existing.referralCount.coerceAtLeast(0L),
                                "lifetimeAccess" to existing.lifetimeAccess,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    if (!existing.isSuspended && hasValidAnchor) {
                        val profileUpdates = buildMap<String, Any?> {
                            if (safeName != "OvaAI Creator" && safeName != existing.displayName) {
                                put("displayName", safeName)
                            }
                            if (safeEmail.isNotBlank() && safeEmail != existing.email) {
                                put("email", safeEmail)
                            }
                            if (safePhoto != null && safePhoto != existing.photoUrl) {
                                put("photoUrl", safePhoto)
                            }
                        }
                        if (profileUpdates.isNotEmpty()) {
                            try {
                                docRef.update(
                                    profileUpdates + ("updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                handleFirestoreError(e, OperationType.UPDATE, docRef.path)
                            }
                        }
                    }
                    if (!existing.isSuspended && hasValidAnchor && existing.isWeekExpired()) {
                        try {
                            docRef.update(
                                mapOf(
                                    "weeklyUsedCount" to 0L,
                                    "weekStartedAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.WRITE, docRef.path)
                        }
                    }
                    if (!existing.isSuspended && hasValidAnchor &&
                        existing.referralCount >= UserAccount.LIFETIME_REFERRAL_GOAL && !existing.lifetimeAccess
                    ) {
                        docRef.update(
                            mapOf(
                                "lifetimeAccess" to true,
                                "lifetimeSource" to "referral_100",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            ensureReferralCodeRegistered(uid, activeCode, safeName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun ensureReferralCodeRegistered(
        uid: String,
        code: String,
        displayName: String
    ) {
        val codeRef = db.collection("referral_codes").document(code)
        try {
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                codeRef.set(
                    mapOf(
                        "code" to code,
                        "userId" to uid,
                        "displayName" to displayName.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, codeRef.path)
        }
    }

    suspend fun syncReferralLifetimeUnlock(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user lifetime unlock sync." }
            db.collection("users").document(uid).update(
                mapOf(
                    "lifetimeAccess" to true,
                    "lifetimeSource" to "referral_100",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyReferrals(userId: String): Flow<List<ReferralClaim>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionRef = db.collection("referrals")
        emitAll(
            collectionRef
                .whereEqualTo("referrerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReferralClaim::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun claimReferralCode(
        user: FirebaseUser,
        rawCode: String
    ): Result<String> {
        val uid = user.uid
        val path = "referrals/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }

            val cleanCode = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            require(cleanCode.length in 6..20) {
                "Referral codes are 6 to 20 letters/numbers (e.g. OVA123456789)."
            }

            val claimRef = db.collection("referrals").document(uid)
            val existingClaim = claimRef.get().await()
            if (existingClaim.exists()) {
                return Result.failure(IllegalStateException("You have already applied a referral code."))
            }

            val codeSnap = db.collection("referral_codes").document(cleanCode).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("Referral code \"$cleanCode\" was not found."))
            }

            val referrerUid = codeSnap.getString("userId")
                ?: return Result.failure(IllegalStateException("Invalid referral code record."))
            if (referrerUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot redeem your own referral code."))
            }

            val referrerName = codeSnap.getString("displayName")?.takeIf { it.isNotBlank() } ?: "a friend"
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "OvaAI Creator").take(100)
            val safeEmail = (user.email ?: "").take(200)

            val userRef = db.collection("users").document(uid)
            val currentAccount = userRef.get().await().toObject(
                UserAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (!currentAccount?.referredByUid.isNullOrBlank()) {
                return Result.failure(IllegalStateException("You have already applied a referral code."))
            }

            val isAlreadyPaidActive = currentAccount != null &&
                currentAccount.isPaidPlan &&
                currentAccount.subscriptionStatus == "active" &&
                !currentAccount.isSuspended

            val batch = db.batch()
            if (isAlreadyPaidActive) {
                val activeTierId = currentAccount!!.subscriptionTier.id
                batch.set(
                    claimRef,
                    mapOf(
                        "referredUid" to uid,
                        "referredEmail" to safeEmail,
                        "referredName" to safeName,
                        "referrerUid" to referrerUid,
                        "referralCode" to cleanCode,
                        "status" to "subscribed",
                        "subscribedTier" to activeTierId,
                        "qualifiedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "referredByUid" to referrerUid,
                        "referredByCode" to cleanCode,
                        "referralQualified" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val referrerDocExists = db.collection("users").document(referrerUid).get().await().exists()
                if (referrerDocExists) {
                    batch.update(
                        db.collection("users").document(referrerUid),
                        mapOf(
                            "referralCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                Result.success("Subscribed referral credited! Thanks for joining via $referrerName.")
            } else {
                batch.set(
                    claimRef,
                    mapOf(
                        "referredUid" to uid,
                        "referredEmail" to safeEmail,
                        "referredName" to safeName,
                        "referrerUid" to referrerUid,
                        "referralCode" to cleanCode,
                        "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    userRef,
                    mapOf(
                        "referredByUid" to referrerUid,
                        "referredByCode" to cleanCode,
                        "referralQualified" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success("Referral linked via $referrerName! Subscribe to Padi, Family, or Royal to count toward their 100-subscriber goal.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot -> snapshot.toUserAccountOrNull() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeHistory(userId: String): Flow<List<BatchHistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionRef = db.collection("users").document(userId).collection("history")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BatchHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedPresets(userId: String): Flow<List<SavedFilterPreset>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionRef = db.collection("users").document(userId).collection("presets")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedFilterPreset::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    fun observePayments(userId: String): Flow<List<PaymentReceipt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val collectionRef = db.collection("users").document(userId).collection("payments")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentReceipt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    // region Admin Operations

    fun observeAllUsersForAdmin(): Flow<List<UserAccount>> = flow {
        requireUserId()
        val collectionRef = db.collection("users")
        emitAll(
            collectionRef
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> doc.toUserAccountOrNull() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAdminMembers(): Flow<List<AdminMember>> = flow {
        requireUserId()
        val collectionRef = db.collection("admins")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val parsed = doc.toObject(
                            AdminMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: return@mapNotNull null
                        if (parsed.userId.isBlank()) parsed.copy(userId = doc.id) else parsed
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAdminAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        requireUserId()
        val collectionRef = db.collection("admin_audit_logs")
        emitAll(
            collectionRef
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AdminAuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun loadUserPaymentsForAdmin(targetUserId: String): Result<List<PaymentReceipt>> {
        val path = "users/$targetUserId/payments"
        return try {
            requireUserId()
            val snapshot = db.collection("users").document(targetUserId)
                .collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .await()
            Result.success(
                snapshot.toObjects(
                    PaymentReceipt::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun loadUserHistoryForAdmin(targetUserId: String): Result<List<BatchHistoryEntry>> {
        val path = "users/$targetUserId/history"
        return try {
            requireUserId()
            val snapshot = db.collection("users").document(targetUserId)
                .collection("history")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .await()
            Result.success(
                snapshot.toObjects(
                    BatchHistoryEntry::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserPlan(
        adminUid: String,
        adminEmail: String,
        targetUser: UserAccount,
        newTier: SubscriptionTier,
        newCycle: BillingCycle
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }

            val userRef = db.collection("users").document(targetUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()
            val durationDays = if (newCycle == BillingCycle.YEARLY) 365L else 30L
            val expiry: Timestamp? = if (newTier == SubscriptionTier.FREE) {
                null
            } else {
                Timestamp(Date(System.currentTimeMillis() + durationDays * UserAccount.DAY_MILLIS))
            }

            val pendingClaimSnap = if (
                newTier != SubscriptionTier.FREE &&
                !targetUser.referredByUid.isNullOrBlank() &&
                !targetUser.referralQualified
            ) {
                db.collection("referrals").document(targetUser.userId).get().await()
                    .takeIf { it.exists() && it.getString("status") == "pending" }
            } else {
                null
            }
            val pendingReferrerUid = pendingClaimSnap?.getString("referrerUid")
                ?.takeIf { it.isNotBlank() && it != targetUser.userId }
            val referrerExists = if (pendingReferrerUid != null) {
                db.collection("users").document(pendingReferrerUid).get().await().exists()
            } else {
                false
            }

            val updates = buildMap<String, Any?> {
                put("tier", newTier.id)
                put("billingCycle", newCycle.id)
                put("subscriptionStatus", "active")
                put("autoRenewEnabled", true)
                put("subscriptionExpiresAt", expiry)
                if (newTier != SubscriptionTier.FREE) {
                    put("lastPaymentReference", "ADMIN_${System.currentTimeMillis()}")
                }
                if (pendingClaimSnap != null) {
                    put("referralQualified", true)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val auditPayload = mapOf(
                "adminUid" to uid,
                "adminEmail" to adminEmail.take(200),
                "action" to "plan_updated",
                "targetUserId" to targetUser.userId,
                "targetEmail" to targetUser.email.take(200),
                "summary" to "Set ${targetUser.displayName} to ${newTier.displayName} (${newCycle.label})".take(280),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(userRef, updates)
            if (pendingClaimSnap != null) {
                batch.update(
                    pendingClaimSnap.reference,
                    mapOf(
                        "status" to "subscribed",
                        "subscribedTier" to newTier.id,
                        "qualifiedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (pendingReferrerUid != null && referrerExists) {
                    batch.update(
                        db.collection("users").document(pendingReferrerUid),
                        mapOf(
                            "referralCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.set(auditRef, auditPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResetUserWeeklyQuota(
        adminUid: String,
        adminEmail: String,
        targetUser: UserAccount
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }

            val userRef = db.collection("users").document(targetUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "weeklyUsedCount" to 0L,
                    "weekStartedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "quota_reset",
                    "targetUserId" to targetUser.userId,
                    "targetEmail" to targetUser.email.take(200),
                    "summary" to "Reset weekly photo quota to 0 for ${targetUser.displayName}".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleUserAutoRenewal(
        adminUid: String,
        adminEmail: String,
        targetUser: UserAccount,
        autoRenewEnabled: Boolean
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }

            val userRef = db.collection("users").document(targetUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "autoRenewEnabled" to autoRenewEnabled,
                    "subscriptionStatus" to if (autoRenewEnabled) "active" else "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "renewal_toggled",
                    "targetUserId" to targetUser.userId,
                    "targetEmail" to targetUser.email.take(200),
                    "summary" to "${if (autoRenewEnabled) "Resumed" else "Paused"} auto-renewal for ${targetUser.displayName}".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserAccountStatus(
        adminUid: String,
        adminEmail: String,
        targetUser: UserAccount,
        accountStatus: String
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }
            require(accountStatus in setOf("active", "suspended")) { "Invalid account status." }

            val userRef = db.collection("users").document(targetUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "accountStatus" to accountStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "status_changed",
                    "targetUserId" to targetUser.userId,
                    "targetEmail" to targetUser.email.take(200),
                    "summary" to "Set account status to $accountStatus for ${targetUser.displayName}".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetLifetimeAccess(
        adminUid: String,
        adminEmail: String,
        targetUser: UserAccount,
        grant: Boolean
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }

            val userRef = db.collection("users").document(targetUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "lifetimeAccess" to grant,
                    "lifetimeSource" to if (grant) "admin_grant" else null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to if (grant) "lifetime_granted" else "lifetime_revoked",
                    "targetUserId" to targetUser.userId,
                    "targetEmail" to targetUser.email.take(200),
                    "summary" to "${if (grant) "Granted" else "Revoked"} Lifetime Unlimited access for ${targetUser.displayName}".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminGrantAccess(
        adminUid: String,
        adminEmail: String,
        targetUserId: String,
        targetEmail: String,
        targetDisplayName: String
    ): Result<Unit> {
        val path = "admins/$targetUserId"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }
            val safeUid = targetUserId.trim()
            require(safeUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid Firebase UID format." }
            val safeEmail = targetEmail.trim().take(200)
            require(safeEmail.length >= 3 && safeEmail.contains("@")) { "Enter a valid email address." }
            require(!safeEmail.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)) {
                "Primary owner email already has permanent Admin access."
            }
            val existingAdmins = db.collection("admins").get().await()
            val duplicateAdmin = existingAdmins.documents.firstOrNull { doc ->
                doc.id == safeUid || doc.getString("email").equals(safeEmail, ignoreCase = true)
            }
            require(duplicateAdmin == null) {
                "An Admin entry for $safeEmail is already registered."
            }
            val safeName = targetDisplayName.trim().ifEmpty { safeEmail.substringBefore("@") }.take(100)

            val adminRef = db.collection("admins").document(safeUid)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.set(
                adminRef,
                mapOf(
                    "userId" to safeUid,
                    "email" to safeEmail,
                    "displayName" to safeName,
                    "grantedByUid" to uid,
                    "grantedByEmail" to adminEmail.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "admin_granted",
                    "targetUserId" to safeUid,
                    "targetEmail" to safeEmail,
                    "summary" to "Granted Admin access to $safeName ($safeEmail)".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminMergeDuplicateAccounts(
        adminUid: String,
        adminEmail: String,
        primaryUser: UserAccount,
        duplicateUsers: List<UserAccount>
    ): Result<Int> {
        val path = "users/${primaryUser.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }
            require(primaryUser.userId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                "Primary user ID is invalid."
            }
            val duplicates = duplicateUsers
                .filter { it.userId.isNotBlank() && it.userId != primaryUser.userId }
                .distinctBy { it.userId }
            require(duplicates.isNotEmpty()) { "No duplicate accounts selected to merge." }
            require(duplicates.none { it.userId == uid }) {
                "Your active Admin account cannot be deleted during a merge; select it as the primary account instead."
            }
            duplicates.forEach { dup ->
                require(dup.userId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                    "Duplicate account ID ${dup.userId} is invalid."
                }
            }

            val allAccounts = listOf(primaryUser) + duplicates
            val bestPaid = allAccounts
                .filter { it.isPaidPlan }
                .maxWithOrNull(
                    compareBy<UserAccount>(
                        { if (it.subscriptionStatus == "active") 1 else 0 },
                        { tierPriority(it.subscriptionTier) },
                        { it.subscriptionExpiresAt?.toDate()?.time ?: 0L }
                    )
                )

            val mergedTier = bestPaid?.tier ?: SubscriptionTier.FREE.id
            val mergedCycle = bestPaid?.billingCycle ?: primaryUser.billingCycle
            val mergedStatus = if (bestPaid != null) {
                if (allAccounts.any { it.isPaidPlan && it.subscriptionStatus == "active" }) "active"
                else bestPaid.subscriptionStatus
            } else {
                "active"
            }
            val mergedAutoRenew = if (bestPaid != null) {
                allAccounts.any { it.isPaidPlan && it.autoRenewEnabled }
            } else {
                true
            }
            val mergedExpiry = if (bestPaid != null) {
                allAccounts.mapNotNull { it.subscriptionExpiresAt }.maxByOrNull { it.toDate().time }
            } else {
                null
            }
            val mergedPaymentRef = bestPaid?.lastPaymentReference
                ?: allAccounts.firstNotNullOfOrNull { it.lastPaymentReference }

            val mergedReferralCount = allAccounts.sumOf { it.referralCount.coerceAtLeast(0L) }
                .coerceAtMost(1_000_000L)
            val mergedReferralQualified = allAccounts.any { it.referralQualified }
            val mergedLifetime = allAccounts.any { it.lifetimeAccess } ||
                mergedReferralCount >= UserAccount.LIFETIME_REFERRAL_GOAL
            val mergedLifetimeSource: String? = when {
                !mergedLifetime -> null
                allAccounts.any { it.lifetimeSource == "admin_grant" } -> "admin_grant"
                else -> "referral_100"
            }
            val mergedWeeklyUsed = allAccounts.sumOf { it.effectiveWeeklyUsed().toLong() }
                .coerceIn(0L, 100_000L)
            val activeWeekStart: Any = allAccounts
                .filter { !it.isWeekExpired() && it.weekStartedAt != null }
                .minByOrNull { it.weekStartedAt!!.toDate().time }
                ?.weekStartedAt
                ?: FieldValue.serverTimestamp()

            val primaryRef = db.collection("users").document(primaryUser.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val primaryUpdates = buildMap<String, Any?> {
                put("tier", mergedTier)
                put("billingCycle", mergedCycle)
                put("subscriptionStatus", mergedStatus)
                put("autoRenewEnabled", mergedAutoRenew)
                put("subscriptionExpiresAt", mergedExpiry)
                if (mergedPaymentRef != null) {
                    put("lastPaymentReference", mergedPaymentRef)
                }
                put("weeklyUsedCount", mergedWeeklyUsed)
                put("weekStartedAt", activeWeekStart)
                put("referralCount", mergedReferralCount)
                put("referralQualified", mergedReferralQualified)
                put("lifetimeAccess", mergedLifetime)
                put("lifetimeSource", mergedLifetimeSource)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.update(primaryRef, primaryUpdates)
            duplicates.forEach { dup ->
                batch.delete(db.collection("users").document(dup.userId))
            }
            val targetEmail = primaryUser.email.ifBlank {
                duplicates.firstOrNull { it.email.isNotBlank() }?.email.orEmpty()
            }.take(200)
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "account_merged",
                    "targetUserId" to primaryUser.userId,
                    "targetEmail" to targetEmail,
                    "summary" to "Merged ${duplicates.size} duplicate account(s) into ${primaryUser.displayName} (${primaryUser.userId.take(8)})".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(duplicates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun tierPriority(tier: SubscriptionTier): Int = when (tier) {
        SubscriptionTier.FREE -> 0
        SubscriptionTier.PADI -> 1
        SubscriptionTier.FAMILY -> 2
        SubscriptionTier.ROYAL -> 3
    }

    suspend fun adminRevokeAccess(
        adminUid: String,
        adminEmail: String,
        targetMember: AdminMember
    ): Result<Unit> {
        val path = "admins/${targetMember.userId}"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }
            require(targetMember.userId != uid) { "You cannot revoke your own active session admin role." }

            val adminRef = db.collection("admins").document(targetMember.userId)
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.delete(adminRef)
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "admin_revoked",
                    "targetUserId" to targetMember.userId,
                    "targetEmail" to targetMember.email.take(200),
                    "summary" to "Revoked Admin access for ${targetMember.displayName} (${targetMember.email})".take(280),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveGlobalConfig(
        adminUid: String,
        adminEmail: String,
        announcementText: String,
        maintenanceMode: Boolean,
        subscriptionsEnabled: Boolean
    ): Result<Unit> {
        val path = "app_config/global"
        return try {
            val uid = requireUserId()
            check(uid == adminUid) { "Admin UID mismatch." }
            val safeBanner = announcementText.trim().take(180)

            val configRef = db.collection("app_config").document("global")
            val auditRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.set(
                configRef,
                mapOf(
                    "announcementText" to safeBanner,
                    "maintenanceMode" to maintenanceMode,
                    "subscriptionsEnabled" to subscriptionsEnabled,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val summary = buildString {
                append("Updated global config · subscriptions=")
                append(if (subscriptionsEnabled) "ON" else "OFF")
                append(" · maintenance=")
                append(if (maintenanceMode) "ON" else "OFF")
                if (safeBanner.isNotEmpty()) append(" · banner set") else append(" · banner cleared")
            }.take(280)
            batch.set(
                auditRef,
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to adminEmail.take(200),
                    "action" to "config_updated",
                    "targetUserId" to "global",
                    "targetEmail" to "all_users",
                    "summary" to summary,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // endregion

    suspend fun saveCustomPreset(
        userId: String,
        name: String,
        filter: FilterPreset,
        strengthPercent: Int,
        adjustments: FilterAdjustments
    ): Result<String> {
        val path = "users/$userId/presets"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preset save." }
            val safeName = name.trim().take(40)
            require(safeName.isNotEmpty()) { "Look name cannot be empty." }

            val presetRef = db.collection("users").document(uid).collection("presets").document()
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "filterName" to filter.label,
                "strengthPercent" to strengthPercent.coerceIn(0, 100).toLong(),
                "exposure" to adjustments.exposure.coerceIn(-0.5f, 0.5f).toDouble(),
                "contrast" to adjustments.contrast.coerceIn(-0.4f, 0.4f).toDouble(),
                "warmth" to adjustments.warmth.coerceIn(-0.5f, 0.5f).toDouble(),
                "saturation" to adjustments.saturation.coerceIn(-0.5f, 0.5f).toDouble(),
                "vignette" to adjustments.vignette.coerceIn(0f, 0.8f).toDouble(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            presetRef.set(payload).await()
            Result.success(presetRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomPreset(userId: String, presetId: String): Result<Unit> {
        val path = "users/$userId/presets/$presetId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user preset delete." }
            require(presetId.isNotBlank()) { "Preset ID must not be blank." }
            db.collection("users").document(uid)
                .collection("presets").document(presetId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun switchToFreeTier(
        userId: String,
        cycle: BillingCycle
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user subscription update." }
            db.collection("users").document(uid).update(
                mapOf(
                    "tier" to SubscriptionTier.FREE.id,
                    "billingCycle" to cycle.id,
                    "subscriptionStatus" to "active",
                    "autoRenewEnabled" to true,
                    "subscriptionExpiresAt" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAutoRenewal(userId: String, autoRenewEnabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user renewal update." }
            db.collection("users").document(uid).update(
                mapOf(
                    "autoRenewEnabled" to autoRenewEnabled,
                    "subscriptionStatus" to if (autoRenewEnabled) "active" else "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPlayBillingSubscription(
        userId: String,
        purchase: ActivePlayPurchase
    ): Result<Unit> {
        val userPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user subscription record." }
            require(purchase.tier != SubscriptionTier.FREE) { "Free plan does not produce a Google Play receipt." }
            require(purchase.referenceId.matches(Regex("^[a-zA-Z0-9_\\-]{6,128}$"))) {
                "Invalid Google Play receipt reference."
            }

            val userRef = db.collection("users").document(uid)
            val paymentRef = userRef.collection("payments").document(purchase.referenceId)
            val existingReceiptSnap = paymentRef.get().await()

            val durationDays = if (purchase.cycle == BillingCycle.YEARLY) 365L else 30L
            val baseTime = purchase.purchaseTimeMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
            val expiresAt = Timestamp(Date(baseTime + durationDays * UserAccount.DAY_MILLIS))

            val claimRef = db.collection("referrals").document(uid)
            val claimSnap = claimRef.get().await()
            val shouldQualifyPendingReferral = claimSnap.exists() && claimSnap.getString("status") == "pending"
            val referrerUid = if (shouldQualifyPendingReferral) {
                claimSnap.getString("referrerUid")?.takeIf { it.isNotBlank() && it != uid }
            } else {
                null
            }
            val referrerExists = if (referrerUid != null) {
                db.collection("users").document(referrerUid).get().await().exists()
            } else {
                false
            }

            val safeCurrency = purchase.currency
                .trim()
                .uppercase()
                .takeIf { it.matches(Regex("^[A-Z]{3}$")) }
                ?: "NGN"
            val fallbackAmountKobo = purchase.tier.priceKobo(purchase.cycle).coerceAtLeast(0L)

            val userUpdates = buildMap<String, Any> {
                put("tier", purchase.tier.id)
                put("billingCycle", purchase.cycle.id)
                put("lastPaymentReference", purchase.referenceId)
                put("subscriptionStatus", if (purchase.isAutoRenewing) "active" else "cancelled")
                put("autoRenewEnabled", purchase.isAutoRenewing)
                put("subscriptionExpiresAt", expiresAt)
                if (shouldQualifyPendingReferral) {
                    put("referralQualified", true)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.update(userRef, userUpdates)

            if (!existingReceiptSnap.exists()) {
                val receiptPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("reference", purchase.referenceId)
                    put("tier", purchase.tier.id)
                    put("billingCycle", purchase.cycle.id)
                    put("amountKobo", fallbackAmountKobo)
                    put("amountMicros", purchase.amountMicros.coerceAtLeast(0L))
                    put("formattedAmount", purchase.formattedAmount.take(48))
                    put("currency", safeCurrency)
                    put("channel", "google_play")
                    put("productId", purchase.productId.take(80))
                    put("orderId", (purchase.orderId ?: "").take(100))
                    put("purchaseToken", purchase.purchaseToken.take(500))
                    put("status", "success")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(paymentRef, receiptPayload)
            }

            if (shouldQualifyPendingReferral) {
                batch.update(
                    claimRef,
                    mapOf(
                        "status" to "subscribed",
                        "subscribedTier" to purchase.tier.id,
                        "qualifiedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (referrerUid != null && referrerExists) {
                    batch.update(
                        db.collection("users").document(referrerUid),
                        mapOf(
                            "referralCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    suspend fun qualifyPendingReferralIfSubscribed(
        userId: String,
        account: UserAccount
    ): Result<Boolean> {
        val path = "referrals/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user referral qualification." }
            if (!account.isPaidPlan ||
                account.subscriptionStatus != "active" ||
                account.isSuspended ||
                account.referredByUid.isNullOrBlank() ||
                account.referralQualified
            ) {
                return Result.success(false)
            }

            val claimRef = db.collection("referrals").document(uid)
            val claimSnap = claimRef.get().await()
            if (!claimSnap.exists() || claimSnap.getString("status") != "pending") {
                return Result.success(false)
            }

            val referrerUid = claimSnap.getString("referrerUid")?.takeIf { it.isNotBlank() && it != uid }
            val referrerExists = if (referrerUid != null) {
                db.collection("users").document(referrerUid).get().await().exists()
            } else {
                false
            }

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "referralQualified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                claimRef,
                mapOf(
                    "status" to "subscribed",
                    "subscribedTier" to account.subscriptionTier.id,
                    "qualifiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (referrerUid != null && referrerExists) {
                batch.update(
                    db.collection("users").document(referrerUid),
                    mapOf(
                        "referralCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordBatchProcessed(
        userId: String,
        currentAccount: UserAccount?,
        filter: FilterPreset,
        strengthPercent: Int,
        adjustments: FilterAdjustments,
        filenameTemplate: FilenameTemplate,
        watermarkEnabled: Boolean,
        photoCount: Int,
        fullResolution: Boolean,
        photoNames: List<String>
    ): Result<String> {
        val userDocPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user batch record." }
            require(photoCount in 1..500) { "Photo count out of allowed range." }

            val userRef = db.collection("users").document(uid)
            val historyRef = userRef.collection("history").document()

            val weekExpired = currentAccount?.isWeekExpired() ?: true
            val nextWeeklyCount = if (weekExpired) {
                photoCount.toLong()
            } else {
                (currentAccount?.weeklyUsedCount ?: 0L) + photoCount.toLong()
            }
            val nextWeekStartedAt: Any = if (weekExpired || currentAccount?.weekStartedAt == null) {
                FieldValue.serverTimestamp()
            } else {
                currentAccount.weekStartedAt
            }

            val safeNames = photoNames.take(50).map { it.take(80) }
            val historyPayload = mapOf(
                "userId" to uid,
                "filterName" to filter.label,
                "strengthPercent" to strengthPercent.coerceIn(0, 100).toLong(),
                "exposure" to adjustments.exposure.coerceIn(-0.5f, 0.5f).toDouble(),
                "contrast" to adjustments.contrast.coerceIn(-0.4f, 0.4f).toDouble(),
                "warmth" to adjustments.warmth.coerceIn(-0.5f, 0.5f).toDouble(),
                "saturation" to adjustments.saturation.coerceIn(-0.5f, 0.5f).toDouble(),
                "vignette" to adjustments.vignette.coerceIn(0f, 0.8f).toDouble(),
                "filenameTemplate" to filenameTemplate.id,
                "watermarkEnabled" to watermarkEnabled,
                "photoCount" to photoCount.toLong(),
                "fullResolution" to fullResolution,
                "exportAction" to "processed",
                "photoNames" to safeNames,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "weeklyUsedCount" to nextWeeklyCount,
                    "weekStartedAt" to nextWeekStartedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(historyRef, historyPayload)
            batch.commit().await()

            Result.success(historyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(e)
        }
    }

    suspend fun updateHistoryExportAction(
        userId: String,
        historyId: String,
        exportAction: String
    ): Result<Unit> {
        val path = "users/$userId/history/$historyId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user history update." }
            require(historyId.isNotBlank()) { "History ID must not be blank." }
            require(exportAction in setOf("processed", "gallery", "zip")) { "Invalid export action." }

            db.collection("users").document(uid)
                .collection("history").document(historyId)
                .update(
                    mapOf(
                        "exportAction" to exportAction,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(userId: String, historyId: String): Result<Unit> {
        val path = "users/$userId/history/$historyId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user history delete." }
            require(historyId.isNotBlank()) { "History ID must not be blank." }
            db.collection("users").document(uid)
                .collection("history").document(historyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_ADMIN_EMAIL = "Simmyt3r@gmail.com"
        private val userEnsureMutexes = ConcurrentHashMap<String, Mutex>()

        private fun ensureUserMutex(uid: String): Mutex =
            userEnsureMutexes.getOrPut(uid) { Mutex() }
    }
}
