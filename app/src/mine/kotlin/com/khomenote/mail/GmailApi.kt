package com.khomenote.mail

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.Base64

/** Gmail API가 401(토큰 만료/폐기)을 돌려줬다 — 토큰을 지우고 한 번 다시 받아 재시도할 수 있다. */
class GmailUnauthorizedException(message: String) : IOException(message)

/** k-youtube(com.dayfly2u.ytsubdigest)의 GmailApi와 같은 방식 — OkHttp로 messages.send를 직접 호출한다. 본문만 text/plain. */
class GmailApi(private val client: OkHttpClient = OkHttpClient()) {
    suspend fun sendPlainText(accessToken: String, to: String, subject: String, body: String): Unit =
        withContext(Dispatchers.IO) {
            val raw = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(buildPlainTextMime(to, subject, body).toByteArray(Charsets.UTF_8))
            val requestBody = JSONObject().put("raw", raw).toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .post(requestBody)
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 401) throw GmailUnauthorizedException("Gmail API 401")
                if (!response.isSuccessful) throw IOException("Gmail API 오류 ${response.code}: ${response.body.string().take(300)}")
            }
        }
}

/** RFC 2822 메시지. 제목은 RFC 2047 UTF-8 B 인코딩, 본문은 UTF-8 text/plain을 base64로 실어 줄 길이·8bit 문제를 피한다. */
internal fun buildPlainTextMime(to: String, subject: String, body: String): String {
    // 헤더 줄에 그대로 들어가는 값이라 줄바꿈이 있으면 다른 헤더가 끼어들 수 있다.
    require(to.isNotBlank() && to.none { it == '\r' || it == '\n' }) { "받는 주소가 올바르지 않습니다." }
    val encodedSubject = "=?UTF-8?B?${Base64.getEncoder().encodeToString(subject.toByteArray(Charsets.UTF_8))}?="
    val encodedBody = Base64.getMimeEncoder().encodeToString(body.replace("\n", "\r\n").toByteArray(Charsets.UTF_8))
    return "To: $to\r\n" +
        "Subject: $encodedSubject\r\n" +
        "MIME-Version: 1.0\r\n" +
        "Content-Type: text/plain; charset=UTF-8\r\n" +
        "Content-Transfer-Encoding: base64\r\n" +
        "\r\n" +
        encodedBody
}
