package com.khomenote.ui.item

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.khomenote.data.local.entity.ConsumableItemEntity
import com.khomenote.data.repository.AssetRepository
import com.khomenote.data.repository.CategoryRepository
import com.khomenote.data.repository.ConsumableItemRepository
import com.khomenote.domain.DueDateCalculator
import com.khomenote.notification.ReminderScheduler
import com.khomenote.ui.common.FormCard
import com.khomenote.ui.common.FormTopBar
import com.khomenote.ui.common.ITEM_MEMO_MAX_LINES
import com.khomenote.ui.common.KFilterChip
import com.khomenote.ui.common.KTextField
import com.khomenote.ui.common.NumberBox
import com.khomenote.ui.common.RadioSegment
import com.khomenote.ui.common.SegmentedTabs
import com.khomenote.ui.common.StepperButton
import com.khomenote.ui.common.acceptMemoEdit
import com.khomenote.ui.common.formatReminderTime
import com.khomenote.ui.home.dDayStyle
import com.khomenote.ui.theme.CardBorder
import com.khomenote.ui.theme.ChipBorderUnselected
import com.khomenote.ui.theme.ChipBorderUnselected
import com.khomenote.ui.theme.NumberFontFamily
import com.khomenote.ui.theme.SurfaceWhite
import com.khomenote.ui.theme.TealContainer
import com.khomenote.ui.theme.TealPrimary
import com.khomenote.ui.theme.TealPrimaryDark
import com.khomenote.ui.theme.TextSecondary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.khomenote.R
import com.khomenote.ui.common.formatDate

enum class CycleUnit(val days: Int, @StringRes val labelRes: Int) {
    DAYS(1, R.string.unit_days),
    MONTHS(30, R.string.unit_months),
    YEARS(365, R.string.unit_years),
}

enum class CycleMode {
    INTERVAL,
    MONTHLY,
    YEARLY,
}

class ItemFormViewModel(
    private val consumableItemRepository: ConsumableItemRepository,
    private val assetRepository: AssetRepository,
    private val categoryRepository: CategoryRepository,
    assetIdForNew: Long?,
    private val itemId: Long?,
    presetName: String? = null,
) : ViewModel() {
    // 일회성작업을 "주기성작업으로 바꾸기"로 넘어온 경우 그 이름을 미리 채워 둔다.
    var name by mutableStateOf(presetName.orEmpty())
        private set
    var cycleMode by mutableStateOf(CycleMode.INTERVAL)
        private set
    var cycleUnit by mutableStateOf(CycleUnit.MONTHS)
        private set
    var cycleValueText by mutableStateOf("6")
        private set
    var monthlyDueDayText by mutableStateOf("1")
        private set
    var monthlyIntervalText by mutableStateOf("1")
        private set
    var yearlyMonthText by mutableStateOf("1")
        private set
    var yearlyDayText by mutableStateOf("1")
        private set
    var yearlyIsLunar by mutableStateOf(false)
        private set
    var reminderLeadDaysText by mutableStateOf("7")
        private set
    var memo by mutableStateOf("")
        private set

    /** "잠시 멈춤" 스위치 — 수정 화면에서만 보인다. */
    var paused by mutableStateOf(false)
        private set

    /** "🎂 우리 가족"처럼 이 작업이 속한 대상 표시용(읽어오는 동안은 null). */
    var assetLabel by mutableStateOf<String?>(null)
        private set

    private var loadedAssetId: Long? = assetIdForNew

    // 수정 시 원래 등록일/정렬 순서를 보존한다 — AssetFormViewModel과 같은 이유로,
    // 안 챙기면 저장할 때마다 등록일이 오늘로 리셋되어 다음 예정일 계산이 틀어진다.
    // 다음 날짜 미리보기가 기존 완료 기록을 반영하도록 최근 완료일도 함께 들고 있는다.
    private var loadedCreatedAt: LocalDate = LocalDate.now()
    private var loadedSortOrder: Int? = null
    private var loadedLatestRecordDate: LocalDate? = null
    private var loadedPausedSince: LocalDate? = null
    private var loadedResumedAt: LocalDate? = null

    /** 이번 저장으로 멈춤을 풀면 오늘이 다시 켠 날이 된다 — 미리보기도 그 기준으로 계산한다. */
    private val effectiveResumedAt: LocalDate?
        get() = if (loadedPausedSince != null && !paused) LocalDate.now() else loadedResumedAt

    val cycleDays: Int
        get() = (cycleValueText.toIntOrNull() ?: 0) * cycleUnit.days

    val monthlyDueDay: Int?
        get() = monthlyDueDayText.toIntOrNull()?.coerceIn(1, 31)

    /** "N달마다"의 N(1 = 매달). 비었거나 0이면 저장 불가. */
    val monthlyInterval: Int?
        get() = monthlyIntervalText.toIntOrNull()?.takeIf { it >= 1 }?.coerceAtMost(12)

    val yearlyMonth: Int?
        get() = yearlyMonthText.toIntOrNull()?.coerceIn(1, 12)

    val yearlyDay: Int?
        get() = yearlyDayText.toIntOrNull()?.coerceIn(1, 31)

    val reminderLeadDays: Int
        get() = reminderLeadDaysText.toIntOrNull() ?: 7

    /** 지금 입력값대로 저장했을 때 다음 예정일. 입력이 덜 끝났으면 null. */
    val previewNextDueDate: LocalDate?
        get() = runCatching {
            when (cycleMode) {
                CycleMode.INTERVAL ->
                    cycleDays.takeIf { it > 0 }
                        ?.let { DueDateCalculator.nextDueDate(loadedCreatedAt, it, loadedLatestRecordDate, resumedAt = effectiveResumedAt) }
                CycleMode.MONTHLY ->
                    monthlyDueDay?.let { day ->
                        monthlyInterval?.let { months ->
                            DueDateCalculator.nextDueDate(
                                loadedCreatedAt, 30, loadedLatestRecordDate, monthlyDueDay = day,
                                resumedAt = effectiveResumedAt, monthlyIntervalMonths = months,
                            )
                        }
                    }
                CycleMode.YEARLY -> {
                    val month = yearlyMonth
                    val day = yearlyDay
                    if (month != null && day != null) {
                        DueDateCalculator.nextDueDate(
                            loadedCreatedAt, 30, loadedLatestRecordDate,
                            yearlyDueMonth = month, yearlyDueDay = day, yearlyDueIsLunar = yearlyIsLunar,
                            resumedAt = effectiveResumedAt,
                        )
                    } else {
                        null
                    }
                }
            }
        }.getOrNull()

    init {
        assetIdForNew?.let(::loadAssetLabel)
        if (itemId != null) {
            viewModelScope.launch {
                val status = consumableItemRepository.getWithStatusById(itemId).first() ?: return@launch
                val item = status.item
                // 미리보기 계산용 값은 화면에 보이는 입력값보다 먼저 채워 두어야 첫 그리기부터 맞는 날짜가 나온다.
                loadedCreatedAt = item.createdAt
                loadedSortOrder = item.sortOrder
                loadedLatestRecordDate = status.latestRecordDate
                loadedPausedSince = item.pausedSince
                loadedResumedAt = item.resumedAt
                paused = item.pausedSince != null
                loadedAssetId = item.assetId
                name = item.name
                if (item.monthlyDueDay != null) {
                    cycleMode = CycleMode.MONTHLY
                    monthlyDueDayText = item.monthlyDueDay.toString()
                    monthlyIntervalText = item.monthlyIntervalMonths.toString()
                } else if (item.yearlyDueMonth != null) {
                    cycleMode = CycleMode.YEARLY
                    yearlyMonthText = item.yearlyDueMonth.toString()
                    yearlyDayText = (item.yearlyDueDay ?: 1).toString()
                    yearlyIsLunar = item.isYearlyLunar == true
                } else {
                    cycleMode = CycleMode.INTERVAL
                    cycleUnit = CycleUnit.DAYS
                    cycleValueText = item.cycleDays.toString()
                }
                reminderLeadDaysText = item.reminderLeadDays.toString()
                memo = item.memo ?: ""
                loadAssetLabel(item.assetId)
            }
        }
    }

    private fun loadAssetLabel(assetId: Long) {
        viewModelScope.launch {
            val asset = assetRepository.getById(assetId).first() ?: return@launch
            val emoji = categoryRepository.getAll().first().firstOrNull { it.id == asset.categoryId }?.emoji.orEmpty()
            assetLabel = "$emoji ${asset.name}".trim()
        }
    }

    fun onNameChange(value: String) { name = value }
    fun onCycleModeChange(value: CycleMode) { cycleMode = value }
    fun onCycleUnitChange(value: CycleUnit) { cycleUnit = value }
    fun onCycleValueChange(value: String) { cycleValueText = value.filter(Char::isDigit) }
    fun onMonthlyDueDayChange(value: String) { monthlyDueDayText = value.filter(Char::isDigit) }
    fun onMonthlyIntervalChange(value: String) { monthlyIntervalText = value.filter(Char::isDigit) }
    fun onYearlyMonthChange(value: String) { yearlyMonthText = value.filter(Char::isDigit) }
    fun onYearlyDayChange(value: String) { yearlyDayText = value.filter(Char::isDigit) }
    fun onYearlyIsLunarChange(value: Boolean) { yearlyIsLunar = value }
    fun onPausedChange(value: Boolean) { paused = value }
    fun onMemoChange(value: String) { memo = acceptMemoEdit(memo, value) }

    fun stepReminderLeadDays(delta: Int) {
        reminderLeadDaysText = (reminderLeadDays + delta).coerceIn(0, 365).toString()
    }

    internal fun applyQuickPick(pick: QuickPick, pickName: String) {
        name = pickName
        cycleMode = pick.mode
        when (pick.mode) {
            CycleMode.INTERVAL -> {
                cycleUnit = pick.cycleUnit
                cycleValueText = pick.cycleValue.toString()
            }
            CycleMode.MONTHLY -> pick.monthlyDay?.let { monthlyDueDayText = it.toString() }
            CycleMode.YEARLY -> {
                pick.yearlyMonth?.let { yearlyMonthText = it.toString() }
                pick.yearlyDay?.let { yearlyDayText = it.toString() }
            }
        }
        reminderLeadDaysText = pick.reminderLeadDays.toString()
    }

    fun canSave(): Boolean = name.isNotBlank() && loadedAssetId != null && when (cycleMode) {
        CycleMode.INTERVAL -> cycleDays > 0
        CycleMode.MONTHLY -> monthlyDueDay != null && monthlyInterval != null
        CycleMode.YEARLY -> yearlyMonth != null && yearlyDay != null
    }

    fun save(onDone: () -> Unit) {
        val assetId = loadedAssetId ?: return
        if (!canSave()) return
        viewModelScope.launch {
            // 새 소모품은 항상 그 자산의 목록 맨 끝에 추가되도록 sortOrder를 현재 개수로 준다.
            val sortOrder = loadedSortOrder ?: consumableItemRepository.getByAsset(assetId).first().size
            consumableItemRepository.save(
                ConsumableItemEntity(
                    id = itemId ?: 0,
                    assetId = assetId,
                    name = name,
                    // 매달/매년 고정 주기일 때는 cycleDays가 실제 계산에 쓰이지 않지만, NOT NULL 컬럼이라 30일로 채워둔다.
                    cycleDays = if (cycleMode == CycleMode.INTERVAL) cycleDays else 30,
                    monthlyDueDay = if (cycleMode == CycleMode.MONTHLY) monthlyDueDay else null,
                    monthlyIntervalMonths = if (cycleMode == CycleMode.MONTHLY) monthlyInterval ?: 1 else 1,
                    yearlyDueMonth = if (cycleMode == CycleMode.YEARLY) yearlyMonth else null,
                    yearlyDueDay = if (cycleMode == CycleMode.YEARLY) yearlyDay else null,
                    isYearlyLunar = if (cycleMode == CycleMode.YEARLY) yearlyIsLunar else null,
                    reminderLeadDays = reminderLeadDays,
                    memo = memo.takeIf { it.isNotBlank() },
                    createdAt = loadedCreatedAt,
                    sortOrder = sortOrder,
                    // 멈춘 날은 처음 멈출 때만 정하고, 풀 때는 오늘을 다시 켠 날로 남긴다.
                    pausedSince = if (paused) loadedPausedSince ?: LocalDate.now() else null,
                    resumedAt = effectiveResumedAt,
                )
            )
            onDone()
        }
    }
}

class ItemFormViewModelFactory(
    private val consumableItemRepository: ConsumableItemRepository,
    private val assetRepository: AssetRepository,
    private val categoryRepository: CategoryRepository,
    private val assetIdForNew: Long?,
    private val itemId: Long?,
    private val presetName: String? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ItemFormViewModel(consumableItemRepository, assetRepository, categoryRepository, assetIdForNew, itemId, presetName) as T
}


@Composable
fun ItemFormScreen(
    viewModel: ItemFormViewModel,
    isNew: Boolean,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val canSave = viewModel.canSave()
    Scaffold(
        topBar = {
            FormTopBar(
                title = stringResource(if (isNew) R.string.item_form_title_new else R.string.item_form_title_edit),
                canSave = canSave,
                onClose = onBack,
                onSave = { viewModel.save(onSaved) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (isNew) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FieldLabel(stringResource(R.string.quick_picks))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        QUICK_PICKS.forEach { pick ->
                            val pickName = stringResource(pick.nameRes)
                            KFilterChip(selected = false, label = stringResource(pick.chipLabelRes), onClick = { viewModel.applyQuickPick(pick, pickName) })
                        }
                    }
                }
            }

            FormCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FieldLabel(stringResource(R.string.field_name))
                    KTextField(
                        value = viewModel.name,
                        onValueChange = viewModel::onNameChange,
                        placeholder = stringResource(R.string.item_name_placeholder),
                    )
                }
                viewModel.assetLabel?.let { label ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.field_item), fontSize = 13.sp, color = TextSecondary)
                        Text(
                            label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFFF2F5F5))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            FormCard {
                FieldLabel(stringResource(R.string.when_does_it_repeat))
                SegmentedTabs(
                    options = listOf(stringResource(R.string.mode_interval), stringResource(R.string.mode_monthly), stringResource(R.string.mode_yearly)),
                    selectedIndex = CycleMode.entries.indexOf(viewModel.cycleMode),
                    onSelect = { viewModel.onCycleModeChange(CycleMode.entries[it]) },
                )
                when (viewModel.cycleMode) {
                    CycleMode.INTERVAL -> Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UnitText(stringResource(R.string.interval_prefix))
                        NumberBox(viewModel.cycleValueText, viewModel::onCycleValueChange, stringResource(R.string.cd_cycle_number), width = 64.dp)
                        RadioSegment(
                            options = CycleUnit.entries.map { stringResource(it.labelRes) },
                            selectedIndex = CycleUnit.entries.indexOf(viewModel.cycleUnit),
                            onSelect = { viewModel.onCycleUnitChange(CycleUnit.entries[it]) },
                        )
                        UnitText(stringResource(R.string.interval_suffix))
                    }
                    CycleMode.MONTHLY -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            UnitText(stringResource(R.string.monthly_prefix))
                            NumberBox(viewModel.monthlyIntervalText, viewModel::onMonthlyIntervalChange, stringResource(R.string.cd_month_interval), width = 56.dp)
                            UnitText(stringResource(R.string.monthly_mid))
                            NumberBox(viewModel.monthlyDueDayText, viewModel::onMonthlyDueDayChange, stringResource(R.string.cd_day))
                            UnitText(stringResource(R.string.monthly_suffix))
                        }
                        Hint(stringResource(R.string.monthly_hint))
                    }
                    CycleMode.YEARLY -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioSegment(
                                options = listOf(stringResource(R.string.calendar_solar), stringResource(R.string.calendar_lunar)),
                                selectedIndex = if (viewModel.yearlyIsLunar) 1 else 0,
                                onSelect = { viewModel.onYearlyIsLunarChange(it == 1) },
                            )
                            NumberBox(viewModel.yearlyMonthText, viewModel::onYearlyMonthChange, stringResource(R.string.cd_month))
                            UnitText(stringResource(R.string.yearly_month_unit))
                            NumberBox(viewModel.yearlyDayText, viewModel::onYearlyDayChange, stringResource(R.string.cd_day))
                            UnitText(stringResource(R.string.yearly_day_unit))
                        }
                        Hint(
                            if (viewModel.yearlyIsLunar) {
                                stringResource(R.string.yearly_hint_lunar)
                            } else {
                                stringResource(R.string.yearly_hint_solar)
                            },
                        )
                    }
                }
            }

            FormCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FieldLabel(stringResource(R.string.remind_days_before_label), modifier = Modifier.weight(1f))
                    StepperButton("−", stringResource(R.string.cd_one_day_less), enabled = viewModel.reminderLeadDays > 0) { viewModel.stepReminderLeadDays(-1) }
                    Row(modifier = Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
                        Text(viewModel.reminderLeadDays.toString(), fontFamily = NumberFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.days_unit_short), fontSize = 13.sp, modifier = Modifier.padding(start = 1.dp, bottom = 3.dp))
                    }
                    StepperButton("+", stringResource(R.string.cd_one_day_more)) { viewModel.stepReminderLeadDays(1) }
                }
                val context = LocalContext.current
                val (alertHour, alertMinute) = ReminderScheduler.getTime(context)
                Hint(reminderExplanation(context, viewModel.reminderLeadDays, formatReminderTime(context, alertHour, alertMinute)))
            }

            if (!isNew) {
                FormCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FieldLabel(stringResource(R.string.pause), modifier = Modifier.weight(1f))
                        Switch(
                            checked = viewModel.paused,
                            onCheckedChange = viewModel::onPausedChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TealPrimary,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = ChipBorderUnselected,
                                uncheckedBorderColor = ChipBorderUnselected,
                            ),
                        )
                    }
                    Hint(
                        if (viewModel.paused) {
                            stringResource(R.string.pause_hint_on)
                        } else {
                            stringResource(R.string.pause_hint_off)
                        },
                    )
                }
            }

            if (!viewModel.paused) viewModel.previewNextDueDate?.let { next ->
                val context = LocalContext.current
                val days = DueDateCalculator.daysUntilDue(next, LocalDate.now())
                val dday = dDayStyle(days, viewModel.reminderLeadDays).text
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(TealContainer)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, tint = TealPrimaryDark, modifier = Modifier.size(24.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.next_date), fontSize = 12.sp, color = TealPrimaryDark)
                        Text(
                            "${context.formatDate(next, R.string.date_preview)} · $dday",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TealPrimaryDark,
                        )
                        Text(
                            nextDateNote(
                                context,
                                viewModel.cycleMode, viewModel.yearlyIsLunar,
                                viewModel.yearlyMonth, viewModel.yearlyDay, viewModel.monthlyDueDay,
                                viewModel.monthlyInterval ?: 1,
                            ),
                            fontSize = 12.sp,
                            color = TealPrimaryDark,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FieldLabel(stringResource(R.string.memo_max_lines, ITEM_MEMO_MAX_LINES))
                KTextField(
                    value = viewModel.memo,
                    onValueChange = viewModel::onMemoChange,
                    placeholder = stringResource(R.string.item_memo_placeholder),
                    singleLine = false,
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 12.sp, color = TextSecondary)
}

/** 숫자 칸 앞뒤의 단위 글자("마다", "달마다", "Every" 등) — 언어에 따라 빈 문자열이면 그리지 않는다(어순이 달라서). */
@Composable
private fun UnitText(text: String) {
    if (text.isNotEmpty()) Text(text, fontSize = 14.sp, color = Color(0xFF3A3F46))
}
