package com.khomenote.ui.home

import android.content.Context
import androidx.annotation.StringRes
import com.khomenote.R
import com.khomenote.data.local.entity.ConsumableItemEntity
import com.khomenote.data.local.entity.RepairRecordEntity
import com.khomenote.ui.common.appLocale
import com.khomenote.ui.common.formatDate
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

/**
 * D-day 배지 색(dDayStyle)과 홈 화면 섹션 분류가 항상 같은 기준을 쓰도록 공유하는 구간.
 * 기준은 redesign-brief.md 1장 표(= 기존 v0.4.12 기준)와 동일하다 — 숫자를 바꾸면 이 파일만 고치면
 * 배지 색과 섹션 분류 양쪽에 다 반영된다.
 */
enum class DueBand(@StringRes val titleRes: Int) {
    OVERDUE(R.string.band_overdue),
    DUE_SOON(R.string.band_due_soon),
    WITHIN_MONTH(R.string.band_within_month),
    WITHIN_3_MONTHS(R.string.band_within_3_months),
    LATER(R.string.band_later),
}

fun dueBandFor(daysUntilDue: Long, reminderLeadDays: Int): DueBand = when {
    daysUntilDue < 0 -> DueBand.OVERDUE
    daysUntilDue <= reminderLeadDays -> DueBand.DUE_SOON
    daysUntilDue <= 31 -> DueBand.WITHIN_MONTH
    daysUntilDue <= 100 -> DueBand.WITHIN_3_MONTHS
    else -> DueBand.LATER
}

data class HomeSummaryCounts(val overdue: Int, val dueSoon: Int, val withinMonth: Int)

fun List<HomeRowUiModel>.summaryCounts(): HomeSummaryCounts =
    map { dueBandFor(it.daysUntilDue, it.reminderLeadDays) }.toSummaryCounts()

internal fun List<DueBand>.toSummaryCounts(): HomeSummaryCounts = HomeSummaryCounts(
    overdue = count { it == DueBand.OVERDUE },
    dueSoon = count { it == DueBand.DUE_SOON },
    withinMonth = count { it == DueBand.WITHIN_MONTH },
)

internal fun <T> List<Pair<DueBand, T>>.groupedByBand(): List<Pair<DueBand, List<T>>> {
    val byBand = groupBy({ it.first }, { it.second })
    return DueBand.entries.mapNotNull { band ->
        val items = byBand[band] ?: return@mapNotNull null
        if (items.isEmpty()) null else band to items
    }
}

fun <T : HomeRowUiModel> List<T>.groupedBySection(): List<Pair<DueBand, List<T>>> =
    sortedBy { it.dueDate }
        .map { dueBandFor(it.daysUntilDue, it.reminderLeadDays) to it }
        .groupedByBand()

/**
 * 홈 목록(LazyColumn)에서 [target] 구간의 섹션 제목이 몇 번째 항목인지. 구간마다 항목이 2개(제목, 카드)씩이라
 * [presentBands](실제로 보이는 구간들, 정해진 순서)에서의 위치 × 2다. 그 구간이 목록에 없으면 null.
 */
internal fun sectionHeaderIndex(presentBands: List<DueBand>, target: DueBand): Int? =
    presentBands.indexOf(target).takeIf { it >= 0 }?.let { it * 2 }

/**
 * "11월 14일" / "Nov 14" — 월·일만(연도 없이). 음력 날짜(예: 2월 30일)처럼 실제 양력 날짜가 아닐 수 있어서
 * 날짜 객체로 만들지 않고 월 이름 + 일로 쓴다.
 */
fun formatMonthDay(context: Context, month: Int, day: Int): String =
    context.getString(R.string.month_day, Month.of(month).getDisplayName(TextStyle.SHORT, context.appLocale()), day)

/**
 * 홈 목록 행의 둘째 줄에 쓰는 주기 설명. AssetDetailScreen.formatCycle()은 "1yr 3m"처럼 자산
 * 상세 화면에서 소모품 이름 옆에 붙이는 짧은 영문 축약형이라, 여기서는 완전한 한국어 문장으로
 * 새로 만든다(둘은 쓰이는 화면이 달라서 같은 함수를 억지로 재사용하지 않는다).
 */
fun formatRecurringSubtitle(context: Context, item: ConsumableItemEntity, latestRecordDate: LocalDate?): String {
    val cycleLabel = formatCycleLabel(context, item)
    if (item.monthlyDueDay != null || item.yearlyDueMonth != null) return cycleLabel
    val lastDoneLabel = latestRecordDate?.let {
        " · " + context.getString(R.string.last_done_on, context.formatDate(it, R.string.date_month_day))
    } ?: ""
    return "$cycleLabel$lastDoneLabel"
}

/** "매달 25일" / "매년 11월 14일(음력)" / "6개월마다" — 주기 방식에 맞는 한국어 주기 표기(홈 둘째 줄, 대상 상세 공통). */
fun formatCycleLabel(context: Context, item: ConsumableItemEntity): String {
    item.monthlyDueDay?.let { day ->
        val months = item.monthlyIntervalMonths
        return if (months > 1) context.getString(R.string.cycle_every_n_months_day, months, day)
        else context.getString(R.string.cycle_monthly_day, day)
    }
    item.yearlyDueMonth?.let { month ->
        val yearly = context.getString(R.string.cycle_yearly, formatMonthDay(context, month, item.yearlyDueDay ?: 1))
        return if (item.isYearlyLunar == true) context.getString(R.string.lunar_suffix, yearly) else yearly
    }
    return formatInterval(context, item.cycleDays)
}

// cycleDays를 "1년마다"/"6개월마다"/"40일마다"처럼 깔끔하게 나눠지는 가장 큰 단위 하나로 표현한다.
// 365일의 배수면 년, 30일의 배수면 개월, 그 외에는 일 단위로 그대로 보여준다.
internal fun formatInterval(context: Context, cycleDays: Int): String {
    val res = context.resources
    return when {
        cycleDays > 0 && cycleDays % 365 == 0 -> (cycleDays / 365).let { res.getQuantityString(R.plurals.every_n_years, it, it) }
        cycleDays > 0 && cycleDays % 30 == 0 -> (cycleDays / 30).let { res.getQuantityString(R.plurals.every_n_months, it, it) }
        else -> res.getQuantityString(R.plurals.every_n_days, cycleDays, cycleDays)
    }
}

fun formatOneTimeSubtitle(context: Context, record: RepairRecordEntity): String {
    val dateLabel = context.formatDate(record.date, R.string.date_month_day)
    val memoPreview = record.memo?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
    return "$dateLabel$memoPreview"
}
