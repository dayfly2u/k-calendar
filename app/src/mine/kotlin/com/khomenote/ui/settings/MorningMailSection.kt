package com.khomenote.ui.settings

import android.app.Activity
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khomenote.mail.GoogleMailAuth
import com.khomenote.mail.MorningMailScheduler
import com.khomenote.mail.MorningMailSender
import com.khomenote.notification.ReminderScheduler
import com.khomenote.ui.common.formatReminderTime
import com.khomenote.ui.theme.CardBorder
import com.khomenote.ui.theme.ChipBorderUnselected
import com.khomenote.ui.theme.NumberFontFamily
import com.khomenote.ui.theme.OrangeUrgentText
import com.khomenote.ui.theme.RowDivider
import com.khomenote.ui.theme.SurfaceWhite
import com.khomenote.ui.theme.TealPrimary
import com.khomenote.ui.theme.TextFaint
import com.khomenote.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.compose.ui.res.stringResource
import com.khomenote.R
import com.khomenote.ui.common.formatDate

/**
 * 설정의 "아침 요약 메일" 카드 — 구글 계정 연결, 켜기/끄기, 보낼 시각(기본 07:30), 지금 테스트 메일 보내기.
 * 메일은 연결한 구글 계정 주소로 간다.
 */
@Composable
internal fun MorningMailSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { GoogleMailAuth(context.applicationContext) }

    var email by remember { mutableStateOf(auth.connectedEmail()) }
    var enabled by remember { mutableStateOf(MorningMailScheduler.isEnabled(context)) }
    var time by remember { mutableStateOf(MorningMailScheduler.getTime(context)) }
    var lastSent by remember { mutableStateOf(MorningMailScheduler.lastSentDate(context)) }
    var lastError by remember { mutableStateOf(MorningMailScheduler.lastError(context)) }
    var sending by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    // 계정 없이 "켜기"를 누르면 로그인부터 하고, 성공하면 켠다.
    var enableAfterSignIn by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            runCatching { auth.handleSignInResult(result.data) }
                .onSuccess {
                    email = auth.connectedEmail() ?: it
                    if (enableAfterSignIn) {
                        MorningMailScheduler.setEnabled(context, true)
                        enabled = true
                    }
                    Toast.makeText(context, context.getString(R.string.mail_connected_toast), Toast.LENGTH_SHORT).show()
                }
                .onFailure { Toast.makeText(context, it.message ?: context.getString(R.string.mail_signin_failed), Toast.LENGTH_LONG).show() }
        } else {
            runCatching { auth.handleSignInResult(result.data) }
                .onFailure { Toast.makeText(context, it.message ?: context.getString(R.string.mail_signin_cancelled), Toast.LENGTH_LONG).show() }
        }
        enableAfterSignIn = false
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(stringResource(R.string.mail_disconnect_title)) },
            text = { Text(stringResource(R.string.mail_disconnect_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    auth.signOut()
                    MorningMailScheduler.setEnabled(context, false)
                    enabled = false
                    email = null
                }) { Text(stringResource(R.string.mail_disconnect)) }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    val cardShape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.mail_section), modifier = Modifier.padding(horizontal = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SurfaceWhite)
                .border(1.dp, CardBorder, cardShape),
        ) {
            MailRow(
                icon = Icons.Default.AccountCircle,
                label = stringResource(R.string.mail_connect_account),
                showDivider = false,
                onClick = { if (email == null) signInLauncher.launch(auth.signInIntent) else confirmDisconnect = true },
            ) {
                Text(
                    email ?: stringResource(R.string.mail_not_connected),
                    fontSize = 12.sp,
                    color = if (email == null) TextFaint else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val toggle: (Boolean) -> Unit = { on ->
                if (on && email == null) {
                    enableAfterSignIn = true
                    signInLauncher.launch(auth.signInIntent)
                } else {
                    MorningMailScheduler.setEnabled(context, on)
                    enabled = on
                }
            }
            MailRow(icon = Icons.Default.Email, label = stringResource(R.string.mail_enable), showDivider = true, onClick = { toggle(!enabled) }) {
                Switch(
                    checked = enabled,
                    onCheckedChange = toggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = TealPrimary,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = ChipBorderUnselected,
                        uncheckedBorderColor = ChipBorderUnselected,
                    ),
                )
            }
            MailRow(
                icon = Icons.Default.DateRange,
                label = stringResource(R.string.mail_send_time),
                showDivider = true,
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            MorningMailScheduler.setTime(context, hour, minute)
                            time = hour to minute
                        },
                        time.first,
                        time.second,
                        false,
                    ).show()
                },
            ) {
                Text(formatReminderTime(context, time.first, time.second), fontFamily = NumberFontFamily, fontWeight = FontWeight.Medium, color = TealPrimary)
            }
            MailRow(
                icon = Icons.Default.Send,
                label = stringResource(R.string.mail_send_test),
                showDivider = true,
                onClick = {
                    if (sending) return@MailRow
                    if (email == null) {
                        Toast.makeText(context, context.getString(R.string.mail_connect_first), Toast.LENGTH_SHORT).show()
                        return@MailRow
                    }
                    sending = true
                    scope.launch {
                        runCatching { MorningMailSender(context.applicationContext, auth).send(LocalDate.now(ReminderScheduler.ZONE), isTest = true) }
                            .onSuccess { Toast.makeText(context, context.getString(R.string.mail_test_sent), Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, context.getString(R.string.mail_send_failed, it.message ?: it.javaClass.simpleName), Toast.LENGTH_LONG).show() }
                        sending = false
                        lastSent = MorningMailScheduler.lastSentDate(context)
                        lastError = MorningMailScheduler.lastError(context)
                    }
                },
            ) {
                Text(if (sending) stringResource(R.string.mail_sending) else "", fontSize = 12.sp, color = TextSecondary)
            }
        }
        val status = when {
            lastError != null -> lastError
            lastSent != null -> stringResource(R.string.mail_last_sent, context.formatDate(lastSent!!, R.string.date_month_day))
            enabled -> stringResource(R.string.mail_schedule_note, formatReminderTime(context, time.first, time.second), email ?: stringResource(R.string.mail_connected_account))
            else -> null
        }
        if (status != null) {
            Text(
                status,
                modifier = Modifier.padding(horizontal = 4.dp),
                fontSize = 12.sp,
                color = if (lastError != null) OrangeUrgentText else TextSecondary,
            )
        }
    }
}

@Composable
private fun MailRow(
    icon: ImageVector,
    label: String,
    showDivider: Boolean,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .drawBehind {
                if (showDivider) drawLine(RowDivider, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TealPrimary, modifier = Modifier.size(20.dp))
        Text(label, modifier = Modifier.weight(1f, fill = false), fontSize = 15.sp)
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.End) { trailing() }
    }
}
