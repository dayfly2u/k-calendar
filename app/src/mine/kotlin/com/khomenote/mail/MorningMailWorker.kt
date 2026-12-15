package com.khomenote.mail

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.khomenote.notification.ReminderScheduler
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

private const val TAG = "MorningMailWorker"

/** 매일 아침 요약 메일을 한 번 보낸다. 같은 날 두 번 보내지 않도록 마지막 발송 날짜를 확인·저장한다. */
class MorningMailWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!MorningMailScheduler.isEnabled(context)) return Result.success()
        val today = LocalDate.now(ReminderScheduler.ZONE)
        if (MorningMailScheduler.lastSentDate(context) == today) {
            MorningMailScheduler.scheduleNext(context)
            return Result.success()
        }
        return try {
            MorningMailSender(context).send(today)
            MorningMailScheduler.markSent(context, today)
            MorningMailScheduler.scheduleNext(context)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SignInRequiredException) {
            Log.w(TAG, "Morning mail needs sign-in", e)
            MorningMailScheduler.recordError(context, e.message ?: "구글 계정 연결이 필요해요")
            // 다시 시도해도 같은 결과라 오늘은 포기하고 내일 목표 시각으로 넘어간다.
            MorningMailScheduler.scheduleNext(context)
            Result.failure()
        } catch (e: Exception) {
            Log.w(TAG, "Morning mail failed", e)
            MorningMailScheduler.recordError(context, "보내기 실패: ${e.message ?: e.javaClass.simpleName}")
            MorningMailScheduler.scheduleRetryOrNext(context)
            Result.failure()
        }
    }
}
