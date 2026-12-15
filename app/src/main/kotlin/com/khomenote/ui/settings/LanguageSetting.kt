package com.khomenote.ui.settings

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khomenote.R
import com.khomenote.ui.theme.TealPrimary

/**
 * 설정의 "앱 언어" — Android 13+의 앱별 언어(LocaleManager)를 그대로 쓴다. 고르면 시스템이 화면을 새 언어로 다시 그리고,
 * 시스템 설정 → 앱 → 언어 메뉴와 같은 값이다(어느 쪽에서 바꿔도 같다). 12 이하는 폰 언어를 따른다.
 */
internal enum class AppLanguage(val tag: String?, @StringRes val labelRes: Int) {
    SYSTEM(null, R.string.language_system),
    KOREAN("ko", R.string.language_korean),
    ENGLISH("en", R.string.language_english),
}

internal fun appLanguageSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

internal fun currentAppLanguage(context: Context): AppLanguage {
    if (!appLanguageSupported()) return AppLanguage.SYSTEM
    val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
    if (locales.isEmpty) return AppLanguage.SYSTEM
    return when (locales[0].language) {
        "ko" -> AppLanguage.KOREAN
        "en" -> AppLanguage.ENGLISH
        else -> AppLanguage.SYSTEM
    }
}

internal fun applyAppLanguage(context: Context, language: AppLanguage) {
    if (!appLanguageSupported()) return
    context.getSystemService(LocaleManager::class.java).applicationLocales =
        language.tag?.let { LocaleList.forLanguageTags(it) } ?: LocaleList.getEmptyLocaleList()
}

@Composable
internal fun LanguageDialog(current: AppLanguage, onSelect: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_language)) },
        text = {
            Column {
                AppLanguage.entries.forEach { language ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(language) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = language == current,
                            onClick = { onSelect(language) },
                            colors = RadioButtonDefaults.colors(selectedColor = TealPrimary),
                        )
                        Text(stringResource(language.labelRes), fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
