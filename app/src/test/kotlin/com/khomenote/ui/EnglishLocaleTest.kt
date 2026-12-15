package com.khomenote.ui

import android.content.Context
import com.khomenote.data.local.entity.ConsumableItemEntity
import com.khomenote.ui.asset.AssetCardSummary
import com.khomenote.ui.asset.cardCountsLabel
import com.khomenote.ui.common.formatReminderTime
import com.khomenote.ui.home.dayTitle
import com.khomenote.ui.home.formatCycleLabel
import com.khomenote.ui.home.formatHistorySubtitle
import com.khomenote.ui.home.monthTitle
import com.khomenote.ui.home.relativeDayText
import com.khomenote.ui.item.formatAverageInterval
import com.khomenote.ui.item.formatTotalCost
import com.khomenote.ui.item.reminderExplanation
import com.khomenote.ui.item.StatValue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** 폰 언어가 한국어가 아니면 기본(values) 영어 문구가 나오는지 — 대표 표기들만 확인한다. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en")
class EnglishLocaleTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun item(cycleDays: Int = 180, monthlyDay: Int? = null, interval: Int = 1, yearlyMonth: Int? = null, yearlyDay: Int? = null, lunar: Boolean? = null) =
        ConsumableItemEntity(
            assetId = 1, name = "x", cycleDays = cycleDays, monthlyDueDay = monthlyDay, monthlyIntervalMonths = interval,
            yearlyDueMonth = yearlyMonth, yearlyDueDay = yearlyDay, isYearlyLunar = lunar,
        )

    @Test
    fun `cycle labels`() {
        assertEquals("Every 6 months", formatCycleLabel(context, item(cycleDays = 180)))
        assertEquals("Every year", formatCycleLabel(context, item(cycleDays = 365)))
        assertEquals("Every 40 days", formatCycleLabel(context, item(cycleDays = 40)))
        assertEquals("Monthly on day 25", formatCycleLabel(context, item(monthlyDay = 25)))
        assertEquals("Every 2 months on day 15", formatCycleLabel(context, item(monthlyDay = 15, interval = 2)))
        assertEquals("Yearly on Dec 16", formatCycleLabel(context, item(yearlyMonth = 12, yearlyDay = 16)))
        // 음력 2월 30일처럼 양력에 없는 날짜도 그대로 쓴다
        assertEquals("Yearly on Feb 30 (lunar, Korean calendar)", formatCycleLabel(context, item(yearlyMonth = 2, yearlyDay = 30, lunar = true)))
    }

    @Test
    fun `dates, time and relative day`() {
        assertEquals("December 2026", monthTitle(context, YearMonth.of(2026, 12)))
        assertEquals("Dec 15 (Tue)", dayTitle(context, LocalDate.of(2026, 12, 15)))
        assertEquals("Today", relativeDayText(context, 0))
        assertEquals("8:00 AM", formatReminderTime(context, 8, 0))
        assertEquals("9:30 PM", formatReminderTime(context, 21, 30))
    }

    @Test
    fun `money and stats`() {
        assertEquals("₩1,200,000 · Coupang", formatHistorySubtitle(context, 1_200_000, "Coupang", null, "Logged"))
        assertEquals(StatValue("₩338", "K"), formatTotalCost(context, 338_000))
        assertEquals(StatValue("₩12.3", "M"), formatTotalCost(context, 12_300_000))
        assertEquals(StatValue("₩9,000", ""), formatTotalCost(context, 9_000))
        assertEquals(StatValue("5.9", "mo"), formatAverageInterval(context, 177.0))
    }

    @Test
    fun `reminder text and card counts`() {
        assertEquals("You'll get reminders 7 days before, 3 days before, 1 day before at 8:00 AM", reminderExplanation(context, 7, "8:00 AM"))
        assertEquals("You'll get a reminder on the day at 8:00 AM", reminderExplanation(context, 0, "8:00 AM"))
        assertEquals("Recurring 4 · One-time 1", cardCountsLabel(context, AssetCardSummary(4, 1, null)))
        assertEquals("No tasks", cardCountsLabel(context, AssetCardSummary.EMPTY))
    }
}
