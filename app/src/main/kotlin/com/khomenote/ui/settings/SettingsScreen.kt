package com.khomenote.ui.settings

import com.khomenote.ui.common.dragContainer
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.khomenote.backup.BackupManager
import com.khomenote.data.local.entity.CategoryEntity
import com.khomenote.data.repository.AssetRepository
import com.khomenote.data.repository.CategoryRepository
import com.khomenote.notification.ReminderScheduler
import com.khomenote.ui.common.AppIcons
import com.khomenote.ui.common.MoreBelowIndicator
import com.khomenote.ui.common.ReorderHandle
import com.khomenote.ui.common.dragElevation
import com.khomenote.ui.common.dragHandle
import com.khomenote.ui.common.formatReminderTime
import com.khomenote.ui.common.rememberDragDropListState
import com.khomenote.ui.theme.CardBorder
import com.khomenote.ui.theme.NumberFontFamily
import com.khomenote.ui.theme.RowDivider
import com.khomenote.ui.theme.SurfaceWhite
import com.khomenote.ui.theme.TealPrimary
import com.khomenote.ui.theme.TextFaint
import com.khomenote.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.khomenote.R
import com.khomenote.ui.common.formatDate

/** 설정 화면 카테고리 한 줄 — 카테고리와 그걸 쓰는 대상 개수. */
data class CategoryRow(val category: CategoryEntity, val assetCount: Int)

class SettingsViewModel(
    private val categoryRepository: CategoryRepository,
    assetRepository: AssetRepository,
) : ViewModel() {
    val rows: StateFlow<List<CategoryRow>> = combine(
        categoryRepository.getAll(),
        assetRepository.getAll(),
    ) { categories, assets ->
        val countByCategory = assets.groupingBy { it.categoryId }.eachCount()
        categories.map { CategoryRow(it, countByCategory[it.id] ?: 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    suspend fun isInUse(categoryId: Long): Boolean = categoryRepository.isInUse(categoryId)

    suspend fun isNameAvailable(candidate: String, excludingId: Long? = null): Boolean =
        categoryRepository.isNameAvailable(candidate, excludingId)

    fun save(category: CategoryEntity) {
        viewModelScope.launch { categoryRepository.save(category) }
    }

    fun delete(category: CategoryEntity) {
        viewModelScope.launch { categoryRepository.delete(category) }
    }

    fun reorder(orderedCategories: List<CategoryEntity>) {
        viewModelScope.launch { categoryRepository.reorder(orderedCategories) }
    }
}

class SettingsViewModelFactory(
    private val categoryRepository: CategoryRepository,
    private val assetRepository: AssetRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        SettingsViewModel(categoryRepository, assetRepository) as T
}

private val CATEGORY_ROW_HEIGHT = 52.dp
private const val VISIBLE_CATEGORY_ROWS = 6

/**
 * 설정 화면(시안 Settings.dc.html) — 카테고리 관리(목록·순서 바꾸기·추가/수정/삭제), 매일 알림 확인 시각,
 * 백업/복원을 한 화면에 모았다. 프로 결제 카드는 결제 연동 전이라 아직 넣지 않았다.
 */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    // 앱 언어 — 바꾸면 시스템이 화면을 새 언어로 다시 만든다(이 값도 그때 다시 읽힌다).
    val appLanguage = remember { currentAppLanguage(context) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    if (showLanguageDialog) {
        LanguageDialog(
            current = appLanguage,
            onSelect = { language ->
                showLanguageDialog = false
                if (language != appLanguage) applyAppLanguage(context, language)
            },
            onDismiss = { showLanguageDialog = false },
        )
    }
    val scope = rememberCoroutineScope()
    val rows by viewModel.rows.collectAsStateWithLifecycle()

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var lastBackup by remember { mutableStateOf(BackupManager.lastBackupDate(context)) }
    var alertTime by remember { mutableStateOf(ReminderScheduler.getTime(context)) }

    var showAddCategory by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var pendingDeleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var blockedDeleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    var displayRows by remember { mutableStateOf(rows) }
    val pageScrollState = rememberScrollState()
    val categoryListState = rememberLazyListState()
    val dragState = rememberDragDropListState(
        listState = categoryListState,
        itemCount = { displayRows.size },
        onMove = { from, to ->
            displayRows = displayRows.toMutableList().apply { add(to, removeAt(from)) }
        },
        onReorderFinished = { viewModel.reorder(displayRows.map { it.category }) },
        outerScroll = pageScrollState,
    )
    LaunchedEffect(rows) {
        if (dragState.draggingItemIndex == null) displayRows = rows
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { BackupManager.backup(context, uri) } }
                    .onSuccess {
                        lastBackup = BackupManager.lastBackupDate(context)
                        Toast.makeText(context, context.getString(R.string.backup_done), Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(context, context.getString(R.string.backup_failed, it.message.orEmpty()), Toast.LENGTH_LONG).show() }
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) pendingRestoreUri = uri }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { BackupManager.restore(context, uri) } }
                            .onSuccess {
                                // 기존 리포지토리/DAO가 닫힌 연결을 들고 있으므로, 새로
                                // 뜨는 프로세스에서 깨끗하게 다시 열리도록 앱을 재시작한다.
                                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK) }
                                if (intent != null) context.startActivity(intent)
                                Process.killProcess(Process.myPid())
                            }
                            .onFailure { Toast.makeText(context, context.getString(R.string.restore_failed, it.message.orEmpty()), Toast.LENGTH_LONG).show() }
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showAddCategory) {
        CategoryEditSheet(
            initial = null,
            checkNameAvailable = { candidate -> viewModel.isNameAvailable(candidate) },
            isEmojiTaken = { candidate -> displayRows.any { it.category.emoji == candidate } },
            onDismiss = { showAddCategory = false },
            onSave = { name, emoji ->
                viewModel.save(CategoryEntity(name = name, emoji = emoji, sortOrder = displayRows.size))
                showAddCategory = false
            },
        )
    }

    editingCategory?.let { target ->
        CategoryEditSheet(
            initial = target,
            checkNameAvailable = { candidate -> viewModel.isNameAvailable(candidate, excludingId = target.id) },
            isEmojiTaken = { candidate -> displayRows.any { it.category.emoji == candidate && it.category.id != target.id } },
            onDismiss = { editingCategory = null },
            onSave = { name, emoji ->
                viewModel.save(target.copy(name = name, emoji = emoji))
                editingCategory = null
            },
            onDelete = {
                editingCategory = null
                scope.launch {
                    if (viewModel.isInUse(target.id)) blockedDeleteCategory = target else pendingDeleteCategory = target
                }
            },
        )
    }

    pendingDeleteCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCategory = null },
            title = { Text(stringResource(R.string.delete_category_title)) },
            text = { Text(stringResource(R.string.delete_category_text, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    pendingDeleteCategory = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteCategory = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    blockedDeleteCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { blockedDeleteCategory = null },
            title = { Text(stringResource(R.string.cannot_delete_title)) },
            text = { Text(stringResource(R.string.category_in_use_text, target.name)) },
            confirmButton = { TextButton(onClick = { blockedDeleteCategory = null }) { Text(stringResource(R.string.ok)) } },
        )
    }

    val cardShape = RoundedCornerShape(18.dp)

    Scaffold(
        topBar = {
            Text(
                stringResource(R.string.settings_title),
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(pageScrollState)
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.section_categories))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(SurfaceWhite)
                        .border(1.dp, CardBorder, cardShape),
                ) {
                    if (displayRows.isNotEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(CATEGORY_ROW_HEIGHT * minOf(displayRows.size, VISIBLE_CATEGORY_ROWS))) {
                            LazyColumn(state = categoryListState, modifier = Modifier.fillMaxSize().dragContainer(dragState)) {
                                itemsIndexed(displayRows, key = { _, row -> row.category.id }) { index, row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(CATEGORY_ROW_HEIGHT)
                                            .dragElevation(index, dragState)
                                            .clickable { editingCategory = row.category }
                                            .topDivider(index > 0)
                                            .padding(start = 14.dp, end = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(row.category.emoji, fontSize = 18.sp)
                                        Text(row.category.name, modifier = Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                        Text(stringResource(R.string.category_item_count, row.assetCount), fontSize = 13.sp, color = TextSecondary)
                                        ReorderHandle(Modifier.dragHandle(index, dragState))
                                    }
                                }
                            }
                            MoreBelowIndicator(
                                listState = categoryListState,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { showAddCategory = true }
                            .topDivider(displayRows.isNotEmpty()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.add_category), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TealPrimary)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.section_language))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(SurfaceWhite)
                        .border(1.dp, CardBorder, cardShape),
                ) {
                    val needsAndroid13 = stringResource(R.string.language_needs_android13)
                    SettingsRow(
                        icon = AppIcons.Globe,
                        label = stringResource(R.string.app_language),
                        valueText = stringResource(appLanguage.labelRes),
                        valueIsNumber = false,
                        showDivider = false,
                        onClick = {
                            if (appLanguageSupported()) showLanguageDialog = true
                            else Toast.makeText(context, needsAndroid13, Toast.LENGTH_LONG).show()
                        },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.section_reminders_data))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(SurfaceWhite)
                        .border(1.dp, CardBorder, cardShape),
                ) {
                    SettingsRow(
                        icon = Icons.Default.Notifications,
                        label = stringResource(R.string.daily_reminder_time),
                        valueText = formatReminderTime(context, alertTime.first, alertTime.second),
                        valueIsNumber = true,
                        showDivider = false,
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    ReminderScheduler.setTime(context, hour, minute)
                                    alertTime = hour to minute
                                },
                                alertTime.first,
                                alertTime.second,
                                false,
                            ).show()
                        },
                    )
                    SettingsRow(
                        icon = AppIcons.Download,
                        label = stringResource(R.string.create_backup),
                        valueText = lastBackup?.let { stringResource(R.string.last_backup, context.formatDate(it, R.string.date_month_day)) }
                            ?: stringResource(R.string.not_yet),
                        valueIsNumber = false,
                        showDivider = true,
                        onClick = { backupLauncher.launch(BackupManager.backupFileName()) },
                    )
                    SettingsRow(
                        icon = AppIcons.Upload,
                        label = stringResource(R.string.restore_from_backup),
                        valueText = null,
                        valueIsNumber = false,
                        showDivider = true,
                        onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                    )
                }
            }

            com.khomenote.FlavorFeatures.ExtraSettingsSection() // mine 빌드에서만 "아침 요약 메일" 카드

            val versionName = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            Text(
                stringResource(R.string.settings_footer, stringResource(R.string.app_name), versionName),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                fontSize = 12.sp,
                color = TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, modifier = Modifier.padding(horizontal = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    valueText: String?,
    valueIsNumber: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .topDivider(showDivider)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
        Text(label, modifier = Modifier.weight(1f), fontSize = 15.sp)
        if (valueText != null) {
            if (valueIsNumber) {
                Text(valueText, fontFamily = NumberFontFamily, fontWeight = FontWeight.Medium, color = TealPrimary)
            } else {
                Text(valueText, fontSize = 12.sp, color = TextSecondary)
            }
        }
    }
}

private fun Modifier.topDivider(show: Boolean): Modifier =
    if (!show) this else this.drawBehind {
        drawLine(RowDivider, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
    }
