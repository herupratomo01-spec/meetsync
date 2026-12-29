package com.example.data.repository

import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.Team
import com.example.data.model.TeamMember
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class MeetSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val allowedCategories = setOf("Strategy", "Sprint", "Client", "Sync", "Retrospective")
    private val allowedPriorities = setOf("HIGH", "MEDIUM", "LOW")
    private val allowedStatuses = setOf("TODO", "IN_PROGRESS", "UNDER_REVIEW", "COMPLETED")
    private val allowedNotifTypes = setOf("DEADLINE", "TASK_UPDATE", "CALENDAR_SYNC", "TEAM_ALERT")

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun buildInitials(name: String): String {
        val cleaned = name.trim().split(Regex("\\s+")).mapNotNull { it.firstOrNull()?.uppercaseChar() }
        return when {
            cleaned.isEmpty() -> "TM"
            cleaned.size == 1 -> cleaned.first().toString()
            else -> cleaned.take(2).joinToString("")
        }.take(3)
    }

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(6) {
            repeat(6) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    // --- Real-time Observers ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyTeams(userId: String): Flow<List<Team>> = flow {
        val path = "teams"
        emitAll(
            db.collection("teams")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTeamMembers(teamId: String): Flow<List<TeamMember>> = flow {
        val path = "teams/$teamId/members"
        emitAll(
            db.collection("teams").document(teamId).collection("members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TeamMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMeetings(teamId: String): Flow<List<Meeting>> = flow {
        val path = "teams/$teamId/meetings"
        emitAll(
            db.collection("teams").document(teamId).collection("meetings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Meeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTasks(teamId: String): Flow<List<Task>> = flow {
        val path = "teams/$teamId/tasks"
        emitAll(
            db.collection("teams").document(teamId).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Task::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastUpdatedMillis }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(teamId: String): Flow<List<NotificationLog>> = flow {
        val path = "teams/$teamId/notifications"
        emitAll(
            db.collection("teams").document(teamId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(NotificationLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.timestampMillis }
                }
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- User Profile Mutations ---

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Anggota Tim" }.take(100)
            val safeEmail = email?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("activeTeamId", "")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveTeam(teamId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login."))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "activeTeamId" to teamId.trim(),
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

    // --- Team Mutations ---

    suspend fun createTeam(
        teamName: String,
        memberDisplayName: String,
        memberRole: String = "Pemilik Tim"
    ): Result<Team> {
        var currentPath = "teams"
        return try {
            val uid = requireUserId()
            val safeTeamName = teamName.trim().take(80)
            require(safeTeamName.isNotEmpty()) { "Nama tim tidak boleh kosong." }
            val safeDisplayName = memberDisplayName.trim().ifBlank { "Anggota Tim" }.take(100)
            val safeRole = memberRole.trim().ifBlank { "Pemilik Tim" }.take(80)

            // Pick an unused invite code
            var inviteCode = generateInviteCode()
            for (attempt in 0 until 5) {
                val exists = db.collection("team_invites").document(inviteCode).get().await().exists()
                if (!exists) break
                inviteCode = generateInviteCode()
            }

            val teamRef = db.collection("teams").document()
            val inviteRef = db.collection("team_invites").document(inviteCode)
            val memberRef = teamRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)
            currentPath = teamRef.path

            val batch = db.batch()
            batch.set(
                teamRef,
                mapOf(
                    "name" to safeTeamName,
                    "inviteCode" to inviteCode,
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "teamId" to teamRef.id,
                    "teamName" to safeTeamName,
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "ownerUid" to uid,
                    "displayName" to safeDisplayName,
                    "role" to safeRole,
                    "avatarInitials" to buildInitials(safeDisplayName),
                    "tasksCompleted" to 0,
                    "tasksPending" to 0,
                    "efficiencyScore" to 100,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "activeTeamId" to teamRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(
                Team(
                    id = teamRef.id,
                    name = safeTeamName,
                    inviteCode = inviteCode,
                    ownerId = uid,
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun joinTeamByInviteCode(
        rawCode: String,
        memberDisplayName: String,
        memberRole: String = "Anggota Tim"
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        var currentPath = "team_invites/$code"
        return try {
            val uid = requireUserId()
            require(code.length == 6 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Kode undangan harus 6 karakter huruf/angka."
            }
            val inviteSnap = db.collection("team_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode undangan tidak ditemukan."))
            }
            val teamId = inviteSnap.getString("teamId")?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Data kode undangan tidak valid."))
            val safeDisplayName = memberDisplayName.trim().ifBlank { "Anggota Tim" }.take(100)
            val safeRole = memberRole.trim().ifBlank { "Anggota Tim" }.take(80)

            val teamRef = db.collection("teams").document(teamId)
            val memberRef = teamRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)
            currentPath = teamRef.path

            // If user is already in this team, just switch activeTeamId
            val existingTeam = try {
                teamRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingTeam != null && existingTeam.exists()) {
                val members = existingTeam.get("memberUids") as? List<*> ?: emptyList<Any>()
                if (members.contains(uid)) {
                    userRef.update(
                        mapOf(
                            "activeTeamId" to teamId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(teamId)
                }
            }

            val batch = db.batch()
            batch.update(
                teamRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "ownerUid" to uid,
                    "displayName" to safeDisplayName,
                    "role" to safeRole,
                    "avatarInitials" to buildInitials(safeDisplayName),
                    "tasksCompleted" to 0,
                    "tasksPending" to 0,
                    "efficiencyScore" to 100,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "activeTeamId" to teamId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(teamId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun leaveTeam(team: Team): Result<Unit> {
        var currentPath = "teams/${team.id}"
        return try {
            val uid = requireUserId()
            require(team.id.isNotBlank()) { "ID tim tidak valid." }
            if (team.ownerId == uid) {
                return Result.failure(IllegalStateException("Pemilik tim tidak dapat keluar. Anda bisa berpindah tim atau membuat tim baru."))
            }
            val teamRef = db.collection("teams").document(team.id)
            val memberRef = teamRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)

            val batch = db.batch()
            batch.delete(memberRef)
            batch.update(
                teamRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "activeTeamId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    // --- Meeting Mutations ---

    suspend fun addMeeting(teamId: String, meeting: Meeting): Result<String> {
        var path = "teams/$teamId/meetings"
        return try {
            val uid = requireUserId()
            val safeTitle = meeting.title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Judul rapat tidak boleh kosong." }
            val safeCategory = if (meeting.category in allowedCategories) meeting.category else "Sync"
            val safePriority = if (meeting.priority in allowedPriorities) meeting.priority else "MEDIUM"
            val docRef = db.collection("teams").document(teamId).collection("meetings").document()
            path = docRef.path

            val payload = mapOf(
                "title" to safeTitle,
                "description" to meeting.description.trim().take(1000),
                "dateMillis" to if (meeting.dateMillis > 0L) meeting.dateMillis else System.currentTimeMillis(),
                "startTime" to meeting.startTime.trim().ifBlank { "09:00" }.take(20),
                "endTime" to meeting.endTime.trim().ifBlank { "10:00" }.take(20),
                "location" to meeting.location.trim().take(300),
                "category" to safeCategory,
                "priority" to safePriority,
                "attendeeNames" to meeting.attendeeNames.trim().take(500),
                "syncedToGoogleCalendar" to meeting.syncedToGoogleCalendar,
                "googleCalendarEventId" to meeting.googleCalendarEventId.take(200),
                "completed" to meeting.completed,
                "notificationSet" to meeting.notificationSet,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMeeting(teamId: String, meeting: Meeting): Result<Unit> {
        val path = "teams/$teamId/meetings/${meeting.id}"
        return try {
            requireUserId()
            require(meeting.id.isNotBlank()) { "ID rapat kosong." }
            val safeCategory = if (meeting.category in allowedCategories) meeting.category else "Sync"
            val safePriority = if (meeting.priority in allowedPriorities) meeting.priority else "MEDIUM"
            db.collection("teams").document(teamId).collection("meetings").document(meeting.id)
                .update(
                    mapOf(
                        "title" to meeting.title.trim().take(120),
                        "description" to meeting.description.trim().take(1000),
                        "dateMillis" to if (meeting.dateMillis > 0L) meeting.dateMillis else System.currentTimeMillis(),
                        "startTime" to meeting.startTime.trim().ifBlank { "09:00" }.take(20),
                        "endTime" to meeting.endTime.trim().ifBlank { "10:00" }.take(20),
                        "location" to meeting.location.trim().take(300),
                        "category" to safeCategory,
                        "priority" to safePriority,
                        "attendeeNames" to meeting.attendeeNames.trim().take(500),
                        "syncedToGoogleCalendar" to meeting.syncedToGoogleCalendar,
                        "googleCalendarEventId" to meeting.googleCalendarEventId.take(200),
                        "completed" to meeting.completed,
                        "notificationSet" to meeting.notificationSet,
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

    suspend fun deleteMeeting(teamId: String, meetingId: String): Result<Unit> {
        val path = "teams/$teamId/meetings/$meetingId"
        return try {
            requireUserId()
            require(meetingId.isNotBlank()) { "ID rapat kosong." }
            db.collection("teams").document(teamId).collection("meetings").document(meetingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Task Mutations ---

    suspend fun addTask(teamId: String, task: Task): Result<String> {
        var path = "teams/$teamId/tasks"
        return try {
            val uid = requireUserId()
            val safeTitle = task.title.trim().take(150)
            require(safeTitle.isNotEmpty()) { "Judul tugas tidak boleh kosong." }
            val safeStatus = if (task.status in allowedStatuses) task.status else "TODO"
            val safePriority = if (task.priority in allowedPriorities) task.priority else "MEDIUM"
            val docRef = db.collection("teams").document(teamId).collection("tasks").document()
            path = docRef.path

            val payload = buildMap<String, Any> {
                task.meetingId?.takeIf { it.isNotBlank() }?.let { put("meetingId", it.take(128)) }
                put("title", safeTitle)
                put("description", task.description.trim().take(1000))
                put("assigneeName", task.assigneeName.trim().ifBlank { "Anggota Tim" }.take(100))
                put("assigneeRole", task.assigneeRole.trim().take(100))
                put("status", safeStatus)
                put("progressPercentage", task.progressPercentage.coerceIn(0, 100))
                put("dueDateMillis", if (task.dueDateMillis > 0L) task.dueDateMillis else System.currentTimeMillis() + 86400000L)
                put("priority", safePriority)
                put("sharedWithTeam", task.sharedWithTeam)
                put("lastUpdatedMillis", System.currentTimeMillis())
                put("createdByUid", uid)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(
        teamId: String,
        taskId: String,
        newStatus: String,
        newProgress: Int
    ): Result<Unit> {
        val path = "teams/$teamId/tasks/$taskId"
        return try {
            requireUserId()
            require(taskId.isNotBlank()) { "ID tugas kosong." }
            val safeStatus = if (newStatus in allowedStatuses) newStatus else "IN_PROGRESS"
            db.collection("teams").document(teamId).collection("tasks").document(taskId)
                .update(
                    mapOf(
                        "status" to safeStatus,
                        "progressPercentage" to newProgress.coerceIn(0, 100),
                        "lastUpdatedMillis" to System.currentTimeMillis(),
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

    suspend fun deleteTask(teamId: String, taskId: String): Result<Unit> {
        val path = "teams/$teamId/tasks/$taskId"
        return try {
            requireUserId()
            require(taskId.isNotBlank()) { "ID tugas kosong." }
            db.collection("teams").document(teamId).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notification Mutations ---

    suspend fun addNotification(teamId: String, notification: NotificationLog): Result<Unit> {
        var path = "teams/$teamId/notifications"
        return try {
            val uid = requireUserId()
            val safeTitle = notification.title.trim().ifBlank { "Pembaruan Tim" }.take(150)
            val safeMsg = notification.message.trim().ifBlank { "Ada pembaruan terbaru." }.take(500)
            val safeType = if (notification.type in allowedNotifTypes) notification.type else "TEAM_ALERT"
            val docRef = db.collection("teams").document(teamId).collection("notifications").document()
            path = docRef.path

            val payload = mapOf(
                "title" to safeTitle,
                "message" to safeMsg,
                "timestampMillis" to System.currentTimeMillis(),
                "type" to safeType,
                "read" to false,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(teamId: String, notifications: List<NotificationLog>): Result<Unit> {
        val path = "teams/$teamId/notifications"
        return try {
            requireUserId()
            val unread = notifications.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.take(400).forEach { notif ->
                val ref = db.collection("teams").document(teamId).collection("notifications").document(notif.id)
                batch.update(
                    ref,
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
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
}
