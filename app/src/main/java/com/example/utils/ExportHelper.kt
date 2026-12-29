package com.example.utils

import android.content.Context
import android.content.Intent
import com.example.data.model.Meeting
import com.example.data.model.Task
import com.example.data.model.TeamMember
import java.text.SimpleDateFormat
import java.util.*

object ExportHelper {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())

    fun generateCSV(meetings: List<Meeting>, tasks: List<Task>, members: List<TeamMember>): String {
        val sb = StringBuilder()
        sb.append("--- LAPORAN AGANEP MINGGUAN MEETSUNC ---\n\n")

        sb.append("=== DAFTAR AGENDA RAPAT ===\n")
        sb.append("ID,Judul,Kategori,Prioritas,Waktu,Lokasi,Peserta,Status Kalender\n")
        for (m in meetings) {
            val dateStr = dateFormat.format(Date(m.dateMillis))
            sb.append("${m.id},\"${m.title}\",${m.category},${m.priority},\"$dateStr ${m.startTime}\",\"${m.location}\",\"${m.attendeeNames}\",${if (m.isSyncedToGoogleCalendar) "Tersinkron" else "Belum"}\n")
        }

        sb.append("\n=== DAFTAR TUGAS & PROGRES TIM ===\n")
        sb.append("ID,Judul Tugas,Penanggung Jawab,Role,Status,Progres %,Tenggat Waktu\n")
        for (t in tasks) {
            val dueStr = dateFormat.format(Date(t.dueDateMillis))
            sb.append("${t.id},\"${t.title}\",\"${t.assigneeName}\",\"${t.assigneeRole}\",${t.status},${t.progressPercentage}%,\"$dueStr\"\n")
        }

        sb.append("\n=== KINERJA ANGGOTA TIM ===\n")
        sb.append("Nama,Email,Role,Selesai,Pending,Skor Efisiensi %\n")
        for (mem in members) {
            sb.append("\"${mem.name}\",\"${mem.email}\",\"${mem.role}\",${mem.tasksCompleted},${mem.tasksPending},${mem.efficiencyScore}%\n")
        }

        return sb.toString()
    }

    fun generatePDFSummaryReport(meetings: List<Meeting>, tasks: List<Task>, members: List<TeamMember>): String {
        val sb = StringBuilder()
        sb.append("📄 DOKUMEN RINGKASAN PROGRES PROYEK & AGANEP MEETSUNC\n")
        sb.append("Tanggal Dibuat: ${dateFormat.format(Date())}\n")
        sb.append("====================================================\n\n")

        sb.append("📌 RINGKASAN EKSEKUTIF:\n")
        sb.append(" Total Agenda Rapat  : ${meetings.size}\n")
        sb.append(" Total Tugas Tim     : ${tasks.size}\n")
        val completedTasks = tasks.count { it.status == "COMPLETED" }
        val overallProgress = if (tasks.isNotEmpty()) (tasks.sumOf { it.progressPercentage } / tasks.size) else 0
        sb.append(" Tugas Selesai       : $completedTasks / ${tasks.size} (${overallProgress}% Progres Keseluruhan)\n")
        sb.append(" Rata-rata Efisiensi : ${if (members.isNotEmpty()) members.map { it.efficiencyScore }.average().toInt() else 0}%\n\n")

        sb.append("📅 AGANEP RAPAT MENDATANG:\n")
        meetings.take(5).forEach { m ->
            sb.append("• [${m.priority}] ${m.title} (${m.startTime} - ${m.endTime})\n")
            sb.append("  Lokasi  : ${m.location}\n")
            sb.append("  Peserta : ${m.attendeeNames}\n\n")
        }

        sb.append("📋 PELACAKAN PROGRES TUGAS UTAMA:\n")
        tasks.forEach { t ->
            sb.append("• ${t.title} [${t.status}] - ${t.progressPercentage}%\n")
            sb.append("  PJ: ${t.assigneeName} (${t.assigneeRole})\n\n")
        }

        sb.append("====================================================\n")
        sb.append("MeetSync Automation Engine - Laporan Kolaborasi Real-Time")
        return sb.toString()
    }

    fun shareReport(context: Context, reportText: String, filename: String, isCsv: Boolean) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Ringkasan MeetSync - $filename")
            putExtra(Intent.EXTRA_TEXT, reportText)
            type = if (isCsv) "text/csv" else "text/plain"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val shareIntent = Intent.createChooser(sendIntent, "Bagikan Laporan MeetSync via").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(shareIntent)
    }
}
