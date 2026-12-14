package com.khomenote.mail

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SCOPE_GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send"

/** 로그인돼 있지 않거나 gmail.send 권한이 없다 — 설정에서 "구글 계정 연결"을 다시 해야 한다. */
class SignInRequiredException(message: String) : IllegalStateException(message)

/**
 * k-youtube의 AuthRepository와 같은 방식(GoogleSignIn + GoogleAuthUtil.getToken)에서 gmail.send 범위만 쓴다.
 * 토큰은 Play 서비스가 캐시·갱신하므로 앱에는 비밀번호·토큰·client secret을 저장하지 않는다
 * (안드로이드 OAuth 클라이언트는 패키지 이름 + 서명 SHA-1로만 식별된다).
 */
class GoogleMailAuth(private val context: Context) {
    private val gmailScope = Scope(SCOPE_GMAIL_SEND)

    private val signInClient: GoogleSignInClient by lazy {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(gmailScope)
            .build()
        GoogleSignIn.getClient(context, options)
    }

    val signInIntent: Intent get() = signInClient.signInIntent

    fun currentAccount(): GoogleSignInAccount? =
        GoogleSignIn.getLastSignedInAccount(context)?.takeIf { GoogleSignIn.hasPermissions(it, gmailScope) }

    /** 연결된 계정 이메일(= 메일을 받을 주소). 연결 안 됐으면 null. */
    fun connectedEmail(): String? = currentAccount()?.email

    /** 로그인 화면 결과 처리. 실패하면 사용자에게 보여줄 문구를 담은 예외를 던진다. */
    fun handleSignInResult(data: Intent?): String {
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
            return account.email ?: throw IllegalStateException("계정 이메일을 가져올 수 없어요")
        } catch (e: ApiException) {
            throw IllegalStateException("구글 로그인 실패 (코드 ${e.statusCode})", e)
        }
    }

    suspend fun gmailAccessToken(): String = withContext(Dispatchers.IO) {
        GoogleAuthUtil.getToken(context, androidAccount(), "oauth2:$SCOPE_GMAIL_SEND")
    }

    /** Gmail이 401을 주면 캐시된 토큰을 지워서 다음 getToken이 새 토큰을 받게 한다. */
    suspend fun invalidateToken(token: String) = withContext(Dispatchers.IO) {
        GoogleAuthUtil.clearToken(context, token)
    }

    fun signOut() {
        signInClient.signOut()
    }

    private fun androidAccount(): Account {
        val account = currentAccount() ?: throw SignInRequiredException("구글 계정 연결이 필요해요")
        val email = account.email ?: throw SignInRequiredException("계정 이메일을 가져올 수 없어요")
        return Account(email, "com.google")
    }
}
