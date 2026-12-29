package com.example.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.Team
import com.example.data.model.TeamMember
import com.example.data.model.UserProfile
import com.example.data.remote.unwrapFirestoreError
import com.example.data.repository.MeetSyncRepository
import com.example.utils.AppLanguage
import com.example.utils.ExportHelper
import com.example.utils.GoogleCalendarHelper
import com.example.utils.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MeetSyncViewModel(
    private val repository: MeetSyncRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String?
) : ViewModel() {

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _isTeamActionLoading = MutableStateFlow(false)
    val isTeamActionLoading: StateFlow<Boolean> = _isTeamActionLoading.asStateFlow()

    private val _isProfileReady = MutableStateFlow(false)
    val isProfileReady: StateFlow<Boolean> = _isProfileReady.asStateFlow()

    private val _forceTeamPicker = MutableStateFlow(false)
    val forceTeamPicker: StateFlow<Boolean> = _forceTeamPicker.asStateFlow()

    // UI Preferences
    private val _currentLanguage = MutableStateFlow(AppLanguage.INDONESIAN)
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    private val _isDarkMode = MutableStateFlow(true)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _isRealtimeSyncActive = MutableStateFlow(true)
    val isRealtimeSyncActive: StateFlow<Boolean> = _isRealtimeSyncActive.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsErr ?: error)
            _syncError.value = (fsErr ?: error).localizedMessage
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val myTeams: StateFlow<List<Team>> = repository.observeMyTeams(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing teams", fsErr ?: error)
            _syncError.value = (fsErr ?: error).localizedMessage
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeTeam: StateFlow<Team?> = combine(userProfile, myTeams, _forceTeamPicker) { profile, teams, forcingPicker ->
        if (forcingPicker) return@combine null
        val requestedId = profile?.activeTeamId.orEmpty()
        when {
            requestedId.isNotBlank() -> teams.firstOrNull { it.id == requestedId } ?: teams.firstOrNull()
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val activeTeamIdFlow: StateFlow<String?> = activeTeam
        .flatMapLatest { team -> flowOf(team?.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val allMeetings: StateFlow<List<Meeting>> = activeTeamIdFlow
        .flatMapLatest { teamId ->
            if (teamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMeetings(teamId)
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing meetings", fsErr ?: error)
                    _syncError.value = (fsErr ?: error).localizedMessage
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allTasks: StateFlow<List<Task>> = activeTeamIdFlow
        .flatMapLatest { teamId ->
            if (teamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeTasks(teamId)
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing tasks", fsErr ?: error)
                    _syncError.value = (fsErr ?: error).localizedMessage
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawTeamMembers: StateFlow<List<TeamMember>> = activeTeamIdFlow
        .flatMapLatest { teamId ->
            if (teamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeTeamMembers(teamId)
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing members", fsErr ?: error)
                    _syncError.value = (fsErr ?: error).localizedMessage
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allTeamMembers: StateFlow<List<TeamMember>> = combine(rawTeamMembers, allTasks) { members, tasks ->
        members.map { member ->
            val assigned = tasks.filter { it.assigneeName.equals(member.displayName, ignoreCase = true) }
            val completed = assigned.count { it.status == "COMPLETED" }
            val pending = assigned.count { it.status != "COMPLETED" }
            val efficiency = if (assigned.isNotEmpty()) {
                assigned.map { it.progressPercentage }.average().toInt()
            } else {
                member.efficiencyScore
            }
            member.copy(
                tasksCompleted = completed,
                tasksPending = pending,
                efficiencyScore = efficiency
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allNotifications: StateFlow<List<NotificationLog>> = activeTeamIdFlow
        .flatMapLatest { teamId ->
            if (teamId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeNotifications(teamId)
                .catch { error ->
                    val fsErr = unwrapFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing notifications", fsErr ?: error)
                    _syncError.value = (fsErr ?: error).localizedMessage
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(currentUserName, currentUserEmail)
            if (result.isFailure) {
                _syncError.value = result.exceptionOrNull()?.localizedMessage
            }
            _isProfileReady.value = true
        }
    }

    fun clearError() {
        _syncError.value = null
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

    fun openTeamPicker() {
        _forceTeamPicker.value = true
    }

    fun closeTeamPickerIfTeamAvailable() {
        if (myTeams.value.isNotEmpty()) {
            _forceTeamPicker.value = false
        }
    }

    // --- Team Actions ---

    fun createTeam(teamName: String, role: String = "Pemilik Tim") {
        viewModelScope.launch {
            _isTeamActionLoading.value = true
            _syncError.value = null
            val result = repository.createTeam(teamName, currentUserName, role)
            _isTeamActionLoading.value = false
            result.onSuccess { team ->
                _forceTeamPicker.value = false
                _toastMessage.emit("Tim '${team.name}' berhasil dibuat! Kode: ${team.inviteCode}")
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Gagal membuat tim."
                _toastMessage.emit(err.localizedMessage ?: "Gagal membuat tim.")
            }
        }
    }

    fun joinTeamByCode(code: String, role: String = "Anggota Tim") {
        viewModelScope.launch {
            _isTeamActionLoading.value = true
            _syncError.value = null
            val result = repository.joinTeamByInviteCode(code, currentUserName, role)
            _isTeamActionLoading.value = false
            result.onSuccess { teamId ->
                _forceTeamPicker.value = false
                repository.addNotification(
                    teamId,
                    NotificationLog(
                        title = "Anggota Baru Bergabung",
                        message = "$currentUserName bergabung ke dalam tim.",
                        type = "TEAM_ALERT"
                    )
                )
                _toastMessage.emit("Berhasil bergabung ke tim!")
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Gagal bergabung ke tim."
                _toastMessage.emit(err.localizedMessage ?: "Gagal bergabung ke tim.")
            }
        }
    }

    fun selectTeam(team: Team) {
        viewModelScope.launch {
            _isTeamActionLoading.value = true
            val result = repository.setActiveTeam(team.id)
            _isTeamActionLoading.value = false
            result.onSuccess {
                _forceTeamPicker.value = false
                _toastMessage.emit("Beralih ke tim '${team.name}'.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal membuka tim.")
            }
        }
    }

    fun leaveActiveTeam() {
        val team = activeTeam.value ?: return
        viewModelScope.launch {
            _isTeamActionLoading.value = true
            val result = repository.leaveTeam(team)
            _isTeamActionLoading.value = false
            result.onSuccess {
                _forceTeamPicker.value = true
                _toastMessage.emit("Anda keluar dari tim '${team.name}'.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal keluar dari tim.")
            }
        }
    }

    fun copyInviteCode(context: Context, code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Kode Undangan MeetSync", code))
        viewModelScope.launch {
            _toastMessage.emit("Kode tim '$code' disalin!")
        }
    }

    fun shareInviteCode(context: Context, teamName: String, code: String) {
        val text = "Gabung ke tim '$teamName' di aplikasi MeetSync!\nKode undangan: $code\n\nBuka MeetSync → Masuk dengan Google → Gabung ke Tim → masukkan kode $code."
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Undangan Tim MeetSync: $teamName")
            putExtra(Intent.EXTRA_TEXT, text)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(
            Intent.createChooser(intent, "Bagikan Kode Undangan Tim").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
    }

    // --- Meeting Operations ---

    fun addMeeting(meeting: Meeting) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val result = repository.addMeeting(teamId, meeting)
            result.onSuccess {
                repository.addNotification(
                    teamId,
                    NotificationLog(
                        title = "Agenda Rapat Baru",
                        message = "$currentUserName menjadwalkan '${meeting.title}' pukul ${meeting.startTime} (${meeting.location}).",
                        type = "CALENDAR_SYNC"
                    )
                )
                _toastMessage.emit("Agenda rapat dibagikan ke tim!")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal menyimpan agenda rapat.")
            }
        }
    }

    fun deleteMeeting(meeting: Meeting) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val result = repository.deleteMeeting(teamId, meeting.id)
            result.onSuccess {
                _toastMessage.emit("Agenda rapat dihapus.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Hanya pembuat atau pemilik tim yang dapat menghapus.")
            }
        }
    }

    fun syncMeetingToGoogleCalendar(context: Context, meeting: Meeting) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val updated = meeting.copy(syncedToGoogleCalendar = true)
            val result = repository.updateMeeting(teamId, updated)
            result.onSuccess {
                GoogleCalendarHelper.syncToGoogleCalendar(context, updated)
                repository.addNotification(
                    teamId,
                    NotificationLog(
                        title = "Google Calendar Tersinkron",
                        message = "$currentUserName menyinkronkan '${meeting.title}' ke Google Calendar.",
                        type = "CALENDAR_SYNC"
                    )
                )
                _toastMessage.emit("Tersinkron dengan Google Kalender!")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal menyinkronkan agenda.")
            }
        }
    }

    // --- Task Operations ---

    fun addTask(task: Task) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val result = repository.addTask(teamId, task)
            result.onSuccess {
                repository.addNotification(
                    teamId,
                    NotificationLog(
                        title = "Tugas Baru Dibagikan",
                        message = "$currentUserName membagikan '${task.title}' kepada ${task.assigneeName}.",
                        type = "TASK_UPDATE"
                    )
                )
                _toastMessage.emit("Tugas tim berhasil dibagikan!")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal menambahkan tugas.")
            }
        }
    }

    fun updateTaskStatus(task: Task, newStatus: String, newProgress: Int) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val result = repository.updateTaskStatus(teamId, task.id, newStatus, newProgress)
            result.onSuccess {
                repository.addNotification(
                    teamId,
                    NotificationLog(
                        title = "Pembaruan Progres Tugas",
                        message = "$currentUserName memperbarui '${task.title}' ke $newProgress% ($newStatus).",
                        type = "TASK_UPDATE"
                    )
                )
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal memperbarui progres tugas.")
            }
        }
    }

    fun deleteTask(task: Task) {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            val result = repository.deleteTask(teamId, task.id)
            result.onSuccess {
                _toastMessage.emit("Tugas dihapus.")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Hanya pembuat atau pemilik tim yang dapat menghapus.")
            }
        }
    }

    fun sendTeamAlert(context: Context) {
        val teamId = activeTeam.value?.id ?: return
        val teamName = activeTeam.value?.name ?: "Tim"
        viewModelScope.launch {
            val title = "Pengingat Tim $teamName"
            val message = "$currentUserName mengirim pengingat: cek agenda rapat dan progres tugas terbaru."
            val result = repository.addNotification(
                teamId,
                NotificationLog(
                    title = title,
                    message = message,
                    type = "DEADLINE"
                )
            )
            result.onSuccess {
                NotificationHelper.sendNotification(
                    context,
                    (System.currentTimeMillis() % 10000).toInt(),
                    title,
                    message
                )
                _toastMessage.emit("Pengingat dikirim ke seluruh tim!")
            }.onFailure { err ->
                _toastMessage.emit(err.localizedMessage ?: "Gagal mengirim pengingat.")
            }
        }
    }

    // --- Export Reports ---

    fun exportCSVReport(context: Context) {
        val csv = ExportHelper.generateCSV(allMeetings.value, allTasks.value, allTeamMembers.value)
        ExportHelper.shareReport(context, csv, "MeetSync_Laporan.csv", isCsv = true)
    }

    fun exportPDFSummaryReport(context: Context) {
        val pdfText = ExportHelper.generatePDFSummaryReport(allMeetings.value, allTasks.value, allTeamMembers.value)
        ExportHelper.shareReport(context, pdfText, "MeetSync_Ringkasan_Laporan.txt", isCsv = false)
    }

    fun markNotificationsRead() {
        val teamId = activeTeam.value?.id ?: return
        viewModelScope.launch {
            repository.markAllNotificationsRead(teamId, allNotifications.value)
        }
    }

    private companion object {
        const val TAG = "MeetSyncVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
