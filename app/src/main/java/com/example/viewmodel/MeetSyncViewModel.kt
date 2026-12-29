package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.TeamMember
import com.example.data.repository.MeetSyncRepository
import com.example.utils.AppLanguage
import com.example.utils.ExportHelper
import com.example.utils.GoogleCalendarHelper
import com.example.utils.NotificationHelper
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MeetSyncViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MeetSyncRepository

    val allMeetings: StateFlow<List<Meeting>>
    val allTasks: StateFlow<List<Task>>
    val allTeamMembers: StateFlow<List<TeamMember>>
    val allNotifications: StateFlow<List<NotificationLog>>

    // UI Preferences
    private val _currentLanguage = MutableStateFlow(AppLanguage.INDONESIAN)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _isDarkMode = MutableStateFlow(true) // Dark mode enabled by default for night work comfort
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _isRealtimeSyncActive = MutableStateFlow(true)
    val isRealtimeSyncActive: StateFlow<Boolean> = _isRealtimeSyncActive.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow("ALL")
    val selectedCategoryFilter: StateFlow<String> = _selectedCategoryFilter.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage = _toastMessage.asSharedFlow()

    init {
        val database = AppDatabase.getDatabase(application, viewModelScope)
        repository = MeetSyncRepository(
            database.meetingDao(),
            database.taskDao(),
            database.teamMemberDao(),
            database.notificationDao()
        )

        allMeetings = repository.allMeetings.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        allTasks = repository.allTasks.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        allTeamMembers = repository.allTeamMembers.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        allNotifications = repository.allNotifications.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
    }

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
    }

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    fun toggleRealtimeSync() {
        _isRealtimeSyncActive.value = !_isRealtimeSyncActive.value
    }

    fun setCategoryFilter(category: String) {
        _selectedCategoryFilter.value = category
    }

    // Meeting Operations
    fun addMeeting(meeting: Meeting) {
        viewModelScope.launch {
            repository.insertMeeting(meeting)
            repository.insertNotification(
                NotificationLog(
                    title = "📅 Agenda Rapat Baru",
                    message = "Rapat '${meeting.title}' dijadwalkan pada ${meeting.startTime} (${meeting.location}).",
                    type = "CALENDAR_SYNC"
                )
            )
            _toastMessage.emit("Agenda rapat berhasil ditambahkan!")
        }
    }

    fun updateMeeting(meeting: Meeting) {
        viewModelScope.launch {
            repository.updateMeeting(meeting)
            _toastMessage.emit("Agenda rapat diperbarui.")
        }
    }

    fun deleteMeeting(meeting: Meeting) {
        viewModelScope.launch {
            repository.deleteMeeting(meeting)
            _toastMessage.emit("Agenda rapat dihapus.")
        }
    }

    fun syncMeetingToGoogleCalendar(context: Context, meeting: Meeting) {
        viewModelScope.launch {
            val updated = meeting.copy(isSyncedToGoogleCalendar = true)
            repository.updateMeeting(updated)
            GoogleCalendarHelper.syncToGoogleCalendar(context, updated)

            repository.insertNotification(
                NotificationLog(
                    title = "🔗 Google Calendar Synced",
                    message = "Agenda '${meeting.title}' disinkronkan ke Kalender Google.",
                    type = "CALENDAR_SYNC"
                )
            )
            NotificationHelper.sendNotification(
                context,
                meeting.id.toInt() + 1000,
                "📅 Kalender Google Tersinkron",
                "Agenda '${meeting.title}' telah ditambahkan ke Kalender Google."
            )
            _toastMessage.emit("Tersinkron dengan Google Kalender!")
        }
    }

    // Task Operations
    fun addTask(task: Task) {
        viewModelScope.launch {
            repository.insertTask(task)
            repository.insertNotification(
                NotificationLog(
                    title = "📋 Tugas Baru Dibagikan",
                    message = "Tugas '${task.title}' ditugaskan kepada ${task.assigneeName}.",
                    type = "TASK_UPDATE"
                )
            )
            _toastMessage.emit("Tugas tim berhasil ditambahkan!")
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.updateTask(task.copy(lastUpdatedMillis = System.currentTimeMillis()))
            _toastMessage.emit("Status tugas diperbarui.")
        }
    }

    fun updateTaskStatus(task: Task, newStatus: String, newProgress: Int) {
        viewModelScope.launch {
            val updated = task.copy(
                status = newStatus,
                progressPercentage = newProgress,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            repository.updateTask(updated)
            repository.insertNotification(
                NotificationLog(
                    title = "🔄 Pembaruan Progres Tugas",
                    message = "${task.assigneeName} memperbarui '${task.title}' -> $newStatus ($newProgress%).",
                    type = "TASK_UPDATE"
                )
            )
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.deleteTask(task)
            _toastMessage.emit("Tugas dihapus.")
        }
    }

    // Real-time Peer Sync Simulation
    fun triggerSimulatedRealtimeUpdate(context: Context) {
        viewModelScope.launch {
            val tasks = allTasks.value
            if (tasks.isNotEmpty()) {
                val randomTask = tasks.random()
                val newProgress = (randomTask.progressPercentage + 20).coerceAtMost(100)
                val newStatus = if (newProgress == 100) "COMPLETED" else "IN_PROGRESS"

                val updatedTask = randomTask.copy(
                    progressPercentage = newProgress,
                    status = newStatus,
                    lastUpdatedMillis = System.currentTimeMillis()
                )
                repository.updateTask(updatedTask)

                val msg = "⚡ [Real-Time Sync] ${randomTask.assigneeName} memperbarui '${randomTask.title}' ke $newProgress%."
                repository.insertNotification(
                    NotificationLog(
                        title = "👥 Pembaruan Tim Instant",
                        message = msg,
                        type = "TASK_UPDATE"
                    )
                )

                NotificationHelper.sendNotification(
                    context,
                    System.currentTimeMillis().toInt(),
                    "🔔 Notification Push Instant",
                    msg
                )
                _toastMessage.emit("Sinkronisasi real-time berhasil dipicu!")
            }
        }
    }

    fun sendTestPushNotification(context: Context) {
        viewModelScope.launch {
            val title = "⚡ Pengingat Tenggat Waktu Mendekati Akhir!"
            val message = "Rapat 'Review Desain UI Dashboard' akan dimulai dalam 15 menit. Siapkan dokumen presentasi."
            
            repository.insertNotification(
                NotificationLog(
                    title = title,
                    message = message,
                    type = "DEADLINE"
                )
            )

            NotificationHelper.sendNotification(
                context,
                (System.currentTimeMillis() % 10000).toInt(),
                title,
                message
            )
            _toastMessage.emit("Notifikasi instan telah dikirim ke HP!")
        }
    }

    // Export Reports
    fun exportCSVReport(context: Context) {
        val csv = ExportHelper.generateCSV(allMeetings.value, allTasks.value, allTeamMembers.value)
        ExportHelper.shareReport(context, csv, "MeetSync_Laporan.csv", isCsv = true)
    }

    fun exportPDFSummaryReport(context: Context) {
        val pdfText = ExportHelper.generatePDFSummaryReport(allMeetings.value, allTasks.value, allTeamMembers.value)
        ExportHelper.shareReport(context, pdfText, "MeetSync_Ringkasan_Laporan.txt", isCsv = false)
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsAsRead()
        }
    }
}
