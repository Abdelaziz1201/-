package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseUser.requiresEmailVerification(): Boolean {
    if (isAnonymous) return false
    val usesPasswordProvider = providerData.any { it.providerId == "password" }
    val usesGoogleOrPhone = providerData.any { it.providerId == "google.com" || it.providerId == "phone" }
    return usesPasswordProvider && !usesGoogleOrPhone && !isEmailVerified
}

fun translateFirebaseAuthError(error: Throwable): String {
    if (error is FirebaseNetworkException) {
        return "لا يوجد اتصال بالإنترنت حالياً. يرجى التحقق من الشبكة والمحاولة مجدداً."
    }
    if (error is FirebaseTooManyRequestsException) {
        return "تم إرسال محاولات كثيرة جداً. يرجى الانتظار قليلاً ثم المحاولة مرة أخرى."
    }
    if (error is FirebaseAuthWeakPasswordException) {
        return "كلمة المرور ضعيفة. يرجى استخدام 6 أحرف أو أرقام على الأقل."
    }
    if (error is FirebaseAuthUserCollisionException) {
        return "هذا البريد الإلكتروني مستعمل بالفعل بحساب آخر. يمكنك تسجيل الدخول مباشرة."
    }
    if (error is FirebaseAuthInvalidUserException) {
        return "لا يوجد حساب مسجل بهذا البريد الإلكتروني. يمكنك إنشاء حساب جديد."
    }
    if (error is FirebaseAuthInvalidCredentialsException) {
        return when (error.errorCode) {
            "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة."
            "ERROR_INVALID_PHONE_NUMBER" -> "صيغة رقم الهاتف غير صحيحة (مثال: 0612345678 أو +212612345678)."
            "ERROR_INVALID_VERIFICATION_CODE" -> "رمز التحقق غير صحيح. يرجى التأكد من الأرقام الستة."
            "ERROR_SESSION_EXPIRED" -> "انتهت صلاحية رمز التحقق. يرجى طلب رمز جديد."
            else -> "البريد الإلكتروني أو كلمة المرور غير صحيحة."
        }
    }
    if (error is FirebaseAuthException) {
        val code = error.errorCode
        val msg = error.message.orEmpty()
        return when {
            code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "هذه الطريقة غير مفعّلة حالياً في إعدادات Firebase Authentication. يجب تفعيلها من لوحة Firebase Console."
            msg.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                "خدمة رسائل SMS عبر Firebase تتطلب تفعيل خطة Blaze في لوحة Firebase Console."
            code == "ERROR_USER_DISABLED" ->
                "تم تعطيل هذا الحساب. يرجى التواصل مع إدارة التطبيق."
            code == "ERROR_MISSING_CLIENT_IDENTIFIER" || msg.contains("CAPTCHA", ignoreCase = true) || msg.contains("app identifier", ignoreCase = true) ->
                "تعذر التحقق من أمان التطبيق (تحقق من تسجيل SHA-1/SHA-256 في Firebase Console)."
            else -> error.localizedMessage ?: "تعذر إتمام عملية تسجيل الدخول."
        }
    }
    return error.localizedMessage ?: "تعذر إتمام العملية. يرجى المحاولة مجدداً."
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر تشغيل تسجيل الدخول بدون نافذة النشاط.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("إعداد تسجيل الدخول بحساب Google غير مكتمل.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات الاعتماد غير متوقع.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(translateFirebaseAuthError(e))
        }
    }
}

suspend fun signUpWithEmail(
    displayName: String,
    email: String,
    password: String
): Result<Unit> {
    return try {
        val result = Firebase.auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: return Result.failure(IllegalStateException("تعذر إنشاء الحساب"))
        val cleanName = displayName.trim()
        if (cleanName.isNotEmpty()) {
            try {
                user.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(cleanName.take(60))
                        .build()
                ).await()
            } catch (e: Exception) {
                Log.w("Auth", "Failed to set displayName on signup: ${e.message}")
            }
        }
        user.sendEmailVerification().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Email sign-up failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

suspend fun signInWithEmail(
    email: String,
    password: String
): Result<FirebaseUser> {
    return try {
        val result = Firebase.auth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: return Result.failure(IllegalStateException("تعذر تسجيل الدخول"))
        user.reload().await()
        val refreshed = Firebase.auth.currentUser ?: user
        Result.success(refreshed)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Email sign-in failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

suspend fun sendPasswordReset(email: String): Result<Unit> {
    return try {
        Firebase.auth.sendPasswordResetEmail(email.trim()).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Password reset failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

suspend fun resendEmailVerification(): Result<Unit> {
    return try {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("يرجى تسجيل الدخول أولاً."))
        user.sendEmailVerification().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Resend email verification failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

suspend fun reloadAndCheckEmailVerified(): Result<Boolean> {
    return try {
        val user = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("يرجى تسجيل الدخول أولاً."))
        user.reload().await()
        val refreshed = Firebase.auth.currentUser
        Result.success(refreshed?.isEmailVerified == true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Reload user failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

fun sendPhoneOtp(
    context: Context,
    phoneE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val activity = context.findActivity() ?: run {
        onError("تعذر بدء التحقق برقم الهاتف بدون نافذة النشاط.")
        return
    }
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("Auth", "Phone auto-verification sign-in failed", e)
                    onError(translateFirebaseAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e("Auth", "Phone verification failed", e)
            onError(translateFirebaseAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

suspend fun verifyPhoneOtp(
    verificationId: String,
    code: String
): Result<Unit> {
    return try {
        val credential = PhoneAuthProvider.getCredential(verificationId, code.trim())
        Firebase.auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Phone OTP sign-in failed", e)
        Result.failure(Exception(translateFirebaseAuthError(e)))
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
