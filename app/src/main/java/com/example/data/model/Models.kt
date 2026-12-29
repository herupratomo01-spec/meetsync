package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "meetings")
data class Meeting(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dateMillis: Long,
    val startTime: String, // e.g. "09:00"
    val endTime: String,   // e.g. "10:30"
    val location: String,  // e.g. "Google Meet / Room 301"
    val category: String = "Sync", // Strategy, Sprint, Client, Sync, Retrospective
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val attendeeNames: String = "", // Comma separated
    val isSyncedToGoogleCalendar: Boolean = false,
    val googleCalendarEventId: String = "",
    val isCompleted: Boolean = false,
    val hasNotificationSet: Boolean = true
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meetingId: Long? = null,
    val title: String,
    val description: String = "",
    val assigneeName: String,
    val assigneeRole: String = "Team Member",
    val status: String = "TODO", // TODO, IN_PROGRESS, UNDER_REVIEW, COMPLETED
    val progressPercentage: Int = 0, // 0 - 100
    val dueDateMillis: Long,
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val sharedWithTeam: Boolean = true,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "team_members")
data class TeamMember(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val email: String,
    val role: String,
    val avatarInitials: String,
    val tasksCompleted: Int = 0,
    val tasksPending: Int = 0,
    val efficiencyScore: Int = 85
)

@Entity(tableName = "notifications")
data class NotificationLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val type: String = "DEADLINE", // DEADLINE, TASK_UPDATE, CALENDAR_SYNC, TEAM_ALERT
    val isRead: Boolean = false
)
