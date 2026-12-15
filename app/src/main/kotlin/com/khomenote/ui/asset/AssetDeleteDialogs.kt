package com.khomenote.ui.asset

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.khomenote.R
import androidx.compose.ui.res.pluralStringResource

/** 대상 삭제 확인 — 모아보기 카드 ⋯ 메뉴와 대상 상세 ⋮ 메뉴가 같이 쓴다. 일회성작업 기록은 대상과 함께 지워진다. */
@Composable
fun AssetDeleteConfirmDialog(
    assetName: String,
    oneTimeCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_asset_title)) },
        text = {
            val oneTimeNote = if (oneTimeCount > 0) " " + pluralStringResource(R.plurals.delete_asset_onetime_note, oneTimeCount, oneTimeCount) else ""
            Text(stringResource(R.string.delete_asset_text, assetName) + oneTimeNote)
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** 주기성작업이 남아 있는 대상은 지울 수 없다는 안내. */
@Composable
fun AssetDeleteBlockedDialog(assetName: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cannot_delete_title)) },
        text = { Text(stringResource(R.string.asset_has_recurring_text, assetName)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
