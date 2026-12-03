package com.khomenote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "consumable_items",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("assetId")],
)
data class ConsumableItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetId: Long,
    val name: String,
    val cycleDays: Int,
    // null이면 cycleDays 기반 주기(간격), 값이 있으면 "매달 이 날짜" 고정 주기 — 두 방식은 배타적이다.
    val monthlyDueDay: Int? = null,
    // monthlyDueDay와 함께 쓰는 "N달마다"(1 = 매달). 매달 모드가 아니면 쓰이지 않는다.
    @ColumnInfo(defaultValue = "1")
    val monthlyIntervalMonths: Int = 1,
    // 생일/기념일처럼 "매년 이 날짜" 고정 주기. monthlyDueDay와 마찬가지로 cycleDays와는 배타적이며,
    // 둘 다 값이 있을 땐 monthlyDueDay가 우선한다(DueDateCalculator 참고). 항상 둘 다 null이거나 둘 다 값이 있다.
    val yearlyDueMonth: Int? = null,
    val yearlyDueDay: Int? = null,
    // true면 yearlyDueMonth/yearlyDueDay를 음력 월/일로 해석해서 매년 그에 해당하는 양력 날짜로 환산한다
    // (생일/제사처럼 음력으로 챙기는 날짜용). null/false면 기존처럼 양력 월/일 그대로 쓴다.
    val isYearlyLunar: Boolean? = null,
    val reminderLeadDays: Int = 7,
    val memo: String? = null,
    val createdAt: LocalDate = LocalDate.now(),
    // 알림은 reminderLeadDays를 절반씩 줄인 여러 시점(예: 14일 전 -> 14,7,3,1일 전)마다 온다.
    // lastNotifiedForDate는 "그 알림들이 어느 교체 주기(다음 예정일)에 대한 것인지", lastNotifiedMilestoneDays는
    // "그 주기 안에서 가장 최근에 보낸 시점(며칠 전)"을 기록해서 같은 시점에 중복 알림이 안 가게 한다.
    val lastNotifiedForDate: LocalDate? = null,
    val lastNotifiedMilestoneDays: Int? = null,
    val sortOrder: Int = 0,
    // "잠시 멈춤": 값이 있으면 그날부터 멈춘 상태 — 홈·달력·알림에서 빠지고 대상 상세에만 "멈춤"으로 남는다.
    val pausedSince: LocalDate? = null,
    // 마지막으로 멈춤을 푼 날. 그 뒤로 완료 기록이 없으면 다음 예정일을 이 날 새로 만든 것처럼 다시 계산한다
    // (DueDateCalculator의 resumedAt).
    val resumedAt: LocalDate? = null,
)
