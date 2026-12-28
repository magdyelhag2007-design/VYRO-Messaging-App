package com.example.data.repository

import com.example.core.VyroValidation
import com.example.domain.model.AbuseReport
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminAuditAction
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AdminErrorLog
import com.example.domain.model.NotificationType
import com.example.domain.model.OwnerDashboardStats
import com.example.domain.model.UserAccount
import com.example.domain.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * OWNER-only repository. Every read and mutation here is independently enforced
 * on the server by isVerifiedOwner() in firestore.rules (email == magdyelhajj@gmail.com
 * AND email_verified == true). Never grants access to private message contents.
 */
class OwnerAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun isVerifiedOwnerSession(): Boolean {
        val user = auth.currentUser ?: return false
        return VyroValidation.isOwnerIdentity(
            email = user.email,
            emailVerified = user.isEmailVerified
        )
    }

    private fun requireVerifiedOwner(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw SecurityException("Not authenticated")
        if (!VyroValidation.isOwnerIdentity(user.email, user.isEmailVerified)) {
            throw SecurityException("OWNER privileges required")
        }
        return user.uid to VyroValidation.RESERVED_OWNER_EMAIL
    }

    fun observeAllUsers(): Flow<List<UserAccount>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserAccount::class.java, estimate)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { throw it }
        )
    }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("admin_audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(AdminAuditLog::class.java, estimate) }
                .catch { throw it }
        )
    }

    fun observeReports(): Flow<List<AbuseReport>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(AbuseReport::class.java, estimate) }
                .catch { throw it }
        )
    }

    fun observeErrorLogs(): Flow<List<AdminErrorLog>> = flow {
        requireVerifiedOwner()
        emitAll(
            db.collection("admin_error_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(AdminErrorLog::class.java, estimate) }
                .catch { throw it }
        )
    }

    /**
     * Reads privacy-safe aggregate counts from /group_stats and /conversation_stats ONLY.
     * Never queries /conversations or /groups or message subcollections.
     */
    suspend fun fetchPrivacySafeCounts(): Result<Pair<Int, Int>> {
        return try {
            requireVerifiedOwner()
            val groupsCount = db.collection("group_stats").get().await().size()
            val convsCount = db.collection("conversation_stats").get().await().size()
            Result.success(groupsCount to convsCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setUserVerified(
        target: UserAccount,
        verified: Boolean,
        reason: String
    ): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireVerifiedOwner()
            val targetUid = target.userId.ifBlank { target.id }
            require(targetUid.isNotBlank()) { "Missing target UID" }
            val safeReason = reason.trim().take(VyroValidation.MAX_ADMIN_REASON_LENGTH)
                .ifBlank { if (verified) "Official verification granted" else "Verification revoked" }
            val action = if (verified) AdminAuditAction.VERIFY_USER else AdminAuditAction.UNVERIFY_USER
            val logRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("public_profiles").document(targetUid),
                mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
            )
            if (target.username.isNotBlank()) {
                batch.update(
                    db.collection("usernames").document(target.username),
                    mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.set(
                logRef,
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to action.name,
                    "targetUid" to targetUid,
                    "targetUsername" to target.username.take(30),
                    "reason" to safeReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setAccountStatus(
        target: UserAccount,
        newStatus: AccountStatus,
        reason: String
    ): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireVerifiedOwner()
            val targetUid = target.userId.ifBlank { target.id }
            require(targetUid.isNotBlank()) { "Missing target UID" }
            if (targetUid == adminUid) {
                return Result.failure(IllegalArgumentException("OWNER account cannot disable or ban itself"))
            }
            if (target.roleEnum() == UserRole.OWNER) {
                return Result.failure(IllegalArgumentException("Cannot alter OWNER account status"))
            }
            val safeReason = reason.trim().take(VyroValidation.MAX_ADMIN_REASON_LENGTH)
                .ifBlank { "Administrative status change: ${newStatus.name}" }
            val previous = target.accountStatusEnum()
            val action = when {
                newStatus == AccountStatus.DISABLED -> AdminAuditAction.DISABLE_USER
                newStatus == AccountStatus.BANNED -> AdminAuditAction.BAN_USER
                previous == AccountStatus.BANNED -> AdminAuditAction.UNBAN_USER
                else -> AdminAuditAction.ENABLE_USER
            }
            val logRef = db.collection("admin_audit_logs").document()

            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf(
                    "accountStatus" to newStatus.name,
                    "statusReason" to safeReason,
                    "statusUpdatedAt" to FieldValue.serverTimestamp(),
                    "statusUpdatedByUid" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to action.name,
                    "targetUid" to targetUid,
                    "targetUsername" to target.username.take(30),
                    "reason" to safeReason,
                    "details" to "${previous.name} -> ${newStatus.name}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendAdminNotice(
        target: UserAccount,
        adminAccount: UserAccount,
        noticeText: String
    ): Result<Unit> {
        return try {
            val (adminUid, adminEmail) = requireVerifiedOwner()
            val targetUid = target.userId.ifBlank { target.id }
            val cleanText = noticeText.trim().take(VyroValidation.MAX_ADMIN_NOTICE_LENGTH)
            require(targetUid.isNotBlank() && targetUid != adminUid) { "Invalid notice recipient" }
            require(cleanText.isNotEmpty()) { "Notice message cannot be empty" }

            val logRef = db.collection("admin_audit_logs").document()
            val logId = logRef.id
            val notifRef = db.collection("users")
                .document(targetUid)
                .collection("notifications")
                .document("admin_$logId")

            val batch = db.batch()
            batch.set(
                logRef,
                mapOf(
                    "adminUid" to adminUid,
                    "adminEmail" to adminEmail,
                    "action" to AdminAuditAction.ADMIN_NOTICE.name,
                    "targetUid" to targetUid,
                    "targetUsername" to target.username.take(30),
                    "reason" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "type" to NotificationType.ADMIN_NOTICE.name,
                    "actorUid" to adminUid,
                    "actorUsername" to adminAccount.username.ifBlank { "vyro_owner" },
                    "actorDisplayName" to adminAccount.displayName.ifBlank { "VYRO" }.take(60),
                    "actorAvatarColor" to adminAccount.avatarColor.ifBlank { "#009E66" },
                    "requestId" to logId,
                    "preview" to cleanText,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logSanitizedError(
        category: String,
        rawMessage: String,
        screen: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val cleanMessage = VyroValidation.sanitizeErrorLogMessage(rawMessage)
        if (cleanMessage.isBlank()) return
        try {
            db.collection("admin_error_logs").add(
                mapOf(
                    "reporterUid" to uid,
                    "category" to category.trim().take(40).ifBlank { "RUNTIME" },
                    "message" to cleanMessage,
                    "screen" to screen.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Best-effort diagnostic logging only; never interrupt UX.
        }
    }

    companion object {
        fun computeStats(
            users: List<UserAccount>,
            reportsCount: Int,
            groupsCount: Int,
            conversationsCount: Int,
            nowMs: Long = System.currentTimeMillis()
        ): OwnerDashboardStats {
            return OwnerDashboardStats(
                totalUsers = users.size,
                activeUsers = users.count { it.accountStatusEnum() == AccountStatus.ACTIVE },
                disabledUsers = users.count { it.accountStatusEnum() == AccountStatus.DISABLED },
                bannedUsers = users.count { it.accountStatusEnum() == AccountStatus.BANNED },
                verifiedUsers = users.count { it.verified },
                newUsersLast7Days = users.count { VyroValidation.isRecentUser(it.createdAt, nowMs) },
                totalGroups = groupsCount,
                totalConversations = conversationsCount,
                totalReports = reportsCount
            )
        }
    }
}
