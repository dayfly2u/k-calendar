package com.khomenote.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import android.content.Context
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 화면 문구가 strings.xml에서 오므로 Robolectric으로 리소스를 읽는다. 기존 기대값은 한국어 그대로(qualifiers = "ko"). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ko")
class TimeLabelsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()


    @Test
    fun `아침 8시는 오전 8시 00분`() {
        assertEquals("오전 8:00", formatReminderTime(context, 8, 0))
    }

    @Test
    fun `자정은 오전 12시`() {
        assertEquals("오전 12:00", formatReminderTime(context, 0, 0))
    }

    @Test
    fun `정오는 오후 12시`() {
        assertEquals("오후 12:00", formatReminderTime(context, 12, 0))
    }

    @Test
    fun `밤 9시 30분`() {
        assertEquals("오후 9:30", formatReminderTime(context, 21, 30))
    }

    @Test
    fun `분은 두 자리로 채운다`() {
        assertEquals("오후 1:05", formatReminderTime(context, 13, 5))
    }
}
