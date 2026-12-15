package com.khomenote.ui.item

import android.content.Context
import com.khomenote.R
import com.khomenote.data.local.entity.ConsumableItemEntity
import com.khomenote.ui.common.appLocale
import com.khomenote.domain.DueDateCalculator
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** 숫자와 단위를 따로 그리기 위한 쌍 — 시안은 숫자는 Outfit 20sp, 단위는 12sp로 다르게 보여준다. */
internal data class StatValue(val number: String, val unit: String)

private val EMPTY_STAT = StatValue("-", "")

/**
 * 완료 기록을 [recordDate]로 남기면 다음 예정일이 언제가 되는지 — 완료 기록 시트의 "다음 예정일은 …로 넘어가요".
 * 다음 예정일은 가장 최근 기록 기준이므로, 이미 더 최근 기록([otherRecordDates])이 있으면 그 날짜를 따른다.
 */
internal fun nextDueAfterRecord(item: ConsumableItemEntity, otherRecordDates: List<LocalDate>, recordDate: LocalDate): LocalDate =
    DueDateCalculator.nextDueDate(
        itemCreatedAt = item.createdAt,
        cycleDays = item.cycleDays,
        latestRecordDate = (otherRecordDates + recordDate).max(),
        monthlyDueDay = item.monthlyDueDay,
        monthlyIntervalMonths = item.monthlyIntervalMonths,
        yearlyDueMonth = item.yearlyDueMonth,
        yearlyDueDay = item.yearlyDueDay,
        yearlyDueIsLunar = item.isYearlyLunar == true,
        resumedAt = item.resumedAt,
    )

/** 기록 날짜들 사이의 평균 간격(일). 연속한 기록 간격의 평균 = (마지막 − 처음) / (개수 − 1). 기록이 2개 미만이면 null. */
internal fun averageIntervalDays(dates: List<LocalDate>): Double? {
    if (dates.size < 2) return null
    val sorted = dates.sorted()
    return ChronoUnit.DAYS.between(sorted.first(), sorted.last()).toDouble() / (sorted.size - 1)
}

/** 45일 미만은 일 단위, 그 이상은 30일 = 1개월로 환산해 소수 첫째 자리까지. */
internal fun formatAverageInterval(context: Context, averageDays: Double?): StatValue = when {
    averageDays == null -> EMPTY_STAT
    averageDays < 45 -> StatValue(averageDays.roundToInt().toString(), context.getString(R.string.stat_unit_days))
    else -> StatValue(String.format(Locale.US, "%.1f", averageDays / 30), context.getString(R.string.stat_unit_months))
}

/** 1만원 이상은 "33.8" + "만원", 그 미만은 "9,000" + "원". 가격이 적힌 기록이 하나도 없으면 "-". */
internal fun formatTotalCost(context: Context, total: Long?): StatValue = when {
    total == null -> EMPTY_STAT
    // 영어에는 "만" 단위가 없어서 원화를 천(K)·백만(M) 단위로 줄인다: 338,000 → ₩338K, 12,300,000 → ₩12.3M.
    context.appLocale().language != "ko" -> when {
        total >= 1_000_000 -> StatValue("₩" + String.format(Locale.US, "%.1f", total / 1_000_000.0).removeSuffix(".0"), "M")
        total >= 10_000 -> StatValue("₩" + String.format(Locale.US, "%.0f", total / 1_000.0), "K")
        else -> StatValue(String.format(Locale.US, "₩%,d", total), "")
    }
    total >= 10_000 -> StatValue(String.format(Locale.US, "%.1f", total / 10_000.0), "만원")
    else -> StatValue(String.format(Locale.US, "%,d", total), "원")
}
