package com.example.sync

import android.content.Context
import com.example.R
import com.example.model.Corner
import com.example.model.MatchPhase
import com.example.model.MatchUiState
import com.example.model.TechniqueType
import com.google.firebase.Firebase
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
import java.security.SecureRandom
import java.util.UUID

class RingSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to use Ring Sync.")

    fun generateRingCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    fun phaseCode(phase: MatchPhase): String = when (phase) {
        MatchPhase.Ready -> "READY"
        MatchPhase.Running -> "RUNNING"
        MatchPhase.Paused -> "PAUSED"
        is MatchPhase.Resting -> "RESTING"
        is MatchPhase.RoundEnded -> "ROUND_ENDED"
        is MatchPhase.TiebreakerRequired -> "TIEBREAKER"
        is MatchPhase.MatchFinished -> "MATCH_FINISHED"
    }

    private fun sanitizeName(raw: String, fallback: String, maxLen: Int): String =
        raw.trim().ifBlank { fallback }.take(maxLen)

    suspend fun createRingSession(
        matchState: MatchUiState,
        consensusCount: Int = 2,
    ): Result<String> {
        var docPath = "rings"
        return try {
            val uid = requireUserId()
            var ringCode = generateRingCode()
            // Avoid unlikely collision
            repeat(3) {
                val snap = db.collection("rings").document(ringCode).get().await()
                if (!snap.exists()) return@repeat
                ringCode = generateRingCode()
            }
            val safeConsensus = if (consensusCount == 1) 1L else 2L
            val ringRef = db.collection("rings").document(ringCode)
            docPath = ringRef.path

            val payload = mapOf(
                "hostUid" to uid,
                "memberUids" to listOf(uid),
                "chungName" to sanitizeName(matchState.chungName, "CHUNG", 40),
                "hongName" to sanitizeName(matchState.hongName, "HONG", 40),
                "division" to sanitizeName(matchState.division, "Senior Sparring", 60),
                "chungScore" to matchState.chung.score.toLong().coerceIn(0L, 200L),
                "hongScore" to matchState.hong.score.toLong().coerceIn(0L, 200L),
                "chungGamJeoms" to matchState.chung.gamJeoms.toLong().coerceIn(0L, 20L),
                "hongGamJeoms" to matchState.hong.gamJeoms.toLong().coerceIn(0L, 20L),
                "chungRoundWins" to matchState.chungRoundWins.toLong().coerceIn(0L, 5L),
                "hongRoundWins" to matchState.hongRoundWins.toLong().coerceIn(0L, 5L),
                "currentRound" to matchState.currentRound.toLong().coerceIn(1L, 5L),
                "remainingMillis" to matchState.remainingMillis.coerceIn(0L, 600_000L),
                "pointGap" to matchState.rules.pointGap.toLong().coerceIn(0L, 50L),
                "spinningHeadPoints" to if (matchState.rules.spinningHeadPoints == 5) 5L else 6L,
                "consensusCount" to safeConsensus,
                "phase" to phaseCode(matchState.phase),
                "status" to "ACTIVE",
                "lastEventText" to "Ring $ringCode opened",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ringRef.set(payload).await()

            val memberRef = ringRef.collection("members").document(uid)
            val memberPayload = mapOf(
                "memberUid" to uid,
                "hostUid" to uid,
                "displayLabel" to "Center Host",
                "role" to RingRole.HOST.label,
                "seatNumber" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            memberRef.set(memberPayload).await()

            Result.success(ringCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRingSession(
        rawCode: String,
        role: RingRole,
        seatNumber: Int,
        label: String,
    ): Result<RingSession> {
        val code = rawCode.trim().uppercase()
        var docPath = "rings/$code"
        return try {
            val uid = requireUserId()
            require(code.length == 6 && code.matches(Regex("^[A-Z0-9]{6}$"))) {
                "Enter a valid 6-character Ring Code."
            }
            val ringRef = db.collection("rings").document(code)
            docPath = ringRef.path

            val snap = ringRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Ring $code not found."))
            }
            val session = snap.toObject(RingSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read ring $code."))
            if (session.status != "ACTIVE") {
                return Result.failure(IllegalStateException("Ring $code is already closed."))
            }

            if (uid !in session.memberUids) {
                ringRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            val safeLabel = sanitizeName(
                label,
                if (role == RingRole.JUDGE) "Judge $seatNumber" else "Display",
                40,
            )
            val memberRef = ringRef.collection("members").document(uid)
            val existingMember = try {
                memberRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingMember?.exists() == true) {
                memberRef.update(
                    mapOf(
                        "displayLabel" to safeLabel,
                        "role" to role.label,
                        "seatNumber" to seatNumber.toLong().coerceIn(0L, 4L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                memberRef.set(
                    mapOf(
                        "memberUid" to uid,
                        "hostUid" to session.hostUid,
                        "displayLabel" to safeLabel,
                        "role" to role.label,
                        "seatNumber" to seatNumber.toLong().coerceIn(0L, 4L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pushMatchState(
        ringCode: String,
        matchState: MatchUiState,
        consensusCount: Int,
        lastEventTextOverride: String? = null,
    ): Result<Unit> {
        val docPath = "rings/$ringCode"
        return try {
            requireUserId()
            val lastEvent = sanitizeName(
                lastEventTextOverride ?: matchState.currentEventLog?.description ?: matchState.statusBanner ?: "Live",
                "Live",
                160,
            )
            val payload = mapOf(
                "chungName" to sanitizeName(matchState.chungName, "CHUNG", 40),
                "hongName" to sanitizeName(matchState.hongName, "HONG", 40),
                "division" to sanitizeName(matchState.division, "Senior Sparring", 60),
                "chungScore" to matchState.chung.score.toLong().coerceIn(0L, 200L),
                "hongScore" to matchState.hong.score.toLong().coerceIn(0L, 200L),
                "chungGamJeoms" to matchState.chung.gamJeoms.toLong().coerceIn(0L, 20L),
                "hongGamJeoms" to matchState.hong.gamJeoms.toLong().coerceIn(0L, 20L),
                "chungRoundWins" to matchState.chungRoundWins.toLong().coerceIn(0L, 5L),
                "hongRoundWins" to matchState.hongRoundWins.toLong().coerceIn(0L, 5L),
                "currentRound" to matchState.currentRound.toLong().coerceIn(1L, 5L),
                "remainingMillis" to matchState.remainingMillis.coerceIn(0L, 600_000L),
                "pointGap" to matchState.rules.pointGap.toLong().coerceIn(0L, 50L),
                "spinningHeadPoints" to if (matchState.rules.spinningHeadPoints == 5) 5L else 6L,
                "consensusCount" to if (consensusCount == 1) 1L else 2L,
                "phase" to phaseCode(matchState.phase),
                "status" to "ACTIVE",
                "lastEventText" to lastEvent,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("rings").document(ringCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun closeRing(ringCode: String): Result<Unit> {
        val docPath = "rings/$ringCode"
        return try {
            requireUserId()
            db.collection("rings").document(ringCode).update(
                mapOf(
                    "status" to "CLOSED",
                    "lastEventText" to "Ring closed by host",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveRing(ringCode: String): Result<Unit> {
        val docPath = "rings/$ringCode"
        return try {
            val uid = requireUserId()
            val ringRef = db.collection("rings").document(ringCode)
            val snap = ringRef.get().await()
            val session = snap.toObject(RingSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (session != null && uid != session.hostUid && uid in session.memberUids) {
                ringRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            ringRef.collection("members").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitJudgeVote(
        ringCode: String,
        hostUid: String,
        judgeLabel: String,
        corner: Corner,
        technique: TechniqueType,
        roundNumber: Int,
    ): Result<String> {
        val voteId = "v_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docPath = "rings/$ringCode/votes/$voteId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "judgeUid" to uid,
                "hostUid" to hostUid,
                "judgeLabel" to sanitizeName(judgeLabel, "J1", 30),
                "corner" to corner.name,
                "technique" to technique.name,
                "roundNumber" to roundNumber.toLong().coerceIn(1L, 5L),
                "clientEpochMs" to System.currentTimeMillis(),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.document(docPath).set(payload).await()
            Result.success(voteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVoteStatus(
        ringCode: String,
        voteId: String,
        status: String,
    ): Result<Unit> {
        val docPath = "rings/$ringCode/votes/$voteId"
        return try {
            requireUserId()
            db.document(docPath).update(mapOf("status" to status)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeRing(ringCode: String): Flow<RingSession?> = flow {
        val uid = requireUserId()
        val path = "rings/$ringCode"
        emitAll(
            db.collection("rings").document(ringCode)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(RingSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeMembersAsHost(ringCode: String, hostUid: String): Flow<List<RingMember>> = flow {
        val uid = requireUserId()
        val path = "rings/$ringCode/members"
        emitAll(
            db.collection("rings").document(ringCode).collection("members")
                .whereEqualTo("hostUid", hostUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RingMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatNumber }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeVotesAsHost(ringCode: String, hostUid: String): Flow<List<JudgeVote>> = flow {
        val uid = requireUserId()
        val path = "rings/$ringCode/votes"
        emitAll(
            db.collection("rings").document(ringCode).collection("votes")
                .whereEqualTo("hostUid", hostUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(JudgeVote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                        .sortedByDescending { it.clientEpochMs }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }
}
