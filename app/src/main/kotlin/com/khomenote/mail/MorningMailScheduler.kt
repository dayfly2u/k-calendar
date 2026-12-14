package com.khomenote.mail

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.khomenote.notification.ReminderScheduler
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * 아침 요약 메일 예약 — ReminderScheduler(매일 08:00 알림)와 같은 방식으로 OneTimeWorkRequest를 매번 다음 목표
 * 시각으로 다시 건다(workmanager-daily-schedule skill). 알림 워커와는 unique work 이름·설정 저장소를 따로 쓴다.
 */
object MorningMailScheduler {
    private const val UNIQUE_WORK_NAME = "morning_mail_daily"
    private const val PREFS_NAME = "morning_mail_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_LAST_SENT_DATE = "last_sent_date"
    private const val KEY_LAST_ERROR = "last_error"
    private const val DEFAULT_HOUR = 7
    private const val DEFAULT_MINUTE = 30

    /** 보내기 실패(네트워크 등) 후 같은 날 다시 시도하는 간격과, 그날 다시 시도하는 마지막 시각. */
    private const val RETRY_DELAY_MINUTES = 30L
    private const val RETRY_UNTIL_HOUR = 21

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun getTime(context: Context): Pair<Int, Int> =
        prefs(context).getInt(KEY_HOUR, DEFAULT_HOUR) to prefs(context).getInt(KEY_MINUTE, DEFAULT_MINUTE)

    fun lastSentDate(context: Context): LocalDate? =
        prefs(context).getString(KEY_LAST_SENT_DATE, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    internal fun markSent(context: Context, date: LocalDate) {
        prefs(context).edit().putString(KEY_LAST_SENT_DATE, date.toString()).remove(KEY_LAST_ERROR).apply()
    }

    fun lastError(context: Context): String? = prefs(context).getString(KEY_LAST_ERROR, null)

    internal fun recordError(context: Context, message: String) {
        prefs(context).edit().putString(KEY_LAST_ERROR, message).apply()
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) scheduleNext(context) else WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
    }

    fun setTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit().putInt(KEY_HOUR, hour).putInt(KEY_MINUTE, minute).apply()
        if (isEnabled(context)) scheduleNext(context)
    }

    /** 앱 시작 시 호출 — 켜져 있으면 이미 걸린 예약은 그대로 둔다(KEEP). */
    fun ensureScheduled(context: Context) {
        if (!isEnabled(context)) return
        enqueueAt(context, nextRunAt(context), ExistingWorkPolicy.KEEP)
    }

    /** 워커가 끝난 뒤(성공/실패 무관) 또는 설정을 바꿨을 때 다음 목표 시각으로 다시 건다. */
    fun scheduleNext(context: Context) {
        if (!isEnabled(context)) return
        enqueueAt(context, nextRunAt(context), ExistingWorkPolicy.REPLACE)
    }

    /** 오늘 보내지 못했을 때 — 아직 저녁 전이면 30분 뒤 다시, 아니면 내일 목표 시각으로. */
    fun scheduleRetryOrNext(context: Context) {
        if (!isEnabled(context)) return
        val now = ZonedDateTime.now(ReminderScheduler.ZONE)
        val retryAt = now.plusMinutes(RETRY_DELAY_MINUTES)
        if (retryAt.hour < RETRY_UNTIL_HOUR && retryAt.toLocalDate() == now.toLocalDate()) {
            enqueueAt(context, retryAt, ExistingWorkPolicy.REPLACE)
        } else {
            scheduleNext(context)
        }
    }

    private fun nextRunAt(context: Context): ZonedDateTime {
        val (hour, minute) = getTime(context)
        return ReminderScheduler.nextRunAt(ZonedDateTime.now(ReminderScheduler.ZONE), hour, minute)
    }

    private fun enqueueAt(context: Context, runAt: ZonedDateTime, policy: ExistingWorkPolicy) {
        val delayMillis = Duration.between(ZonedDateTime.now(ReminderScheduler.ZONE), runAt).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<MorningMailWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            // 목표 시각에 인터넷이 없으면 연결될 때까지 기다렸다가 보낸다.
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
    }
}
