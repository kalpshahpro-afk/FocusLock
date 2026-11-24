package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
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
import java.security.SecureRandom

class GroupsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val inviteAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyGroups(userId: String): Flow<List<StudyGroupDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "study_groups"
        emitAll(
            db.collection("study_groups")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyGroupDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGroup(groupId: String): Flow<StudyGroupDoc?> = flow {
        val uid = requireUserId()
        val path = "study_groups/$groupId"
        emitAll(
            db.collection("study_groups").document(groupId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        StudyGroupDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberDoc>> = flow {
        val uid = requireUserId()
        val path = "study_groups/$groupId/members"
        emitAll(
            db.collection("study_groups").document(groupId)
                .collection("members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupMemberDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        displayName: String,
        avatarEmoji: String,
        avatarColorHex: Long,
        verifiedDailyMinutes: Int,
        verifiedWeeklyMinutes: Int
    ): Result<Unit> {
        val trimmedName = displayName.trim().take(30)
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty"))
        }
        val cleanEmoji = avatarEmoji.trim().ifEmpty { "🦊" }.take(16)
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val existingSnap = userRef.get().await()
            val todayKey = DateKeys.todayKey()
            val weekKey = DateKeys.currentWeekKey()

            if (!existingSnap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to trimmedName,
                    "avatarEmoji" to cleanEmoji,
                    "avatarColorHex" to avatarColorHex,
                    "studyingActive" to false,
                    "activeSubjectTag" to "",
                    "activeMode" to "",
                    "sessionStartedEpochMs" to 0L,
                    "dailyDayKey" to todayKey,
                    "dailyMinutes" to verifiedDailyMinutes.coerceIn(0, 1440).toLong(),
                    "weeklyWeekKey" to weekKey,
                    "weeklyMinutes" to verifiedWeeklyMinutes.coerceIn(0, 10080).toLong(),
                    "joinedGroupIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(createPayload).await()
            } else {
                val existingProfile = existingSnap.toObject(
                    UserProfileDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                userRef.update(
                    mapOf(
                        "displayName" to trimmedName,
                        "avatarEmoji" to cleanEmoji,
                        "avatarColorHex" to avatarColorHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                // Fan out updated profile appearance to all joined groups
                existingProfile?.joinedGroupIds?.forEach { groupId ->
                    try {
                        db.collection("study_groups").document(groupId)
                            .collection("members").document(uid)
                            .update(
                                mapOf(
                                    "displayName" to trimmedName,
                                    "avatarEmoji" to cleanEmoji,
                                    "avatarColorHex" to avatarColorHex,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(
                            e,
                            OperationType.UPDATE,
                            "study_groups/$groupId/members/$uid"
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createStudyGroup(
        groupName: String,
        profile: UserProfileDoc,
        verifiedDailyMinutes: Int,
        verifiedWeeklyMinutes: Int
    ): Result<StudyGroupDoc> {
        val cleanName = groupName.trim().take(40)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Group name cannot be empty"))
        }
        return try {
            val uid = requireUserId()
            if (profile.joinedGroupIds.size >= 25) {
                return Result.failure(IllegalStateException("Maximum of 25 joined groups reached"))
            }

            // Generate a unique 6-character uppercase invite code
            var chosenCode: String? = null
            for (attempt in 0 until 6) {
                val candidate = generateInviteCode()
                val existingCode = db.collection("invite_codes").document(candidate).get().await()
                if (!existingCode.exists()) {
                    chosenCode = candidate
                    break
                }
            }
            val inviteCode = chosenCode
                ?: return Result.failure(IllegalStateException("Unable to generate unique invite code. Please try again."))

            val groupRef = db.collection("study_groups").document()
            val groupId = groupRef.id
            val inviteRef = db.collection("invite_codes").document(inviteCode)
            val memberRef = groupRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            val todayKey = DateKeys.todayKey()
            val weekKey = DateKeys.currentWeekKey()
            val safeDaily = verifiedDailyMinutes.coerceIn(0, 1440).toLong()
            val safeWeekly = verifiedWeeklyMinutes.coerceIn(0, 10080).toLong()

            val batch = db.batch()
            batch.set(
                groupRef,
                mapOf(
                    "name" to cleanName,
                    "inviteCode" to inviteCode,
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "memberCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "code" to inviteCode,
                    "groupId" to groupId,
                    "groupName" to cleanName,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "groupId" to groupId,
                    "displayName" to profile.displayName.take(30).ifEmpty { "Focus Member" },
                    "avatarEmoji" to profile.avatarEmoji.take(16).ifEmpty { "🦊" },
                    "avatarColorHex" to profile.avatarColorHex,
                    "studyingActive" to profile.studyingActive,
                    "activeSubjectTag" to profile.activeSubjectTag.take(30),
                    "activeMode" to profile.activeMode,
                    "sessionStartedEpochMs" to profile.sessionStartedEpochMs.coerceAtLeast(0L),
                    "dailyDayKey" to todayKey,
                    "dailyMinutes" to safeDaily,
                    "weeklyWeekKey" to weekKey,
                    "weeklyMinutes" to safeWeekly,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "joinedGroupIds" to FieldValue.arrayUnion(groupId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                StudyGroupDoc(
                    id = groupId,
                    name = cleanName,
                    inviteCode = inviteCode,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    memberCount = 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "study_groups")
            Result.failure(e)
        }
    }

    suspend fun joinGroupByInviteCode(
        rawCode: String,
        profile: UserProfileDoc,
        verifiedDailyMinutes: Int,
        verifiedWeeklyMinutes: Int
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        if (!Regex("^[A-Z0-9]{6}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character invite code"))
        }
        return try {
            val uid = requireUserId()
            if (profile.joinedGroupIds.size >= 25) {
                return Result.failure(IllegalStateException("Maximum of 25 joined groups reached"))
            }

            val inviteSnap = db.collection("invite_codes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No study group found for code $code"))
            }
            val groupId = inviteSnap.getString("groupId")
                ?: return Result.failure(IllegalStateException("Invalid invite code record"))

            if (groupId in profile.joinedGroupIds) {
                return Result.success(groupId)
            }

            val groupRef = db.collection("study_groups").document(groupId)
            val memberRef = groupRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            val todayKey = DateKeys.todayKey()
            val weekKey = DateKeys.currentWeekKey()
            val safeDaily = verifiedDailyMinutes.coerceIn(0, 1440).toLong()
            val safeWeekly = verifiedWeeklyMinutes.coerceIn(0, 10080).toLong()

            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "groupId" to groupId,
                    "displayName" to profile.displayName.take(30).ifEmpty { "Focus Member" },
                    "avatarEmoji" to profile.avatarEmoji.take(16).ifEmpty { "🦊" },
                    "avatarColorHex" to profile.avatarColorHex,
                    "studyingActive" to profile.studyingActive,
                    "activeSubjectTag" to profile.activeSubjectTag.take(30),
                    "activeMode" to profile.activeMode,
                    "sessionStartedEpochMs" to profile.sessionStartedEpochMs.coerceAtLeast(0L),
                    "dailyDayKey" to todayKey,
                    "dailyMinutes" to safeDaily,
                    "weeklyWeekKey" to weekKey,
                    "weeklyMinutes" to safeWeekly,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "joinedGroupIds" to FieldValue.arrayUnion(groupId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "invite_codes/$code")
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(group: StudyGroupDoc): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (group.ownerId == uid) {
                return Result.failure(IllegalStateException("Group owners can delete the group instead of leaving"))
            }
            val groupRef = db.collection("study_groups").document(group.id)
            val memberRef = groupRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "memberCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(memberRef)
            batch.update(
                userRef,
                mapOf(
                    "joinedGroupIds" to FieldValue.arrayRemove(group.id),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "study_groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(group: StudyGroupDoc): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (group.ownerId != uid) {
                return Result.failure(IllegalStateException("Only the group creator can delete this group"))
            }
            val groupRef = db.collection("study_groups").document(group.id)
            val membersSnap = groupRef.collection("members").get().await()
            val batch = db.batch()
            membersSnap.documents.forEach { memberDoc ->
                batch.delete(memberDoc.reference)
            }
            if (group.inviteCode.isNotBlank()) {
                batch.delete(db.collection("invite_codes").document(group.inviteCode))
            }
            batch.delete(groupRef)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "joinedGroupIds" to FieldValue.arrayRemove(group.id),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "study_groups/${group.id}")
            Result.failure(e)
        }
    }

    /**
     * Syncs live timer presence and verified Room daily/weekly minutes to Firestore.
     * Safe no-op when unauthenticated or before the user has created their social profile.
     */
    suspend fun syncLivePresenceAndStats(
        studyingActive: Boolean,
        subjectTag: String,
        mode: String,
        sessionStartedEpochMs: Long,
        verifiedDailyMinutes: Int,
        verifiedWeeklyMinutes: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return Result.success(Unit)

        val userPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) return Result.success(Unit)

            val profile = userSnap.toObject(
                UserProfileDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)

            val todayKey = DateKeys.todayKey()
            val weekKey = DateKeys.currentWeekKey()
            val safeMode = if (mode in setOf("", "POMODORO", "CUSTOM", "STOPWATCH")) mode else ""
            val payload = mapOf(
                "studyingActive" to studyingActive,
                "activeSubjectTag" to if (studyingActive) subjectTag.take(30) else "",
                "activeMode" to if (studyingActive) safeMode else "",
                "sessionStartedEpochMs" to if (studyingActive) sessionStartedEpochMs.coerceAtLeast(0L) else 0L,
                "dailyDayKey" to todayKey,
                "dailyMinutes" to verifiedDailyMinutes.coerceIn(0, 1440).toLong(),
                "weeklyWeekKey" to weekKey,
                "weeklyMinutes" to verifiedWeeklyMinutes.coerceIn(0, 10080).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            userRef.update(payload).await()

            profile.joinedGroupIds.forEach { groupId ->
                val memberPath = "study_groups/$groupId/members/$uid"
                try {
                    db.collection("study_groups").document(groupId)
                        .collection("members").document(uid)
                        .update(payload)
                        .await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, memberPath)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userPath)
            Result.failure(e)
        }
    }

    private fun generateInviteCode(): String {
        val chars = CharArray(6) {
            inviteAlphabet[secureRandom.nextInt(inviteAlphabet.length)]
        }
        return String(chars)
    }
}
