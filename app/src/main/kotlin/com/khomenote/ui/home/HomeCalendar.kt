package com.khomenote.ui.home

import android.content.Context
import com.khomenote.R
import com.khomenote.ui.common.formatDate
import java.time.LocalDate
import java.time.YearMonth

/** 홈 화면 보기 방식 — 목록(D-day 구간별) 또는 월간 달력. */
enum class HomeViewMode { LIST, CALENDAR }

/** 일요일부터 시작하는 달력 칸. 달이 시작하기 전 빈 칸은 null, 마지막 주도 7칸이 되도록 null로 채운다. */
internal fun monthCells(month: YearMonth): List<LocalDate?> {
    val leadingBlanks = month.atDay(1).dayOfWeek.value % 7 // MONDAY=1 .. SUNDAY=7 -> 일요일이 0칸
    val cells = MutableList<LocalDate?>(leadingBlanks) { null }
    for (day in 1..month.lengthOfMonth()) cells.add(month.atDay(day))
    while (cells.size % 7 != 0) cells.add(null)
    return cells
}

/**
 * 날짜 칸 밑에 찍는 점 — 그날 작업들의 D-day 구간을 받아, 지남·알림 기간(주황)이면 true / 그 외(청록)이면 false.
 * 급한 것(주황)이 앞에 오고 최대 3개까지만 찍는다.
 */
internal fun dotUrgencies(bands: List<DueBand>): List<Boolean> =
    bands.map { it == DueBand.OVERDUE || it == DueBand.DUE_SOON }.sortedByDescending { it }.take(3)

/**
 * 달력이 보여주는 달과 선택한 날. ViewModel이 들고 있어서, 이력 줄을 눌러 상세 화면에 갔다가 돌아와도
 * 보던 달·날짜 그대로 다시 열린다.
 */
internal data class CalendarPosition(val month: YearMonth, val selected: LocalDate) {
    /** [deltaMonths]만큼 달을 옮긴다 — 이번 달이면 오늘, 아니면 그 달 1일을 선택한다. */
    fun movedBy(deltaMonths: Long, today: LocalDate): CalendarPosition {
        val next = month.plusMonths(deltaMonths)
        return CalendarPosition(next, if (next == YearMonth.from(today)) today else next.atDay(1))
    }
}

/** "2026년 10월" / "October 2026" */
internal fun monthTitle(context: Context, month: YearMonth): String = context.formatDate(month, R.string.date_month_title)

/** "10월 22일 (목)" / "Oct 22 (Thu)" */
internal fun dayTitle(context: Context, date: LocalDate): String = context.formatDate(date, R.string.date_day_title)

/** 선택한 날짜 제목 옆의 "D-4" / "오늘" / "D+3". */
internal fun relativeDayText(context: Context, daysUntil: Long): String = when {
    daysUntil == 0L -> context.getString(R.string.today)
    daysUntil > 0 -> "D-$daysUntil"
    else -> "D+${-daysUntil}"
}
