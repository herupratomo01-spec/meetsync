package com.example.data.local

import androidx.room.*
import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.TeamMember
import kotlinx.coroutines.flow.Flow

@Dao
interface MeetingDao {
    @Query("SELECT * FROM meetings ORDER BY dateMillis ASC, startTime ASC")
    fun getAllMeetings(): Flow<List<Meeting>>

    @Query("SELECT * FROM meetings WHERE dateMillis >= :startOfDayMillis AND dateMillis <= :endOfDayMillis ORDER BY startTime ASC")
    fun getMeetingsForDay(startOfDayMillis: Long, endOfDayMillis: Long): Flow<List<Meeting>>

    @Query("SELECT * FROM meetings WHERE id = :id")
    suspend fun getMeetingById(id: Long): Meeting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: Meeting): Long

    @Update
    suspend fun updateMeeting(meeting: Meeting)

    @Delete
    suspend fun deleteMeeting(meeting: Meeting)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueDateMillis ASC, priority DESC")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE meetingId = :meetingId ORDER BY dueDateMillis ASC")
    fun getTasksByMeeting(meetingId: Long): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE assigneeName = :assigneeName ORDER BY dueDateMillis ASC")
    fun getTasksByAssignee(assigneeName: String): Flow<List<Task>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)
}

@Dao
interface TeamMemberDao {
    @Query("SELECT * FROM team_members ORDER BY name ASC")
    fun getAllTeamMembers(): Flow<List<TeamMember>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeamMember(member: TeamMember): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMembers(members: List<TeamMember>)

    @Update
    suspend fun updateTeamMember(member: TeamMember)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<NotificationLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationLog): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllAsRead()

    @Query("DELETE FROM notifications")
    suspend fun clearAllNotifications()
}
