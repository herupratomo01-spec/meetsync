package com.example.data.repository

import com.example.data.local.MeetingDao
import com.example.data.local.NotificationDao
import com.example.data.local.TaskDao
import com.example.data.local.TeamMemberDao
import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.TeamMember
import kotlinx.coroutines.flow.Flow

class MeetSyncRepository(
    private val meetingDao: MeetingDao,
    private val taskDao: TaskDao,
    private val teamMemberDao: TeamMemberDao,
    private val notificationDao: NotificationDao
) {
    val allMeetings: Flow<List<Meeting>> = meetingDao.getAllMeetings()
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    val allTeamMembers: Flow<List<TeamMember>> = teamMemberDao.getAllTeamMembers()
    val allNotifications: Flow<List<NotificationLog>> = notificationDao.getAllNotifications()

    suspend fun insertMeeting(meeting: Meeting): Long = meetingDao.insertMeeting(meeting)
    suspend fun updateMeeting(meeting: Meeting) = meetingDao.updateMeeting(meeting)
    suspend fun deleteMeeting(meeting: Meeting) = meetingDao.deleteMeeting(meeting)

    suspend fun insertTask(task: Task): Long = taskDao.insertTask(task)
    suspend fun updateTask(task: Task) = taskDao.updateTask(task)
    suspend fun deleteTask(task: Task) = taskDao.deleteTask(task)

    suspend fun insertNotification(notification: NotificationLog): Long = notificationDao.insertNotification(notification)
    suspend fun markAllNotificationsAsRead() = notificationDao.markAllAsRead()
    suspend fun clearNotifications() = notificationDao.clearAllNotifications()

    suspend fun insertTeamMember(member: TeamMember): Long = teamMemberDao.insertTeamMember(member)
    suspend fun updateTeamMember(member: TeamMember) = teamMemberDao.updateTeamMember(member)
}
