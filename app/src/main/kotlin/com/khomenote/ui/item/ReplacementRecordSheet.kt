package com.khomenote.ui.item

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khomenote.data.local.entity.ConsumableItemEntity
import com.khomenote.data.local.entity.ReplacementRecordEntity
import com.khomenote.ui.common.AppIcons
import com.khomenote.ui.common.DashedActionButton
import com.khomenote.ui.common.DateField
import com.khomenote.ui.common.FormLabel
import com.khomenote.ui.common.KModalSheet
import com.khomenote.ui.common.KTextField
import com.khomenote.ui.common.SheetButtons
import com.khomenote.ui.theme.TealContainer
import com.khomenote.ui.theme.TealPrimaryDark
import com.khomenote.ui.theme.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.khomenote.R
import com.khomenote.ui.common.formatDate

data class ReplacementRecordInput(
    val date: LocalDate,
    val price: Long?,
    val vendor: String?,
    val photoUri: String?,
    val memo: String?,
)


/**
 * 주기성작업의 이력(교체/구매 기록)을 남기거나 고치는 바텀시트(시안 Done.dc.html).
 * [initial]이 있으면 수정. 시트 아래에는 이 날짜로 기록했을 때 다음 예정일이 언제로 넘어가는지 미리 보여준다 —
 * [otherRecordDates]는 이 기록을 뺀 나머지 기록 날짜들(다음 예정일은 가장 최근 기록 기준이라 필요하다).
 */
@Composable
fun ReplacementRecordSheet(
    item: ConsumableItemEntity,
    assetName: String,
    categoryEmoji: String,
    otherRecordDates: List<LocalDate>,
    initial: ReplacementRecordEntity? = null,
    onDismiss: () -> Unit,
    onSave: (ReplacementRecordInput) -> Unit,
    onPickPhoto: suspend (Uri) -> String?,
    onDiscardPhoto: (String) -> Unit = {},
) {
    var priceText by remember { mutableStateOf(initial?.price?.toString() ?: "") }
    var vendor by remember { mutableStateOf(initial?.vendor ?: "") }
    var memo by remember { mutableStateOf(initial?.memo ?: "") }
    var showMemo by remember { mutableStateOf(!initial?.memo.isNullOrBlank()) }
    val photo = rememberReceiptPhoto(initial?.photoUri, onDiscardPhoto)
    val pickPhoto = rememberReceiptPhotoPicker(photo, onPickPhoto)
    var selectedDate by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }

    fun discardUnsavedAndDismiss() {
        photo.discardUnsaved()
        onDismiss()
    }

    val nextDue = remember(item, otherRecordDates, selectedDate) {
        runCatching { nextDueAfterRecord(item, otherRecordDates, selectedDate) }.getOrNull()
    }

    KModalSheet(onDismiss = { discardUnsavedAndDismiss() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF2F5F5)),
                contentAlignment = Alignment.Center,
            ) { Text(categoryEmoji, fontSize = 20.sp) }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(assetName, fontSize = 12.sp, color = TextSecondary)
                Text(
                    stringResource(if (initial == null) R.string.record_sheet_title_new else R.string.record_sheet_title_edit, item.name),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField(stringResource(R.string.field_done_on), selectedDate, { selectedDate = it }, Modifier.weight(1f))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FormLabel(stringResource(R.string.field_price))
                KTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit) },
                    placeholder = stringResource(R.string.optional),
                    keyboardType = KeyboardType.Number,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormLabel(stringResource(R.string.field_vendor))
            // 여러 줄 칸 — 예전 버전에서 줄바꿈이 든 글을 구매처에 적어 둔 기록도 전부 보이고 고칠 수 있다.
            KTextField(value = vendor, onValueChange = { vendor = it }, placeholder = stringResource(R.string.optional), singleLine = false)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReceiptPhotoButton(photo, onClick = pickPhoto, modifier = Modifier.weight(1f))
            DashedActionButton(
                icon = AppIcons.Notes,
                label = stringResource(if (showMemo) R.string.memo_collapse else R.string.field_memo),
                onClick = { showMemo = !showMemo },
                modifier = Modifier.weight(1f),
            )
        }
        ReceiptPhotoError(photo)
        if (showMemo) {
            KTextField(value = memo, onValueChange = { memo = it }, placeholder = stringResource(R.string.field_memo), singleLine = false)
        }

        if (nextDue != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TealContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Refresh, contentDescription = null, tint = TealPrimaryDark, modifier = Modifier.size(20.dp))
                Row {
                    // 어순이 언어마다 달라서 앞·뒤 문구를 나눠 둔다(영어는 뒤 문구가 비어 있음).
                    Text(stringResource(R.string.next_due_prefix) + " ", fontSize = 14.sp, color = TealPrimaryDark)
                    Text(LocalContext.current.formatDate(nextDue, R.string.date_full), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TealPrimaryDark)
                    stringResource(R.string.next_due_suffix).takeIf { it.isNotEmpty() }?.let {
                        Text(it, fontSize = 14.sp, color = TealPrimaryDark)
                    }
                }
            }
        }

        SheetButtons(
            confirmLabel = stringResource(if (initial == null) R.string.log_record else R.string.save),
            confirmIcon = Icons.Default.Check,
            onCancel = { discardUnsavedAndDismiss() },
            onConfirm = {
                onSave(
                    ReplacementRecordInput(
                        date = selectedDate,
                        price = priceText.toLongOrNull(),
                        vendor = vendor.takeIf { it.isNotBlank() },
                        photoUri = photo.commit(),
                        memo = memo.takeIf { it.isNotBlank() },
                    )
                )
            },
        )
    }
}
