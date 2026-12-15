package com.khomenote.ui.common

import android.content.Context
import com.khomenote.R

/** 24시간제 (시, 분)을 "오전 8:00" / "8:00 AM" 형태로. 0시는 오전 12:00, 12시는 오후 12:00. */
fun formatReminderTime(context: Context, hour: Int, minute: Int): String {
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    return context.getString(if (hour < 12) R.string.time_am else R.string.time_pm, hour12, minute.toString().padStart(2, '0'))
}
