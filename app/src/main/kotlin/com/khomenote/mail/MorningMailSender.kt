package com.khomenote.mail

import android.content.Context
import com.google.android.gms.auth.UserRecoverableAuthException
import com.khomenote.di.AppContainer
import com.khomenote.domain.DueDateCalculator
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * 아침 요약 메일을 만들어 보낸다. 데이터는 ReminderWorker가 보는 것과 같다(주기성작업은 DueDateCalculator로 다음
 * 예정일, 일회성작업은 알림을 켠 repair_records) — 읽기만 하고 lastNotified 같은 알림 기록은 건드리지 않는다.
 * 잠시 멈춘 주기성작업은 뺀다.
 */
class MorningMailSender(
    private val context: Context,
    private val auth: GoogleMailAuth = GoogleMailAuth(context),
    private val gmail: GmailApi = GmailApi(),
) {
    suspend fun collectTasks(today: LocalDate): List<MorningMailTask> {
        val container = AppContainer.getInstance(context)
        val recurring = container.consumableItemRepository.getAllWithStatus().first()
            .filter { it.item.pausedSince == null }
            .map { status ->
                val item = status.item
                MorningMailTask(
                    dueDate = DueDateCalculator.nextDueDate(
                        itemCreatedAt = item.createdAt,
                        cycleDays = item.cycleDays,
                        latestRecordDate = status.latestRecordDate,
                        monthlyDueDay = item.monthlyDueDay,
                        monthlyIntervalMonths = item.monthlyIntervalMonths,
                        yearlyDueMonth = item.yearlyDueMonth,
                        yearlyDueDay = item.yearlyDueDay,
                        yearlyDueIsLunar = item.isYearlyLunar == true,
                        resumedAt = item.resumedAt,
                    ),
                    title = "${status.assetName} · ${item.name}",
                )
            }
        val oneTime = container.repairRecordRepository.getPendingReminders().first().map {
            MorningMailTask(dueDate = it.record.date, title = "${it.assetName} · ${it.record.name}")
        }
        // 메일은 오늘·지난·7일 안만 보여주므로 그 밖의 먼 일정은 buildMorningMail에서 걸러진다.
        return recurring + oneTime
    }

    /** 메일 한 통을 보낸다. 받는 주소는 연결한 구글 계정 자신(공개 저장소라 주소를 코드에 적지 않는다). */
    suspend fun send(today: LocalDate, isTest: Boolean = false) {
        val to = auth.connectedEmail() ?: throw SignInRequiredException("구글 계정 연결이 필요해요")
        // 테스트 메일은 아침 브리핑이 하루치 메일로 착각하지 않게 제목 머리를 다르게 한다(본문은 같음).
        val mail = buildMorningMail(collectTasks(today), today, if (isTest) "[K-Calendar 테스트]" else "[K-Calendar]")
        try {
            sendWithFreshToken(to, mail)
        } catch (e: UserRecoverableAuthException) {
            // 백그라운드에서는 동의 화면을 띄울 수 없다 — 설정에서 다시 연결해야 한다.
            throw SignInRequiredException("구글 권한을 다시 허용해야 해요 — 계정을 다시 연결해 주세요")
        }
    }

    private suspend fun sendWithFreshToken(to: String, mail: MorningMail) {
        val token = auth.gmailAccessToken()
        try {
            gmail.sendPlainText(token, to, mail.subject, mail.body)
        } catch (e: GmailUnauthorizedException) {
            auth.invalidateToken(token)
            gmail.sendPlainText(auth.gmailAccessToken(), to, mail.subject, mail.body)
        }
    }
}
