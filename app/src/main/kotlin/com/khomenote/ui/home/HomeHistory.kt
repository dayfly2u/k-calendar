package com.khomenote.ui.home

import android.content.Context
import com.khomenote.R
import com.khomenote.data.local.dto.RepairRecordWithAsset
import com.khomenote.data.local.dto.ReplacementRecordWithItem
import com.khomenote.ui.asset.cycleLengthDays
import com.khomenote.ui.common.formatWon
import java.time.LocalDate

/** 달력 "한 일"의 종류 — 주기성작업의 이력(교체/구매 기록) 또는 끝낸 일회성작업. */
enum class HistoryKind { RECURRING, ONE_TIME }

/**
 * 홈 달력의 "한 일" 한 줄. [targetId]는 눌렀을 때 열 화면을 정한다 —
 * RECURRING이면 주기성작업 id(주기성작업 상세), ONE_TIME이면 대상 id(대상 상세).
 */
data class HistoryRowUiModel(
    val date: LocalDate,
    val title: String,
    /** 둘째 줄 재료 — 문구는 화면 언어로 그릴 때 [historySubtitle]이 만든다. */
    val price: Long?,
    val vendor: String?,
    val memo: String?,
    val categoryId: Long,
    val kind: HistoryKind,
    val targetId: Long,
    /** 긴 주기(2개월 초과) 주기성작업의 이력 — 달력에서 속이 빈 빨간 마름모로 찍는다. */
    val isLongCycle: Boolean = false,
)

/**
 * 한 일 줄의 둘째 줄: "1,200,000원 · 쿠팡". 구매처가 없으면 메모 첫 줄을 대신 쓰고, 구매처/메모의 줄바꿈은
 * 첫 줄만 보여준다(예전 버전에서 여러 줄로 적어 둔 기록). 아무것도 없으면 [fallback].
 */
internal fun formatHistorySubtitle(context: Context, price: Long?, vendor: String?, memo: String?, fallback: String): String {
    val parts = listOfNotNull(
        price?.let { context.formatWon(it) },
        firstNonBlankLine(vendor) ?: firstNonBlankLine(memo),
    )
    return if (parts.isEmpty()) fallback else parts.joinToString(" · ")
}

/** 한 일 줄의 둘째 줄 — 아무것도 없으면 주기성작업은 "이력 기록", 일회성작업은 "완료". */
internal fun historySubtitle(context: Context, row: HistoryRowUiModel): String = formatHistorySubtitle(
    context, row.price, row.vendor, row.memo,
    fallback = context.getString(
        if (row.kind == HistoryKind.RECURRING) R.string.history_fallback_recurring else R.string.history_fallback_onetime,
    ),
)

private fun firstNonBlankLine(text: String?): String? =
    text?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

internal fun ReplacementRecordWithItem.toHistoryRow() = HistoryRowUiModel(
    date = record.date,
    title = "$assetName · $itemName",
    price = record.price,
    vendor = record.vendor,
    memo = record.memo,
    categoryId = categoryId,
    kind = HistoryKind.RECURRING,
    targetId = record.consumableItemId,
    isLongCycle = cycleLengthDays(itemCycleDays, itemMonthlyDueDay, itemMonthlyIntervalMonths, itemYearlyDueMonth) >
        LONG_CYCLE_THRESHOLD_DAYS,
)

internal fun RepairRecordWithAsset.toHistoryRow() = HistoryRowUiModel(
    date = record.date,
    title = "$assetName · ${record.name}",
    price = record.price,
    vendor = record.vendor,
    memo = record.memo,
    categoryId = categoryId,
    kind = HistoryKind.ONE_TIME,
    targetId = record.assetId,
)

/**
 * 날짜 칸 밑 표시 — URGENT·LONG_CYCLE·UPCOMING은 채운 점(예정), HISTORY는 속이 빈 작은 원(지난 이력),
 * LONG_CYCLE_HISTORY는 긴 주기 작업의 지난 이력(속이 빈 빨간 마름모 — 기록해도 마름모 유지, 사용자 결정).
 * 선언 순서가 곧 찍는 순서다(급한 것 → 긴 주기 → 그 외 → 이력).
 */
internal enum class DayMarker { LONG_CYCLE, URGENT, UPCOMING, LONG_CYCLE_HISTORY, HISTORY }

/** 2개월(60일)을 넘는 주기 — 매년 작업, "3개월마다"처럼 오래 걸러 돌아오는 중요한 일. 달력에서 빨간 점으로 찍는다. */
internal const val LONG_CYCLE_THRESHOLD_DAYS = 60

/**
 * 예정 작업 하나의 점 — 긴 주기는 알림 기간·지남이어도 항상 빨간 마름모(LONG_CYCLE, 눈에 잘 띄게 — 사용자 결정),
 * 그 외 지남·알림 기간이면 주황(URGENT), 나머지 청록(UPCOMING).
 * [longCycles]는 [bands]와 같은 순서로 "긴 주기 작업인지"를 담는다(일회성작업은 false).
 * 긴 주기 → 급한 것 → 나머지 예정 → 이력 순으로 최대 3개까지만 찍는다.
 */
internal fun dayMarkers(
    bands: List<DueBand>,
    historyCount: Int,
    longCycles: List<Boolean> = List(bands.size) { false },
    longCycleHistoryCount: Int = 0,
): List<DayMarker> {
    val due = bands.mapIndexed { i, band ->
        when {
            longCycles.getOrElse(i) { false } -> DayMarker.LONG_CYCLE
            band == DueBand.OVERDUE || band == DueBand.DUE_SOON -> DayMarker.URGENT
            else -> DayMarker.UPCOMING
        }
    }.sortedBy { it.ordinal }
    // historyCount는 이력 전체 개수, 그중 longCycleHistoryCount개는 마름모로 바꿔 먼저 찍는다.
    val longHistory = longCycleHistoryCount.coerceIn(0, historyCount)
    return (due + List(longHistory) { DayMarker.LONG_CYCLE_HISTORY } + List(historyCount - longHistory) { DayMarker.HISTORY }).take(3)
}
