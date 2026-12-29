package com.example.utils

enum class AppLanguage(val code: String, val label: String, val flag: String) {
    INDONESIAN("id", "Bahasa Indonesia", "🇮🇩"),
    ENGLISH("en", "English", "🇬🇧")
}

object LanguageStrings {
    private val idStrings = mapOf(
        "app_title" to "MeetSync",
        "nav_dashboard" to "Ringkasan",
        "nav_meetings" to "Agenda Rapat",
        "nav_tasks" to "Tugas Tim",
        "nav_analytics" to "Analitik",
        "nav_settings" to "Pengaturan",

        "dashboard_welcome" to "Dasbor Kolaborasi Tim",
        "dashboard_subtitle" to "Pantau agenda rapat, progres tugas, dan efisiensi kerja real-time.",
        "stat_total_meetings" to "Agenda Rapat",
        "stat_pending_tasks" to "Tugas Aktif",
        "stat_approaching_deadlines" to "Mendekati Tenggat",
        "stat_efficiency_rate" to "Efisiensi Tim",

        "live_feed_title" to "Aktivitas Real-Time Tim",
        "live_feed_syncing" to "Sinkronisasi otomatis aktif...",
        "simulate_sync" to "Simulasi Sinkron Real-time",
        "sync_google_cal" to "Sinkron Kalender Google",
        "calendar_synced" to "Tersinkron",
        "calendar_not_synced" to "Belum Tersinkron",

        "meetings_header" to "Jadwal & Agenda Rapat",
        "add_meeting" to "Tambah Rapat Baru",
        "edit_meeting" to "Edit Rapat",
        "meeting_title" to "Judul Rapat",
        "meeting_time" to "Waktu Rapat",
        "meeting_location" to "Lokasi / Link Meet",
        "meeting_category" to "Kategori",
        "meeting_priority" to "Prioritas",
        "meeting_attendees" to "Peserta Rapat",

        "tasks_header" to "Manajemen & Pembagian Tugas Tim",
        "add_task" to "Tambah Tugas Baru",
        "edit_task" to "Edit Tugas",
        "task_title" to "Judul Pekerjaan",
        "task_assignee" to "Penanggung Jawab",
        "task_status" to "Status Progres",
        "task_progress" to "Progres Pekerjaan",
        "task_deadline" to "Tenggat Waktu",
        "task_shared" to "Dibagikan ke Tim",

        "analytics_header" to "Analitik Kinerja Mingguan",
        "weekly_score" to "Skor Produktivitas Tim Mingguan",
        "weekly_tips" to "Rekomendasi Efisiensi AI",
        "team_leaderboard" to "Kontribusi Anggota Tim",

        "settings_header" to "Pengaturan & Aksesibilitas",
        "dark_mode" to "Mode Gelap (Malam)",
        "language_select" to "Bahasa Aplikasi",
        "notifications_toggle" to "Notifikasi Otomatis",
        "export_reports" to "Ekspor Laporan Tim",
        "export_pdf" to "Ekspor PDF",
        "export_csv" to "Ekspor CSV",
        "test_push_notif" to "Kirim Notifikasi Uji Coba",

        "status_todo" to "Akan Dikerjakan",
        "status_in_progress" to "Sedang Dikerjakan",
        "status_under_review" to "Dalam Peninjauan",
        "status_completed" to "Selesai"
    )

    private val enStrings = mapOf(
        "app_title" to "MeetSync",
        "nav_dashboard" to "Dashboard",
        "nav_meetings" to "Meetings",
        "nav_tasks" to "Team Tasks",
        "nav_analytics" to "Analytics",
        "nav_settings" to "Settings",

        "dashboard_welcome" to "Team Collaboration Dashboard",
        "dashboard_subtitle" to "Track meeting agendas, task progress, and team efficiency in real-time.",
        "stat_total_meetings" to "Agendas",
        "stat_pending_tasks" to "Active Tasks",
        "stat_approaching_deadlines" to "Near Deadline",
        "stat_efficiency_rate" to "Efficiency",

        "live_feed_title" to "Real-time Team Activity",
        "live_feed_syncing" to "Auto real-time sync active...",
        "simulate_sync" to "Simulate Real-time Sync",
        "sync_google_cal" to "Sync Google Calendar",
        "calendar_synced" to "Synced",
        "calendar_not_synced" to "Not Synced",

        "meetings_header" to "Meeting Agenda & Schedules",
        "add_meeting" to "Add New Meeting",
        "edit_meeting" to "Edit Meeting",
        "meeting_title" to "Meeting Title",
        "meeting_time" to "Meeting Time",
        "meeting_location" to "Location / Meet Link",
        "meeting_category" to "Category",
        "meeting_priority" to "Priority",
        "meeting_attendees" to "Attendees",

        "tasks_header" to "Task Sharing & Progress Tracking",
        "add_task" to "Add New Task",
        "edit_task" to "Edit Task",
        "task_title" to "Task Title",
        "task_assignee" to "Assignee",
        "task_status" to "Progress Status",
        "task_progress" to "Task Progress",
        "task_deadline" to "Deadline",
        "task_shared" to "Shared with Team",

        "analytics_header" to "Weekly Performance Analytics",
        "weekly_score" to "Weekly Team Productivity Score",
        "weekly_tips" to "AI Efficiency Recommendations",
        "team_leaderboard" to "Team Member Contributions",

        "settings_header" to "Settings & Accessibility",
        "dark_mode" to "Dark Mode (Night)",
        "language_select" to "App Language",
        "notifications_toggle" to "Auto Notifications",
        "export_reports" to "Export Team Reports",
        "export_pdf" to "Export PDF Report",
        "export_csv" to "Export CSV Report",
        "test_push_notif" to "Send Test Push Notification",

        "status_todo" to "To Do",
        "status_in_progress" to "In Progress",
        "status_under_review" to "Under Review",
        "status_completed" to "Completed"
    )

    fun get(key: String, language: AppLanguage): String {
        val map = if (language == AppLanguage.INDONESIAN) idStrings else enStrings
        return map[key] ?: key
    }
}
