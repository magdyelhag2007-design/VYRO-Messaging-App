package com.example.data.repository

import com.example.core.OperationType
import com.example.core.VyroValidation
import com.example.core.handleFirestoreError
import com.example.domain.model.CallLog
import com.example.domain.model.CallSessionState
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.IceCandidateRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Real-time Firestore signaling repository for WebRTC 1-to-1 calls.
 * Security rules enforce friends-only initiation, mutual block checks, caller/callee SDP isolation,
 * and participant-only ICE candidate exchange.
 */
class CallSignalingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing call signaling.")

    fun observeCall(callId: String): Flow<CallLog?> = flow {
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(CallLog::class.java, estimate) else null
                }
                .catch { error ->
                    logIfActive(error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeIncomingRingingCalls(myUid: String): Flow<List<CallLog>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", myUid)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(CallLog::class.java, estimate)
                        .filter { call ->
                            call.calleeUid == myUid &&
                                call.sessionStateEnum() == CallSessionState.RINGING &&
                                !VyroValidation.isCallSessionStale(call.state, call.createdAt, call.updatedAt, now)
                        }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRemoteCandidates(callId: String, myUid: String): Flow<List<IceCandidateRecord>> = flow {
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .snapshots()
                .map { snap ->
                    snap.toObjects(IceCandidateRecord::class.java, estimate)
                        .filter { it.senderUid != myUid }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createCallSession(
        me: UserAccount,
        peerUid: String,
        peerDisplayName: String,
        peerUsername: String,
        peerAvatarColor: String,
        type: CallType,
        offerSdp: String? = null
    ): Result<String> {
        val path = "calls"
        return try {
            val uid = requireUserId()
            require(uid != peerUid) { "Cannot call yourself" }
            val callRef = db.collection("calls").document()
            val callId = callRef.id
            val batch = db.batch()
            val data = mutableMapOf<String, Any>(
                "callerUid" to uid,
                "calleeUid" to peerUid,
                "participantUids" to listOf(uid, peerUid).sorted(),
                "callerDisplayName" to me.displayName.take(60),
                "callerUsername" to VyroValidation.normalizeUsername(me.username),
                "callerAvatarColor" to me.avatarColor,
                "peerDisplayName" to peerDisplayName.take(60),
                "peerUsername" to VyroValidation.normalizeUsername(peerUsername),
                "peerAvatarColor" to peerAvatarColor,
                "type" to type.name,
                "status" to CallStatus.OUTGOING.name,
                "state" to CallSessionState.RINGING.name,
                "durationSec" to 0L,
                "hasVideo" to (type == CallType.VIDEO),
                "updatedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!offerSdp.isNullOrBlank() && VyroValidation.isValidSdp(offerSdp)) {
                data["offerSdp"] = offerSdp
            }
            batch.set(callRef, data)

            // Canonical INCOMING_CALL notification (deduplicated by call_in_{callId})
            val notifRef = db.collection("users").document(peerUid)
                .collection("notifications").document("call_in_$callId")
            batch.set(
                notifRef,
                mapOf(
                    "type" to NotificationType.INCOMING_CALL.name,
                    "actorUid" to uid,
                    "actorUsername" to VyroValidation.normalizeUsername(me.username),
                    "actorDisplayName" to me.displayName.take(60),
                    "actorAvatarColor" to me.avatarColor,
                    "requestId" to callId,
                    "preview" to type.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishOffer(callId: String, offerSdp: String): Result<Unit> {
        if (!VyroValidation.isValidSdp(offerSdp)) return Result.failure(IllegalArgumentException("Invalid offer SDP"))
        return updateCallFields(
            callId,
            mapOf(
                "offerSdp" to offerSdp,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
    }

    suspend fun acceptCall(callId: String, answerSdp: String? = null): Result<Unit> {
        val fields = mutableMapOf<String, Any>(
            "state" to CallSessionState.ACCEPTED.name,
            "answeredAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!answerSdp.isNullOrBlank() && VyroValidation.isValidSdp(answerSdp)) {
            fields["answerSdp"] = answerSdp
        }
        return updateCallFields(callId, fields)
    }

    suspend fun publishAnswer(callId: String, answerSdp: String): Result<Unit> {
        if (!VyroValidation.isValidSdp(answerSdp)) return Result.failure(IllegalArgumentException("Invalid answer SDP"))
        return updateCallFields(
            callId,
            mapOf(
                "answerSdp" to answerSdp,
                "state" to CallSessionState.CONNECTING.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
    }

    suspend fun updateCallState(
        callId: String,
        state: CallSessionState,
        mediaError: String? = null
    ): Result<Unit> {
        val fields = mutableMapOf<String, Any>(
            "state" to state.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!mediaError.isNullOrBlank()) {
            fields["mediaError"] = mediaError.take(160)
        }
        return updateCallFields(callId, fields)
    }

    suspend fun rejectCall(callId: String, callerUid: String, me: UserAccount): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("calls").document(callId),
                mapOf(
                    "state" to CallSessionState.REJECTED.name,
                    "status" to CallStatus.REJECTED.name,
                    "endedByUid" to uid,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "durationSec" to 0L
                )
            )
            batch.set(
                db.collection("users").document(callerUid)
                    .collection("notifications").document("call_end_$callId"),
                mapOf(
                    "type" to NotificationType.CALL_ENDED.name,
                    "actorUid" to uid,
                    "actorUsername" to VyroValidation.normalizeUsername(me.username),
                    "actorDisplayName" to me.displayName.take(60),
                    "actorAvatarColor" to me.avatarColor,
                    "requestId" to callId,
                    "preview" to "REJECTED",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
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

    suspend fun endOrMissCall(
        callId: String,
        peerUid: String,
        me: UserAccount,
        durationSec: Long,
        wasMissed: Boolean,
        wasFailed: Boolean = false,
        mediaError: String? = null
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val safeDuration = durationSec.coerceIn(0L, 86400L)
            val finalState = when {
                wasFailed -> CallSessionState.FAILED
                wasMissed -> CallSessionState.MISSED
                else -> CallSessionState.ENDED
            }
            val finalStatus = when {
                wasMissed -> CallStatus.MISSED
                safeDuration >= 1L -> CallStatus.COMPLETED
                else -> CallStatus.MISSED
            }
            val fields = mutableMapOf<String, Any>(
                "state" to finalState.name,
                "status" to finalStatus.name,
                "durationSec" to safeDuration,
                "endedByUid" to uid,
                "endedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!mediaError.isNullOrBlank()) {
                fields["mediaError"] = mediaError.take(160)
            }
            val batch = db.batch()
            batch.update(db.collection("calls").document(callId), fields)
            if (peerUid.isNotBlank() && peerUid != uid) {
                val notifType = if (finalStatus == CallStatus.MISSED) {
                    NotificationType.MISSED_CALL
                } else {
                    NotificationType.CALL_ENDED
                }
                val prefix = if (notifType == NotificationType.MISSED_CALL) "call_miss_" else "call_end_"
                batch.set(
                    db.collection("users").document(peerUid)
                        .collection("notifications").document("$prefix$callId"),
                    mapOf(
                        "type" to notifType.name,
                        "actorUid" to uid,
                        "actorUsername" to VyroValidation.normalizeUsername(me.username),
                        "actorDisplayName" to me.displayName.take(60),
                        "actorAvatarColor" to me.avatarColor,
                        "requestId" to callId,
                        "preview" to finalState.name,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        role: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        if (!VyroValidation.isValidIceCandidate(sdpMid, sdpMLineIndex, candidate)) {
            return Result.failure(IllegalArgumentException("Invalid ICE candidate"))
        }
        val path = "calls/$callId/candidates"
        return try {
            val uid = requireUserId()
            db.collection("calls").document(callId).collection("candidates")
                .add(
                    mapOf(
                        "senderUid" to uid,
                        "role" to role,
                        "sdpMid" to sdpMid.take(64),
                        "sdpMLineIndex" to sdpMLineIndex,
                        "candidate" to candidate.take(VyroValidation.MAX_ICE_CANDIDATE_LENGTH),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cleanupCandidates(callId: String) {
        try {
            val snap = db.collection("calls").document(callId).collection("candidates").limit(100).get().await()
            if (snap.isEmpty) return
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    suspend fun cleanupStaleCalls(myUid: String): Result<Int> {
        return try {
            val snap = db.collection("calls")
                .whereArrayContains("participantUids", myUid)
                .get()
                .await()
            val now = System.currentTimeMillis()
            val stale = snap.toObjects(CallLog::class.java, estimate).filter { call ->
                call.id.isNotBlank() && VyroValidation.isCallSessionStale(call.state, call.createdAt, call.updatedAt, now)
            }
            if (stale.isEmpty()) return Result.success(0)
            val batch = db.batch()
            stale.take(20).forEach { call ->
                batch.update(
                    db.collection("calls").document(call.id),
                    mapOf(
                        "state" to CallSessionState.MISSED.name,
                        "status" to CallStatus.MISSED.name,
                        "endedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(stale.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun updateCallFields(callId: String, fields: Map<String, Any>): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(fields).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logIfActive(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        handleFirestoreError(firestoreError ?: error, op, path)
    }
}
