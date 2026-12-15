package com.khomenote

import android.content.Context
import androidx.compose.runtime.Composable
import com.khomenote.mail.MorningMailScheduler
import com.khomenote.ui.settings.MorningMailSection

/**
 * mine 빌드(내 폰용, 패키지 com.khomenote) 전용 기능 연결 — 아침 요약 메일(Google 로그인 + Gmail API).
 * store 빌드에는 같은 이름의 빈 구현이 있어서 공용 코드는 빌드 종류를 몰라도 된다.
 */
object FlavorFeatures {
    fun onAppCreate(context: Context) {
        MorningMailScheduler.ensureScheduled(context)
    }

    @Composable
    fun ExtraSettingsSection() {
        MorningMailSection()
    }
}
