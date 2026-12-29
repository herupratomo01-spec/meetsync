package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeTeamId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Team(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamInvite(
    @DocumentId val inviteCode: String = "",
    val teamId: String = "",
    val teamName: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val displayName: String = "",
    val role: String = "Team Member",
    val avatarInitials: String = "TM",
    val tasksCompleted: Int = 0,
    val tasksPending: Int = 0,
    val efficiencyScore: Int = 100,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val name: String get() = displayName
}

@Keep
@IgnoreExtraProperties
data class Meeting(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateMillis: Long = 0L,
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val location: String = "",
    val category: String = "Sync", // Strategy, Sprint, Client, Sync, Retrospective
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val attendeeNames: String = "",
    @get:PropertyName("syncedToGoogleCalendar")
    @PropertyName("syncedToGoogleCalendar")
    val syncedToGoogleCalendar: Boolean = false,
    val googleCalendarEventId: String = "",
    val completed: Boolean = false,
    val notificationSet: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Task(
    @DocumentId val id: String = "",
    val meetingId: String? = null,
    val title: String = "",
    val description: String = "",
    val assigneeName: String = "",
    val assigneeRole: String = "Team Member",
    val status: String = "TODO", // TODO, IN_PROGRESS, UNDER_REVIEW, COMPLETED
    val progressPercentage: Int = 0,
    val dueDateMillis: Long = 0L,
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val sharedWithTeam: Boolean = true,
    val lastUpdatedMillis: Long = 0L,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationLog(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val timestampMillis: Long = 0L,
    val type: String = "DEADLINE", // DEADLINE, TASK_UPDATE, CALENDAR_SYNC, TEAM_ALERT
    val read: Boolean = false,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
