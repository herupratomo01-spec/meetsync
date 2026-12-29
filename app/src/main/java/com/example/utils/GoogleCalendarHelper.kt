package com.example.utils

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.data.model.Meeting

object GoogleCalendarHelper {

    fun syncToGoogleCalendar(context: Context, meeting: Meeting) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "📅 [MeetSync] ${meeting.title}")
            putExtra(CalendarContract.Events.DESCRIPTION, meeting.description)
            putExtra(CalendarContract.Events.EVENT_LOCATION, meeting.location)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, meeting.dateMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, meeting.dateMillis + 3600000L) // 1 hour default
            putExtra(CalendarContract.Events.ACCESS_LEVEL, CalendarContract.Events.ACCESS_PUBLIC)
            putExtra(CalendarContract.Events.AVAILABILITY, CalendarContract.Events.AVAILABILITY_BUSY)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            // Fallback to general intent
            context.startActivity(Intent.createChooser(intent, "Buka Google Kalender").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        }
    }
}
