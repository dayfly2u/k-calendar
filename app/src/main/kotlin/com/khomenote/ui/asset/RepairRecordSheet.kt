package com.khomenote.ui.asset

import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khomenote.data.local.entity.RepairRecordEntity
import com.khomenote.notification.ReminderScheduler
import com.khomenote.ui.common.DateField
import com.khomenote.ui.common.FormLabel
import com.khomenote.ui.common.KModalSheet
import com.khomenote.ui.common.KTextField
import com.khomenote.ui.common.SheetButtons
import com.khomenote.ui.common.StepperButton
import com.khomenote.ui.common.formatReminderTime
import com.khomenote.ui.item.ReceiptPhotoButton
import com.khomenote.ui.item.ReceiptPhotoError
import com.khomenote.ui.item.reminderExplanation
import com.khomenote.ui.item.rememberReceiptPhoto
import com.khomenote.ui.item.rememberReceiptPhotoPicker
import com.khomenote.ui.theme.CardBorder
import com.khomenote.ui.theme.ChipBorderUnselected
import com.khomenote.ui.theme.NumberFontFamily
import com.khomenote.ui.theme.RowDivider
import com.khomenote.ui.theme.TealPrimary
import com.khomenote.ui.theme.TextSecondary
import java.time.LocalDate
import androidx.compose.ui.res.stringResource
import com.khomenote.R

data class RepairRecordInput(
    val name: String,
    val date: LocalDate,
    val price: Long?,
    val vendor: String?,
    val photoUri: String?,
    val memo: String?,
    val reminderLeadDays: Int?,
)

/** 입력값으로 만든 저장용 기록. 수정이면 [existing]의 id를 이어받는다(시트가 기존 구매처/사진을 채워서 열므로 입력값이 곧 최종값이다). */
fun RepairRecordInput.toEntity(assetId: Long, existing: RepairRecordEntity?): RepairRecordEntity = RepairRecordEntity(
    id = existing?.id ?: 0,
    assetId = assetId,
    name = name,
    date = date,
    price = price,
    memo = memo,
    reminderLeadDays = reminderLeadDays,
    vendor = vendor,
    photoUri = photoUri,
)

/**
 * 소모품 교체 주기와 무관한 일회성작업(예정된 일정이거나 이미 끝난 일 기록)을 입력/수정하는 바텀시트.
 * [initial]이 있으면 수정, 없으면 새로 추가. "알림 받기"를 켜면 대시보드에 표시되고 알림을 받는다 —
 * 처리를 끝냈으면 "완료로 표시"([OneTimeDoneSheet])로 꺼서 대시보드/알림 목록에서 빼면 된다(소모품과 달리 다음 주기로 안 넘어간다).
 * [assetLabel]은 제목 옆에 보여주는 대상 칩("🔌 보일러").
 */
@Composable
fun RepairRecordSheet(
    initial: RepairRecordEntity?,
    assetLabel: String?,
    onDismiss: () -> Unit,
    onSave: (RepairRecordInput) -> Unit,
    onPickPhoto: suspend (Uri) -> String?,
    onDiscardPhoto: (String) -> Unit = {},
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var selectedDate by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var priceText by remember { mutableStateOf(initial?.price?.toString() ?: "") }
    var vendor by remember { mutableStateOf(initial?.vendor ?: "") }
    var memo by remember { mutableStateOf(initial?.memo ?: "") }
    val photo = rememberReceiptPhoto(initial?.photoUri, onDiscardPhoto)
    val pickPhoto = rememberReceiptPhotoPicker(photo, onPickPhoto)
    var reminderEnabled by remember { mutableStateOf(initial?.reminderLeadDays != null) }
    var reminderLeadDays by remember { mutableStateOf(initial?.reminderLeadDays ?: 3) }
    val context = LocalContext.current
    val (alertHour, alertMinute) = ReminderScheduler.getTime(context)

    fun discardUnsavedAndDismiss() {
        photo.discardUnsaved()
        onDismiss()
    }

    KModalSheet(onDismiss = { discardUnsavedAndDismiss() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (initial == null) R.string.onetime_form_title_new else R.string.onetime_form_title_edit),
                modifier = Modifier.weight(1f),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            if (assetLabel != null) {
                Text(
                    assetLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFF2F5F5))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormLabel(stringResource(R.string.field_name))
            KTextField(value = name, onValueChange = { name = it }, placeholder = stringResource(R.string.onetime_name_placeholder))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField(stringResource(R.string.field_date), selectedDate, { selectedDate = it }, Modifier.weight(1f))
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
            // 여러 줄 칸 — 다른 시트의 구매처 칸과 같다(예전에 줄바꿈이 든 글을 적어 둔 기록도 전부 보이고 고칠 수 있다).
            KTextField(value = vendor, onValueChange = { vendor = it }, placeholder = stringResource(R.string.optional), singleLine = false)
        }

        ReceiptPhotoButton(photo, onClick = pickPhoto, modifier = Modifier.fillMaxWidth())
        ReceiptPhotoError(photo)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FormLabel(stringResource(R.string.field_memo))
            // 여러 줄 칸 — "완료로 표시" 시트의 메모와 같게, 줄바꿈이 든 글도 전부 보이고 고칠 수 있다.
            KTextField(value = memo, onValueChange = { memo = it }, placeholder = stringResource(R.string.optional), singleLine = false)
        }

        val cardShape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CardBorder, cardShape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.remind_me), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.remind_me_hint), fontSize = 12.sp, color = TextSecondary)
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = TealPrimary,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = ChipBorderUnselected,
                        uncheckedBorderColor = ChipBorderUnselected,
                    ),
                )
            }
            if (reminderEnabled) {
                HorizontalDivider(color = RowDivider)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.days_before_label), modifier = Modifier.weight(1f), fontSize = 13.sp, color = Color(0xFF3A3F46))
                    StepperButton("−", stringResource(R.string.cd_one_day_less), enabled = reminderLeadDays > 0) { reminderLeadDays = (reminderLeadDays - 1).coerceAtLeast(0) }
                    Row(modifier = Modifier.width(48.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
                        Text(reminderLeadDays.toString(), fontFamily = NumberFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.days_unit_short), fontSize = 13.sp, modifier = Modifier.padding(start = 1.dp, bottom = 3.dp))
                    }
                    StepperButton("+", stringResource(R.string.cd_one_day_more)) { reminderLeadDays = (reminderLeadDays + 1).coerceAtMost(365) }
                }
                Text(
                    stringResource(
                        R.string.reminder_explain_with_off,
                        reminderExplanation(context, reminderLeadDays, formatReminderTime(context, alertHour, alertMinute)),
                    ),
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
            } else {
                Text(stringResource(R.string.reminder_off_hint), fontSize = 12.sp, color = TextSecondary)
            }
        }

        Spacer(Modifier.height(2.dp))
        SheetButtons(
            confirmLabel = stringResource(R.string.save),
            onCancel = { discardUnsavedAndDismiss() },
            confirmEnabled = name.isNotBlank(),
            onConfirm = {
                onSave(
                    RepairRecordInput(
                        name = name.trim(),
                        date = selectedDate,
                        price = priceText.toLongOrNull(),
                        vendor = vendor.takeIf { it.isNotBlank() },
                        photoUri = photo.commit(),
                        memo = memo.takeIf { it.isNotBlank() },
                        reminderLeadDays = if (reminderEnabled) reminderLeadDays else null,
                    )
                )
            },
        )
    }
}
