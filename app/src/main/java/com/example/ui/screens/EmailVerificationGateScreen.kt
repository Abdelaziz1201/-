package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.reloadAndCheckEmailVerified
import com.example.auth.resendEmailVerification
import com.example.i18n.tr
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EmailVerificationGateScreen(
    email: String,
    onVerified: () -> Unit,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val brand = TaxiNadorThemeExtras.brandColors

    var isChecking by remember { mutableStateOf(false) }
    var isResending by remember { mutableStateOf(false) }
    var cooldownSeconds by remember { mutableIntStateOf(60) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF4A0A12), MaterialTheme.colorScheme.background),
                    endY = 820f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, brand.limeVolt.copy(alpha = 0.45f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = tr("تأكيد البريد الإلكتروني", "Vérification e-mail", "Email verification"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Text(
                        text = tr(
                            "أكّد بريدك الإلكتروني أولاً",
                            "Vérifiez votre e-mail d'abord",
                            "Verify your email first"
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = tr(
                            "لقد أرسلنا رابط التأكيد إلى البريد الإلكتروني التالي. يرجى فتح الرسالة والضغط على الرابط (تحقق أيضاً من الرسائل غير المرغوب فيها Spam) ثم العودة هنا.",
                            "Nous avons envoyé un lien de confirmation à l'adresse ci-dessous. Ouvrez le message (vérifiez aussi les spams) puis revenez ici.",
                            "We sent a confirmation link to the email below. Open the email (check spam too), click the link, then return here."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = email,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (statusMessage != null) {
                        Surface(
                            color = if (isError) MaterialTheme.colorScheme.errorContainer
                            else brand.emeraldOnline.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                                else brand.emeraldOnline,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                isChecking = true
                                statusMessage = null
                                reloadAndCheckEmailVerified()
                                    .onSuccess { verified ->
                                        if (verified) {
                                            isError = false
                                            statusMessage = "تم تأكيد بريدك الإلكتروني بنجاح!"
                                            onVerified()
                                        } else {
                                            isError = true
                                            statusMessage = "لم يتم تأكيد البريد الإلكتروني بعد. يرجى فتح رابط التأكيد المرسل إلى بريدك ثم المحاولة مجدداً."
                                        }
                                    }
                                    .onFailure {
                                        isError = true
                                        statusMessage = it.message ?: "تعذر التحقق من حالة البريد الإلكتروني."
                                    }
                                isChecking = false
                            }
                        },
                        enabled = !isChecking && !isResending,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = brand.limeVolt,
                            contentColor = brand.onLimeVolt
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("verify_email_check_button")
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = brand.onLimeVolt
                            )
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr("تحقق الآن والدخول", "Vérifier et entrer", "Verify & Enter"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isResending = true
                                statusMessage = null
                                resendEmailVerification()
                                    .onSuccess {
                                        isError = false
                                        cooldownSeconds = 60
                                        statusMessage = "تم إعادة إرسال رسالة التأكيد بنجاح إلى بريدك الإلكتروني."
                                    }
                                    .onFailure {
                                        isError = true
                                        statusMessage = it.message ?: "تعذر إعادة إرسال رسالة التأكيد."
                                    }
                                isResending = false
                            }
                        },
                        enabled = !isChecking && !isResending && cooldownSeconds == 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_email_resend_button")
                    ) {
                        if (isResending) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (cooldownSeconds > 0) {
                                    tr(
                                        "إعادة الإرسال ($cooldownSeconds ث)",
                                        "Renvoyer (${cooldownSeconds}s)",
                                        "Resend (${cooldownSeconds}s)"
                                    )
                                } else {
                                    tr(
                                        "إعادة إرسال رسالة التأكيد",
                                        "Renvoyer l'e-mail de vérification",
                                        "Resend verification email"
                                    )
                                }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        enabled = !isChecking && !isResending,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("verify_email_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = tr("تسجيل الخروج / تغيير الحساب", "Se déconnecter", "Sign out / switch account"),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
