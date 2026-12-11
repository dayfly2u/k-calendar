package com.khomenote.data.local.dto

import androidx.room.Embedded
import com.khomenote.data.local.entity.ReplacementRecordEntity

/** 주기성작업의 이력(교체/구매 기록) 한 건과, 그 작업·대상 이름·카테고리 — 홈 달력의 "한 일" 표시용. */
data class ReplacementRecordWithItem(
    @Embedded val record: ReplacementRecordEntity,
    val itemName: String,
    val assetName: String,
    val categoryId: Long,
    // 달력에서 긴 주기 작업의 이력을 마름모로 찍기 위한 그 작업의 주기 정보(cycleLengthDays 계산용).
    val itemCycleDays: Int = 30,
    val itemMonthlyDueDay: Int? = null,
    val itemMonthlyIntervalMonths: Int = 1,
    val itemYearlyDueMonth: Int? = null,
)
