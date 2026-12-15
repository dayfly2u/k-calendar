package com.khomenote.mail

import com.khomenote.ui.item.averageIntervalDays
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** 메일에 들어갈 할 일 하나 — 주기성작업은 다음 예정일, 일회성작업은 그 날짜. [title]은 "대상 · 작업". */
data class MorningMailTask(
    val dueDate: LocalDate,
    val title: String,
    val details: MorningMailDetails? = null,
    /** 이 작업의 알림 기간(일) — 예정일까지 이 날수 안으로 들어오면 "챙길 때"(홈 화면 `dueBandFor`와 같은 기준). */
    val reminderLeadDays: Int = 7,
)

/**
 * 항목 아래에 붙는 설명 — 주기, 알림 설정, 지난 완료 기록. 메모·구매처는 넣지 않는다(메모에 카드번호·주소 등이 있을 수 있음).
 * [history]는 순서 상관없음(본문에서 최근 것부터 정렬).
 */
data class MorningMailDetails(val cycleLabel: String, val reminderLabel: String, val history: List<MorningMailRecord>)

data class MorningMailRecord(val date: LocalDate, val price: Long? = null)

/** 최근 이력을 몇 개까지 보여주는지. */
internal const val RECENT_HISTORY_LIMIT = 5

private val HISTORY_DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd")

data class MorningMail(val subject: String, val body: String)

/**
 * 아침 요약 메일의 제목/본문(text/plain). 아침 브리핑이 제목 형식으로 메일을 찾으므로 형식을 바꾸지 않는다:
 * `[K-Calendar] 2026-12-15 오늘 2개 · 지난 1개 · 챙길 때 3개`.
 * "챙길 때"는 홈 화면과 같은 기준 — 알림 기간에 들어온(예정일까지 남은 날 ≤ 알림 기간) 작업. 작업마다 기간이 다르다.
 * 할 일이 하나도 없어도 메일은 보낸다("오늘 할 일 없음") — 메일이 안 오면 앱이 안 돈 것으로 알 수 있게.
 */
fun buildMorningMail(tasks: List<MorningMailTask>, today: LocalDate, subjectPrefix: String = "[K-Calendar]"): MorningMail {
    val todayTasks = tasks.filter { it.dueDate == today }.sortedBy { it.title }
    val overdue = tasks.filter { it.dueDate.isBefore(today) }.sortedWith(compareBy({ it.dueDate }, { it.title }))
    val upcoming = tasks
        .filter { it.dueDate.isAfter(today) && ChronoUnit.DAYS.between(today, it.dueDate) <= it.reminderLeadDays }
        .sortedWith(compareBy({ it.dueDate }, { it.title }))

    val subject = "$subjectPrefix $today 오늘 ${todayTasks.size}개 · 지난 ${overdue.size}개 · 챙길 때 ${upcoming.size}개"

    val body = buildString {
        append("[오늘]\n")
        if (todayTasks.isEmpty()) append("- 오늘 할 일 없음\n") else todayTasks.forEach { appendTask("- ${it.title}", it) }
        append("\n[지난 일]\n")
        if (overdue.isEmpty()) {
            append("- 없음\n")
        } else {
            overdue.forEach { appendTask("- ${it.title} (${ChronoUnit.DAYS.between(it.dueDate, today)}일 지남)", it) }
        }
        append("\n[챙길 때]\n")
        if (upcoming.isEmpty()) {
            append("- 없음\n")
        } else {
            upcoming.forEach { appendTask("- ${formatShortDate(it.dueDate)} ${it.title} (${ChronoUnit.DAYS.between(today, it.dueDate)}일 남음)", it) }
        }
    }
    return MorningMail(subject, body)
}

/** 항목 첫 줄(아침 브리핑이 읽는 형식 그대로) + 있으면 들여쓴 설명 줄들. */
private fun StringBuilder.appendTask(headline: String, task: MorningMailTask) {
    append(headline).append('\n')
    val details = task.details ?: return
    append("    주기: ${details.cycleLabel}\n")
    append("    알림: ${details.reminderLabel}\n")
    if (details.history.isEmpty()) {
        append("    이력: 없음\n")
        return
    }
    append("    이력 요약: ${formatHistorySummary(details.history)}\n")
    append("    최근 이력:\n")
    details.history.sortedByDescending { it.date }.take(RECENT_HISTORY_LIMIT).forEach { record ->
        val price = record.price?.let { " · ${String.format(Locale.US, "%,d", it)}원" } ?: ""
        append("      ${record.date.format(HISTORY_DATE)}$price\n")
    }
}

/** "총 4회 · 처음 2024.03.02 · 마지막 2026.06.10 · 평균 간격 5.8개월" (기록이 1개면 평균 간격 없음). */
internal fun formatHistorySummary(history: List<MorningMailRecord>): String {
    val dates = history.map { it.date }.sorted()
    if (dates.size == 1) return "총 1회 · ${dates.first().format(HISTORY_DATE)}"
    // 메일은 앱 언어와 상관없이 한국어로 보낸다 — 화면용 formatAverageInterval(앱 언어)과 같은 기준을 한국어로 고정해 쓴다.
    val days = averageIntervalDays(dates) ?: 0.0
    val average = if (days < 45) "${Math.round(days)}일" else String.format(Locale.US, "%.1f개월", days / 30)
    return "총 ${dates.size}회 · 처음 ${dates.first().format(HISTORY_DATE)} · 마지막 ${dates.last().format(HISTORY_DATE)}" +
        " · 평균 간격 $average"
}

/** "7·3·1일 전 · 오전 8:00", 알림 기간이 0이면 "당일 · 오전 8:00". */
internal fun formatReminderLabel(leadDays: Int, milestones: List<Int>, timeLabel: String): String =
    if (leadDays <= 0) "당일 · $timeLabel" else milestones.joinToString("·") + "일 전 · $timeLabel"

/** "12/17(목)" */
internal fun formatShortDate(date: LocalDate): String =
    "${date.monthValue}/${date.dayOfMonth}(${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)})"
