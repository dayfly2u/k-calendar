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
                MorningMailTask(today, "가족 · 생일"),
                MorningMailTask(today.minusDays(3), "정수기 · 필터 교체"),
                MorningMailTask(today.plusDays(2), "보일러 · 필터 청소"),
                MorningMailTask(today.plusDays(7), "에어컨 · 필터"),
                MorningMailTask(today.plusDays(1), "카드 · 결제"),
                MorningMailTask(today.plusDays(8), "너무 먼 일"),
            ),
            today,
        )
        assertEquals("[K-Calendar] 2026-12-15 오늘 2개 · 지난 1개 · 챙길 때 3개", mail.subject)
        assertEquals(
            """
            [오늘]
            - 가족 · 생일
            - 자동차 · 엔진오일 교체

            [지난 일]
            - 정수기 · 필터 교체 (3일 지남)

            [챙길 때]
            - 12/16(수) 카드 · 결제 (1일 남음)
            - 12/17(목) 보일러 · 필터 청소 (2일 남음)
            - 12/22(화) 에어컨 · 필터 (7일 남음)

            """.trimIndent(),
            mail.body,
        )
    }

    @Test
    fun `empty day still produces a mail saying nothing to do today`() {
        val mail = buildMorningMail(emptyList(), today)
        assertEquals("[K-Calendar] 2026-12-15 오늘 0개 · 지난 0개 · 챙길 때 0개", mail.subject)
        assertTrue(mail.body.startsWith("[오늘]\n- 오늘 할 일 없음\n"))
        assertTrue(mail.body.contains("[지난 일]\n- 없음\n"))
        assertTrue(mail.body.contains("[챙길 때]\n- 없음\n"))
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

    @Test
    fun `task details show cycle, reminder, summary and up to five recent records`() {
        val history = listOf(
            MorningMailRecord(LocalDate.of(2024, 1, 10), 50_000),
            MorningMailRecord(LocalDate.of(2024, 7, 10)),
            MorningMailRecord(LocalDate.of(2025, 1, 10), 55_000),
            MorningMailRecord(LocalDate.of(2025, 7, 10)),
            MorningMailRecord(LocalDate.of(2026, 1, 10), 60_000),
            MorningMailRecord(LocalDate.of(2026, 7, 10), 1_234_000),
        )
        val mail = buildMorningMail(
            listOf(
                MorningMailTask(today, "자동차 · 엔진오일", MorningMailDetails("6개월마다", "7·3·1일 전 · 오전 8:00", history)),
                MorningMailTask(today.plusDays(1), "가족 · 생일", MorningMailDetails("매년 12월 16일", "당일 · 오전 8:00", emptyList())),
            ),
            today,
        )
        assertEquals("[K-Calendar] 2026-12-15 오늘 1개 · 지난 0개 · 챙길 때 1개", mail.subject)
        assertTrue(
            mail.body.startsWith(
                """
                [오늘]
                - 자동차 · 엔진오일
                    주기: 6개월마다
                    알림: 7·3·1일 전 · 오전 8:00
                    이력 요약: 총 6회 · 처음 2024.01.10 · 마지막 2026.07.10 · 평균 간격 6.1개월
                    최근 이력:
                      2026.07.10 · 1,234,000원
                      2026.01.10 · 60,000원
                      2025.07.10
                      2025.01.10 · 55,000원
                      2024.07.10

                """.trimIndent(),
            ),
        )
        assertTrue(mail.body.contains("- 12/16(수) 가족 · 생일 (1일 남음)\n    주기: 매년 12월 16일\n    알림: 당일 · 오전 8:00\n    이력: 없음\n"))
    }

    @Test
    fun `single record summary has no average interval`() {
        assertEquals("총 1회 · 2026.03.01", formatHistorySummary(listOf(MorningMailRecord(LocalDate.of(2026, 3, 1)))))
    }

    @Test
    fun `reminder label lists milestones or same day`() {
        assertEquals("14·7·3·1일 전 · 오전 8:00", formatReminderLabel(14, listOf(14, 7, 3, 1), "오전 8:00"))
        assertEquals("당일 · 오후 9:30", formatReminderLabel(0, listOf(0), "오후 9:30"))
    }

    @Test
    fun `due soon follows each task's own reminder period`() {
        val mail = buildMorningMail(
            listOf(
                MorningMailTask(today.plusDays(14), "가족 · 생일", reminderLeadDays = 14),
                MorningMailTask(today.plusDays(15), "너무 이른 생일", reminderLeadDays = 14),
                MorningMailTask(today.plusDays(3), "아직 알림 전", reminderLeadDays = 1),
                MorningMailTask(today.plusDays(1), "알림 하루 전", reminderLeadDays = 1),
                MorningMailTask(today, "당일 알림", reminderLeadDays = 0),
            ),
            today,
        )
        assertEquals("[K-Calendar] 2026-12-15 오늘 1개 · 지난 0개 · 챙길 때 2개", mail.subject)
        assertTrue(mail.body.contains("[챙길 때]\n- 12/16(수) 알림 하루 전 (1일 남음)\n- 12/29(화) 가족 · 생일 (14일 남음)\n"))
    }
}
