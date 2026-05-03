package com.kreedaankana.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.kreedaankana.data.local.dao.*
import com.kreedaankana.data.local.entities.*
import com.kreedaankana.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val message: String) : Result<Nothing>()
    object Loading : Result<Nothing>()
}

@Singleton
class KreedaRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val teamDao: TeamDao,
    private val slotDao: SlotDao,
    private val challengeDao: ChallengeDao,
    private val matchResultDao: MatchResultDao
) {
    private val TAG = "KreedaRepository"
    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val teamsCol      get() = firestore.collection("teams")
    private val slotsCol      get() = firestore.collection("slots")
    private val challengesCol get() = firestore.collection("challenges")
    private val resultsCol    get() = firestore.collection("results")

    private suspend fun <T> tryFirebase(block: suspend () -> T): T? =
        withTimeoutOrNull(5_000L) {
            try { block() } catch (e: Exception) {
                Log.w(TAG, "Firebase unavailable: ${e.message}")
                null
            }
        }

    // ── Teams ─────────────────────────────────────────────────────────────────

    suspend fun createTeam(team: Team): Result<Team> {
        return try {
            val localId = UUID.randomUUID().toString()
            val withId  = team.copy(id = localId)
            teamDao.insertTeam(withId.toEntity())
            bgScope.launch { tryFirebase { teamsCol.document(localId).set(withId).await() } }
            Result.Success(withId)
        } catch (e: Exception) {
            Log.e(TAG, "createTeam", e)
            Result.Error(e.message ?: "Failed to create team")
        }
    }

    /** Get a single team by ID from Firestore (for profile display) */
    suspend fun getTeamById(teamId: String): Team? {
        return try {
            val local = teamDao.getTeamById(teamId)
            // Also try live from firebase
            val snap = tryFirebase { teamsCol.document(teamId).get().await() }
            val remote = snap?.toObject(Team::class.java)
            if (remote != null) {
                teamDao.insertTeam(remote.toEntity())
                remote
            } else {
                local?.toModel()
            }
        } catch (e: Exception) { null }
    }

    /**
     * Real-time Firestore listener for teams — updates Room DB whenever
     * the server pushes a change, so all devices see live rankings.
     */
    fun observeTeams(): Flow<List<Team>> = callbackFlow {
        // Seed from local Room immediately
        bgScope.launch {
            teamDao.getAllTeams().collect { local ->
                trySend(local.map { it.toModel() })
            }
        }

        // Real-time Firestore listener
        val reg: ListenerRegistration = teamsCol
            .orderBy("wins", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "Teams listener error", err); return@addSnapshotListener }
                val teams = snap?.documents?.mapNotNull { it.toObject(Team::class.java) } ?: return@addSnapshotListener
                bgScope.launch {
                    if (teams.isNotEmpty()) {
                        teamDao.clearAll()
                        teamDao.insertAll(teams.map { it.toEntity() })
                    }
                    trySend(teams)
                }
            }
        awaitClose { reg.remove() }
    }.conflate()

    // ── Slots ─────────────────────────────────────────────────────────────────

    suspend fun bookSlot(slot: Slot, teamId: String, teamName: String, village: String): Result<Slot> {
        return try {
            val slotId = "${slot.date}_${slot.startTime}_${slot.sport}"
            val existing = slotDao.getSlotById(slotId)
            if (existing != null && existing.status == SlotStatus.BOOKED.name) {
                return Result.Error("This slot is already booked by ${existing.teamName}!")
            }
            val booked = slot.copy(
                id = slotId, status = SlotStatus.BOOKED.name,
                teamId = teamId, teamName = teamName, village = village
            )
            slotDao.insertSlot(booked.toEntity())
            bgScope.launch {
                tryFirebase {
                    firestore.runTransaction { tx ->
                        val snap = tx.get(slotsCol.document(slotId))
                        val remote = snap.toObject(Slot::class.java)
                        if (remote != null && remote.status == SlotStatus.BOOKED.name && remote.teamId != teamId)
                            throw Exception("Conflict on server")
                        tx.set(slotsCol.document(slotId), booked)
                    }.await()
                }
            }
            Result.Success(booked)
        } catch (e: Exception) {
            Log.e(TAG, "bookSlot", e)
            Result.Error(e.message ?: "Booking failed")
        }
    }

    fun observeSlots(fromDate: String): Flow<List<Slot>> = callbackFlow {
        bgScope.launch {
            slotDao.getSlotsFromDate(fromDate).collect { local ->
                trySend(local.map { it.toModel() })
            }
        }

        val reg = slotsCol
            .whereGreaterThanOrEqualTo("date", fromDate)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val slots = snap?.documents?.mapNotNull { it.toObject(Slot::class.java) } ?: return@addSnapshotListener
                bgScope.launch {
                    slotDao.insertAll(slots.map { it.toEntity() })
                    trySend(slots)
                }
            }
        awaitClose { reg.remove() }
    }.conflate()

    // ── Challenges ────────────────────────────────────────────────────────────

    suspend fun postChallenge(challenge: Challenge): Result<Challenge> {
        return try {
            val localId = UUID.randomUUID().toString()
            val withId  = challenge.copy(id = localId)
            challengeDao.insertChallenge(withId.toEntity())
            bgScope.launch { tryFirebase { challengesCol.document(localId).set(withId).await() } }
            Result.Success(withId)
        } catch (e: Exception) {
            Log.e(TAG, "postChallenge", e)
            Result.Error(e.message ?: "Failed to post challenge")
        }
    }

    suspend fun acceptChallenge(
        challengeId: String, acceptorTeamId: String, acceptorTeamName: String
    ): Result<Unit> {
        return try {
            val existing = challengeDao.getChallengeById(challengeId)
            if (existing != null) {
                challengeDao.insertChallenge(
                    existing.copy(
                        status = ChallengeStatus.ACCEPTED.name,
                        acceptorTeamId = acceptorTeamId,
                        acceptorTeamName = acceptorTeamName
                    )
                )
            }
            bgScope.launch {
                tryFirebase {
                    challengesCol.document(challengeId).update(
                        mapOf("status" to ChallengeStatus.ACCEPTED.name,
                              "acceptorTeamId" to acceptorTeamId,
                              "acceptorTeamName" to acceptorTeamName)
                    ).await()
                }
            }
            Result.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "acceptChallenge", e)
            Result.Error(e.message ?: "Failed to accept challenge")
        }
    }

    fun observeChallenges(): Flow<List<Challenge>> = callbackFlow {
        bgScope.launch {
            challengeDao.getOpenChallenges().collect { local ->
                trySend(local.map { it.toModel() })
            }
        }

        val reg = challengesCol
            .whereEqualTo("status", ChallengeStatus.OPEN.name)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val list = snap?.documents?.mapNotNull { it.toObject(Challenge::class.java) } ?: return@addSnapshotListener
                bgScope.launch {
                    if (list.isNotEmpty()) { challengeDao.clearAll(); challengeDao.insertAll(list.map { it.toEntity() }) }
                    trySend(list)
                }
            }
        awaitClose { reg.remove() }
    }.conflate()

    // ── Results ───────────────────────────────────────────────────────────────

    suspend fun postResult(result: MatchResult): Result<MatchResult> {
        return try {
            val localId = UUID.randomUUID().toString()
            val withId  = result.copy(id = localId)
            matchResultDao.insertResult(withId.toEntity())
            bgScope.launch {
                tryFirebase {
                    resultsCol.document(localId).set(withId).await()
                    if (withId.isDraw) {
                        // Both teams get a draw
                        if (withId.team1Id.isNotEmpty())
                            teamsCol.document(withId.team1Id)
                                .update("draws", com.google.firebase.firestore.FieldValue.increment(1)).await()
                        if (withId.team2Id.isNotEmpty())
                            teamsCol.document(withId.team2Id)
                                .update("draws", com.google.firebase.firestore.FieldValue.increment(1)).await()
                    } else if (withId.winnerId.isNotEmpty()) {
                        val loserId = if (withId.winnerId == withId.team1Id) withId.team2Id else withId.team1Id
                        teamsCol.document(withId.winnerId)
                            .update("wins", com.google.firebase.firestore.FieldValue.increment(1)).await()
                        if (loserId.isNotEmpty())
                            teamsCol.document(loserId)
                                .update("losses", com.google.firebase.firestore.FieldValue.increment(1)).await()
                    }
                }
            }
            Result.Success(withId)
        } catch (e: Exception) {
            Log.e(TAG, "postResult", e)
            Result.Error(e.message ?: "Failed to post result")
        }
    }

    fun observeResults(): Flow<List<MatchResult>> = callbackFlow {
        bgScope.launch {
            matchResultDao.getRecentResults().collect { local ->
                trySend(local.map { it.toModel() })
            }
        }

        val reg = resultsCol
            .orderBy("postedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val list = snap?.documents?.mapNotNull { it.toObject(MatchResult::class.java) } ?: return@addSnapshotListener
                bgScope.launch {
                    if (list.isNotEmpty()) { matchResultDao.clearAll(); matchResultDao.insertAll(list.map { it.toEntity() }) }
                    trySend(list)
                }
            }
        awaitClose { reg.remove() }
    }.conflate()
}

// ── Extension mappers ─────────────────────────────────────────────────────────

fun Team.toEntity() = TeamEntity(id = id, name = name, captainName = captainName,
    captainPhone = captainPhone, village = village, sport = sport, wins = wins, losses = losses, draws = draws)

fun TeamEntity.toModel() = Team(id = id, name = name, captainName = captainName,
    captainPhone = captainPhone, village = village, sport = sport, wins = wins, losses = losses, draws = draws)

fun Slot.toEntity() = SlotEntity(id = id, date = date, startTime = startTime, endTime = endTime,
    sport = sport, status = status, teamId = teamId, teamName = teamName, village = village)

fun SlotEntity.toModel() = Slot(id = id, date = date, startTime = startTime, endTime = endTime,
    sport = sport, status = status, teamId = teamId, teamName = teamName, village = village)

fun Challenge.toEntity() = ChallengeEntity(id = id, challengerTeamId = challengerTeamId,
    challengerTeamName = challengerTeamName, challengerVillage = challengerVillage, sport = sport,
    date = date, startTime = startTime, endTime = endTime, caption = caption, status = status,
    acceptorTeamId = acceptorTeamId, acceptorTeamName = acceptorTeamName)

fun ChallengeEntity.toModel() = Challenge(id = id, challengerTeamId = challengerTeamId,
    challengerTeamName = challengerTeamName, challengerVillage = challengerVillage, sport = sport,
    date = date, startTime = startTime, endTime = endTime, caption = caption, status = status,
    acceptorTeamId = acceptorTeamId, acceptorTeamName = acceptorTeamName)

fun MatchResult.toEntity() = MatchResultEntity(id = id, team1Name = team1Name,
    team1Village = team1Village, team1Score = team1Score, team2Name = team2Name,
    team2Village = team2Village, team2Score = team2Score, sport = sport, date = date,
    winnerName = winnerName, isDraw = isDraw)

fun MatchResultEntity.toModel() = MatchResult(id = id, team1Name = team1Name,
    team1Village = team1Village, team1Score = team1Score, team2Name = team2Name,
    team2Village = team2Village, team2Score = team2Score, sport = sport, date = date,
    winnerName = winnerName, isDraw = isDraw)
