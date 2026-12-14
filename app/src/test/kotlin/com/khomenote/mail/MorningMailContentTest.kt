package com.khomenote.mail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Base64

class MorningMailContentTest {
    private val today = LocalDate.of(2026, 12, 15) // 화요일

    @Test
    fun `subject and body follow the briefing format`() {
        val mail = buildMorningMail(
            listOf(
                MorningMailTask(today, "자동차 · 엔진오일 교체"),
                MorningMailTask(today, "가족 · 하민생일"),
                MorningMailTask(today.minusDays(3), "정수기 · 필터 교체"),
                MorningMailTask(today.plusDays(2), "보일러 · 필터 청소"),
                MorningMailTask(today.plusDays(7), "에어컨 · 필터"),
                MorningMailTask(today.plusDays(1), "카드 · 결제"),
                MorningMailTask(today.plusDays(8), "너무 먼 일"),
            ),
            today,
        )
        assertEquals("[K-Calendar] 2026-12-15 오늘 2개 · 지난 1개 · 7일 내 3개", mail.subject)
        assertEquals(
            """
            [오늘]
            - 가족 · 하민생일
            - 자동차 · 엔진오일 교체

            [지난 일]
            - 정수기 · 필터 교체 (3일 지남)

            [앞으로 7일]
            - 12/16(수) 카드 · 결제
            - 12/17(목) 보일러 · 필터 청소
            - 12/22(화) 에어컨 · 필터

            """.trimIndent(),
            mail.body,
        )
    }

    @Test
    fun `empty day still produces a mail saying nothing to do today`() {
        val mail = buildMorningMail(emptyList(), today)
        assertEquals("[K-Calendar] 2026-12-15 오늘 0개 · 지난 0개 · 7일 내 0개", mail.subject)
        assertTrue(mail.body.startsWith("[오늘]\n- 오늘 할 일 없음\n"))
        assertTrue(mail.body.contains("[지난 일]\n- 없음\n"))
        assertTrue(mail.body.contains("[앞으로 7일]\n- 없음\n"))
    }

    @Test
    fun `overdue tasks are listed oldest first`() {
        val mail = buildMorningMail(
            listOf(MorningMailTask(today.minusDays(1), "B"), MorningMailTask(today.minusDays(10), "A")),
            today,
        )
        assertTrue(mail.body.contains("- A (10일 지남)\n- B (1일 지남)\n"))
    }

    @Test
    fun `test mail uses a different subject prefix`() {
        val mail = buildMorningMail(emptyList(), today, subjectPrefix = "[K-Calendar 테스트]")
        assertTrue(mail.subject.startsWith("[K-Calendar 테스트] 2026-12-15 "))
    }

    @Test
    fun `mime message encodes utf8 subject and plain text body`() {
        val mime = buildPlainTextMime("me@example.com", "[K-Calendar] 오늘", "[오늘]\n- 할 일")
        val (headers, body) = mime.split("\r\n\r\n", limit = 2)
        assertTrue(headers.contains("To: me@example.com"))
        assertTrue(headers.contains("Content-Type: text/plain; charset=UTF-8"))
        val subjectB64 = Regex("""Subject: =\?UTF-8\?B\?(.+)\?=""").find(headers)!!.groupValues[1]
        assertEquals("[K-Calendar] 오늘", String(Base64.getDecoder().decode(subjectB64), Charsets.UTF_8))
        assertEquals("[오늘]\r\n- 할 일", String(Base64.getMimeDecoder().decode(body), Charsets.UTF_8))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mime rejects header injection in recipient`() {
        buildPlainTextMime("a@b.com\r\nBcc: x@y.com", "s", "b")
    }
}
