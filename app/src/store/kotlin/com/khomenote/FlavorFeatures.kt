package com.khomenote

import android.content.Context
import androidx.compose.runtime.Composable

/**
 * store 빌드(Google Play용) — 아침 요약 메일은 Google 로그인 검증 전이라 넣지 않는다.
 * Google 로그인 라이브러리·OkHttp·INTERNET 권한도 store에는 들어가지 않는다(mine 전용).
 */
object FlavorFeatures {
    fun onAppCreate(context: Context) = Unit

    @Composable
    fun ExtraSettingsSection() = Unit
}
