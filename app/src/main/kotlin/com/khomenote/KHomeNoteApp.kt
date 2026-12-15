package com.khomenote

import android.app.Application
import com.khomenote.notification.ReminderScheduler
import com.khomenote.notification.createReminderChannel

class KHomeNoteApp : Application() {
    override fun onCreate() {
        super.onCreate()
        createReminderChannel(this)
        ReminderScheduler.ensureScheduled(this)
        FlavorFeatures.onAppCreate(this) // mine 빌드: 아침 요약 메일 예약, store 빌드: 없음
    }
}
