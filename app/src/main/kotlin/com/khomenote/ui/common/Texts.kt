package com.khomenote.ui.common

import android.content.Context
import androidx.annotation.StringRes
import com.khomenote.R
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

/** 지금 앱이 쓰는 언어(폰 언어 또는 Android 13+ 앱별 언어). 날짜·요일 이름을 이 언어로 만든다. */
fun Context.appLocale(): Locale = resources.configuration.locales[0]

/** strings.xml에 둔 날짜 형식(언어마다 다름, 예: "M월 d일 (E)" / "MMM d (EEE)")으로 [date]를 쓴다. */
fun Context.formatDate(date: TemporalAccessor, @StringRes patternRes: Int): String =
    DateTimeFormatter.ofPattern(getString(patternRes), appLocale()).format(date)

/** 원화 금액 — 한국어 "25,000원", 영어 "₩25,000". 통화는 원화 그대로(통화 설정은 없음). */
fun Context.formatWon(amount: Long): String = getString(R.string.price_won, amount)
