package com.khomenote.mail

import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** 메일에 들어갈 할 일 하나 — 주기성작업은 다음 예정일, 일회성작업은 그 날짜. [title]은 "대상 · 작업". */
data class MorningMailTask(val dueDate: LocalDate, val title: String)

data class MorningMail(val subject: String, val body: String)

/** 앞으로 며칠까지를 "앞으로 N일"로 묶는지. */
internal const val UPCOMING_DAYS = 7L

/**
 * 아침 요약 메일의 제목/본문(text/plain). 아침 브리핑이 제목 형식으로 메일을 찾으므로 형식을 바꾸지 않는다:
 * `[K-Calendar] 2026-12-15 오늘 2개 · 지난 1개 · 7일 내 3개`.
 * 할 일이 하나도 없어도 메일은 보낸다("오늘 할 일 없음") — 메일이 안 오면 앱이 안 돈 것으로 알 수 있게.
 */
fun buildMorningMail(tasks: List<MorningMailTask>, today: LocalDate, subjectPrefix: String = "[K-Calendar]"): MorningMail {
    val todayTasks = tasks.filter { it.dueDate == today }.sortedBy { it.title }
    val overdue = tasks.filter { it.dueDate.isBefore(today) }.sortedWith(compareBy({ it.dueDate }, { it.title }))
    val upcoming = tasks
        .filter { it.dueDate.isAfter(today) && !it.dueDate.isAfter(today.plusDays(UPCOMING_DAYS)) }
        .sortedWith(compareBy({ it.dueDate }, { it.title }))

    val subject = "$subjectPrefix $today 오늘 ${todayTasks.size}개 · 지난 ${overdue.size}개 · 7일 내 ${upcoming.size}개"

    val body = buildString {
        append("[오늘]\n")
        if (todayTasks.isEmpty()) append("- 오늘 할 일 없음\n") else todayTasks.forEach { append("- ${it.title}\n") }
        append("\n[지난 일]\n")
        if (overdue.isEmpty()) {
            append("- 없음\n")
        } else {
            overdue.forEach { append("- ${it.title} (${ChronoUnit.DAYS.between(it.dueDate, today)}일 지남)\n") }
        }
        append("\n[앞으로 7일]\n")
        if (upcoming.isEmpty()) {
            append("- 없음\n")
        } else {
            upcoming.forEach { append("- ${formatShortDate(it.dueDate)} ${it.title}\n") }
        }
    }
    return MorningMail(subject, body)
}

/** "12/17(목)" */
internal fun formatShortDate(date: LocalDate): String =
    "${date.monthValue}/${date.dayOfMonth}(${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)})"
