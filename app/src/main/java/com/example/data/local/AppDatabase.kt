package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.Meeting
import com.example.data.model.NotificationLog
import com.example.data.model.Task
import com.example.data.model.TeamMember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [Meeting::class, Task::class, TeamMember::class, NotificationLog::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun meetingDao(): MeetingDao
    abstract fun taskDao(): TaskDao
    abstract fun teamMemberDao(): TeamMemberDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meetsync_database"
                )
                    .addCallback(AppDatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class AppDatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }

            suspend fun populateInitialData(db: AppDatabase) {
                val memberDao = db.teamMemberDao()
                val meetingDao = db.meetingDao()
                val taskDao = db.taskDao()
                val notificationDao = db.notificationDao()

                // Initial Team Members
                val members = listOf(
                    TeamMember(name = "Andi Pratama", email = "andi@meetsync.com", role = "Product Manager", avatarInitials = "AP", tasksCompleted = 12, tasksPending = 2, efficiencyScore = 94),
                    TeamMember(name = "Siti Rahma", email = "siti@meetsync.com", role = "UI/UX Designer", avatarInitials = "SR", tasksCompleted = 15, tasksPending = 1, efficiencyScore = 98),
                    TeamMember(name = "Budi Santoso", email = "budi@meetsync.com", role = "Lead Engineer", avatarInitials = "BS", tasksCompleted = 9, tasksPending = 4, efficiencyScore = 88),
                    TeamMember(name = "Dewi Lestari", email = "dewi@meetsync.com", role = "QA Specialist", avatarInitials = "DL", tasksCompleted = 11, tasksPending = 2, efficiencyScore = 92),
                    TeamMember(name = "Eko Wijaya", email = "eko@meetsync.com", role = "Backend Developer", avatarInitials = "EW", tasksCompleted = 8, tasksPending = 3, efficiencyScore = 85)
                )
                memberDao.insertAllMembers(members)

                val now = System.currentTimeMillis()
                val oneHour = 3600000L
                val oneDay = 86400000L

                // Initial Meetings
                val m1 = Meeting(
                    title = "Daily Standup & Sprint Sync",
                    description = "Pembahasan progres harian, hambatan kerja, dan target pengiriman fitur mingguan.",
                    dateMillis = now,
                    startTime = "09:00",
                    endTime = "09:30",
                    location = "Google Meet (meet.google.com/abc-meetsync)",
                    category = "Sprint",
                    priority = "HIGH",
                    attendeeNames = "Andi Pratama, Budi Santoso, Siti Rahma, Dewi Lestari",
                    isSyncedToGoogleCalendar = true,
                    isCompleted = true
                )
                val m2 = Meeting(
                    title = "Review Desain UI Dashboard & Dark Mode",
                    description = "Evaluasi maket UI terbaru, penyesuaian kontras warna mode gelap, serta persetujuan aset sistem.",
                    dateMillis = now + (2 * oneHour),
                    startTime = "13:30",
                    endTime = "14:30",
                    location = "Ruang Rapat Utama 302",
                    category = "Strategy",
                    priority = "HIGH",
                    attendeeNames = "Siti Rahma, Andi Pratama",
                    isSyncedToGoogleCalendar = true,
                    isCompleted = false
                )
                val m3 = Meeting(
                    title = "Perencanaan Strategi Produk Q3",
                    description = "Diskusi roadmap fitur analitik mingguan, integrasi kalender otomatis, dan sistem ekspor PDF/CSV.",
                    dateMillis = now + oneDay,
                    startTime = "10:00",
                    endTime = "11:30",
                    location = "Google Meet (meet.google.com/q3-strategy)",
                    category = "Client",
                    priority = "MEDIUM",
                    attendeeNames = "Andi Pratama, Budi Santoso, Eko Wijaya",
                    isSyncedToGoogleCalendar = false,
                    isCompleted = false
                )

                val m1Id = meetingDao.insertMeeting(m1)
                val m2Id = meetingDao.insertMeeting(m2)
                meetingDao.insertMeeting(m3)

                // Initial Tasks
                val tasks = listOf(
                    Task(
                        meetingId = m1Id,
                        title = "Finalisasi API Real-time Sync",
                        description = "Memastikan sinkronisasi data antar perangkat berjalan lancar dengan penanganan konflik.",
                        assigneeName = "Budi Santoso",
                        assigneeRole = "Lead Engineer",
                        status = "IN_PROGRESS",
                        progressPercentage = 75,
                        dueDateMillis = now + (4 * oneHour),
                        priority = "HIGH",
                        sharedWithTeam = true
                    ),
                    Task(
                        meetingId = m2Id,
                        title = "Pembaruan Palette Warna Mode Gelap",
                        description = "Menyesuaikan token warna M3 agar nyaman dibaca pada malam hari.",
                        assigneeName = "Siti Rahma",
                        assigneeRole = "UI/UX Designer",
                        status = "COMPLETED",
                        progressPercentage = 100,
                        dueDateMillis = now - (1 * oneHour),
                        priority = "HIGH",
                        sharedWithTeam = true
                    ),
                    Task(
                        meetingId = m2Id,
                        title = "Penyusunan Modul Ekspor Laporan PDF/CSV",
                        description = "Implementasi pembuatan berkas laporan ringkasan rapat dan progres tim.",
                        assigneeName = "Eko Wijaya",
                        assigneeRole = "Backend Developer",
                        status = "IN_PROGRESS",
                        progressPercentage = 60,
                        dueDateMillis = now + (18 * oneHour),
                        priority = "MEDIUM",
                        sharedWithTeam = true
                    ),
                    Task(
                        title = "Pengujian Notifikasi Tenggat Waktu",
                        description = "Uji coba pengiriman pengingat otomatis 15 menit sebelum batas akhir tugas.",
                        assigneeName = "Dewi Lestari",
                        assigneeRole = "QA Specialist",
                        status = "UNDER_REVIEW",
                        progressPercentage = 90,
                        dueDateMillis = now + (6 * oneHour),
                        priority = "HIGH",
                        sharedWithTeam = true
                    )
                )

                for (t in tasks) {
                    taskDao.insertTask(t)
                }

                // Initial Notifications
                notificationDao.insertNotification(
                    NotificationLog(
                        title = "⚡ Pengingat Tenggat Waktu",
                        message = "Tugas 'Finalisasi API Real-time Sync' mendekati batas akhir dalam 4 jam.",
                        type = "DEADLINE"
                    )
                )
                notificationDao.insertNotification(
                    NotificationLog(
                        title = "📅 Integrasi Kalender Google",
                        message = "Agenda 'Daily Standup & Sprint Sync' berhasil disinkronkan ke Kalender Google.",
                        type = "CALENDAR_SYNC"
                    )
                )
                notificationDao.insertNotification(
                    NotificationLog(
                        title = "👥 Pembaruan Tim Instant",
                        message = "Siti Rahma menyelesaikan tugas 'Pembaruan Palette Warna Mode Gelap'.",
                        type = "TASK_UPDATE"
                    )
                )
            }
        }
    }
}
