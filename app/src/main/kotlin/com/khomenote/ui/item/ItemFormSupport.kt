package com.khomenote.ui.item

import android.content.Context
import androidx.annotation.StringRes
import com.khomenote.R
import com.khomenote.domain.ReminderTargetSelector
import com.khomenote.ui.home.formatMonthDay

/** 주기성작업 추가 화면 맨 위 "빠른 선택" 칩 — 누르면 이름·주기·알림 기본값을 채운다. 날짜가 null이면 그 칸은 건드리지 않는다. */
internal data class QuickPick(
    @StringRes val chipLabelRes: Int,
    /** 고르면 이름 칸에 채울 이름 — 그 순간의 앱 언어로 채우고, 저장된 뒤엔 사용자 데이터라 다시 번역하지 않는다. */
    @StringRes val nameRes: Int,
    val mode: CycleMode,
    val cycleValue: Int = 0,
    val cycleUnit: CycleUnit = CycleUnit.MONTHS,
    val monthlyDay: Int? = null,
    val yearlyMonth: Int? = null,
    val yearlyDay: Int? = null,
    val reminderLeadDays: Int = 7,
)

internal val QUICK_PICKS = listOf(
    QuickPick(R.string.quick_birthday_chip, R.string.quick_birthday_name, CycleMode.YEARLY, reminderLeadDays = 7),
    QuickPick(R.string.quick_card_chip, R.string.quick_card_name, CycleMode.MONTHLY, monthlyDay = 25, reminderLeadDays = 3),
    QuickPick(R.string.quick_oil_chip, R.string.quick_oil_name, CycleMode.INTERVAL, cycleValue = 6, cycleUnit = CycleUnit.MONTHS, reminderLeadDays = 14),
    QuickPick(R.string.quick_water_chip, R.string.quick_water_name, CycleMode.INTERVAL, cycleValue = 4, cycleUnit = CycleUnit.MONTHS, reminderLeadDays = 7),
    QuickPick(R.string.quick_ac_chip, R.string.quick_ac_name, CycleMode.INTERVAL, cycleValue = 1, cycleUnit = CycleUnit.YEARS, reminderLeadDays = 14),
    QuickPick(R.string.quick_insurance_chip, R.string.quick_insurance_name, CycleMode.YEARLY, reminderLeadDays = 30),
)

/** "7일 전, 3일 전, 1일 전 오전 8:00에 알림이 와요" — 실제 알림 시점(ReminderTargetSelector)과 설정의 확인 시각을 그대로 보여준다. */
internal fun reminderExplanation(context: Context, leadDays: Int, timeLabel: String): String {
    if (leadDays <= 0) return context.getString(R.string.reminder_explain_same_day, timeLabel)
    val points = ReminderTargetSelector.reminderMilestones(leadDays)
        .joinToString(", ") { context.resources.getQuantityString(R.plurals.reminder_days_before, it, it) }
    return context.getString(R.string.reminder_explain_points, points, timeLabel)
}

/** 다음 날짜 미리보기 카드의 보조 설명 한 줄. */
internal fun nextDateNote(
    context: Context,
    mode: CycleMode,
    isLunar: Boolean,
    month: Int?,
    day: Int?,
    monthlyDay: Int?,
    monthlyInterval: Int = 1,
): String = when (mode) {
    CycleMode.YEARLY -> {
        // 아직 입력 중이라 월이 비었거나 범위를 벗어나면 숫자 그대로 보여준다.
        val monthDay = if (month != null && month in 1..12) formatMonthDay(context, month, day ?: 1) else "$month/$day"
        context.getString(if (isLunar) R.string.note_yearly_lunar else R.string.note_yearly, monthDay)
    }
    CycleMode.MONTHLY ->
        if (monthlyInterval > 1) context.getString(R.string.note_every_n_months, monthlyInterval, monthlyDay ?: 0)
        else context.getString(R.string.note_monthly, monthlyDay ?: 0)
    CycleMode.INTERVAL -> context.getString(R.string.note_interval)
}
