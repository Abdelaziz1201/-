package com.example.ui.screens

import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.sendPasswordReset
import com.example.auth.signInWithEmail
import com.example.auth.signUpWithEmail
import com.example.data.MoroccanPhoneHelper
import com.example.i18n.LocalAppLanguage
import com.example.i18n.tr
import com.example.ui.components.LanguageSwitcherPill
import com.example.ui.components.PrivacyPolicyTextButton
import com.example.ui.theme.TaxiNadorThemeExtras
import kotlinx.coroutines.launch

private enum class AuthMethodTab {
    GOOGLE, EMAIL
}

@Composable
fun AuthScreen(
    onAuthSuccess: (prefilledPhone: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val brand = TaxiNadorThemeExtras.brandColors
    val currentLang = LocalAppLanguage.current

    var selectedTab by remember { mutableStateOf(AuthMethodTab.GOOGLE) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    // Email/Password state (+ optional direct phone number without SMS OTP)
    var isSignUpMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { onAuthSuccess("") },
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF4A0A12),
                        MaterialTheme.colorScheme.background
                    ),
                    endY = 950f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Card featuring Nador Marchica Corniche artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_nador_hero),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xD90A0A0C))
                            )
                        )
                )
                LanguageSwitcherPill(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0A12))
                            .border(2.dp, brand.limeVolt, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_taxi_icon),
                            contentDescription = tr("شعار طاكسي الناظور", "Logo Taxi Nador", "Taxi Nador logo"),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = tr("طاكسي الناظور", "Taxi Nador", "Taxi Nador"),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = tr(
                                "طاكسي صغير وكبير • إقليم الناظور",
                                "Petit & Grand Taxi • Province de Nador",
                                "Petit & Grand Taxi • Nador Province"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = brand.limeVolt
                        )
                    }
                }
            }

            // 2-tab auth method switcher (Google / Email)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AuthTabPill(
                        label = tr("Google", "Google", "Google"),
                        icon = Icons.Rounded.AccountCircle,
                        selected = selectedTab == AuthMethodTab.GOOGLE,
                        onClick = {
                            isLoading = false
                            selectedTab = AuthMethodTab.GOOGLE
                            errorMessage = null
                            infoMessage = null
                        },
                        testTag = "auth_tab_google",
                        modifier = Modifier.weight(1f)
                    )
                    AuthTabPill(
                        label = tr("البريد الإلكتروني", "E-mail", "Email"),
                        icon = Icons.Rounded.Email,
                        selected = selectedTab == AuthMethodTab.EMAIL,
                        onClick = {
                            isLoading = false
                            selectedTab = AuthMethodTab.EMAIL
                            errorMessage = null
                            infoMessage = null
                        },
                        testTag = "auth_tab_email",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (infoMessage != null) {
                Surface(
                    color = brand.emeraldOnline.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, brand.emeraldOnline.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = infoMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = brand.emeraldOnline,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            AnimatedContent(targetState = selectedTab, label = "auth_tab_content") { tab ->
                when (tab) {
                    AuthMethodTab.GOOGLE -> Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                isLoading = true
                                errorMessage = null
                                infoMessage = null
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess("")
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                        errorMessage = currentLang.tr(
                                            "تم إلغاء تسجيل الدخول بحساب Google. اختر حساب Google للمتابعة.",
                                            "Connexion Google annulée. Choisissez un compte Google.",
                                            "Google sign-in was cancelled. Select a Google account."
                                        )
                                    }
                                )
                            },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = brand.limeVolt,
                                contentColor = brand.onLimeVolt
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = brand.onLimeVolt
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    text = tr("تسجيل الدخول بحساب Google", "Continuer avec Google", "Continue with Google"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        AuthFeatureRow(
                            icon = Icons.Rounded.CheckCircle,
                            title = tr("تفاوض حر ومباشر على السعر", "Négociation libre du prix", "Direct, flexible fare bidding"),
                            subtitle = tr("اقبل السعر المقترح أو اقترح تعريفة عادلة بالدرهم.", "Acceptez l'offre ou proposez un tarif juste en DH.", "Accept or propose a fair price in Moroccan Dirhams.")
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.Speed,
                            title = tr("تغطية شاملة لإقليم الناظور", "Couverture complète de Nador", "Full Nador coverage"),
                            subtitle = tr("الكورنيش، أولاد ميمون، بني أنصار، سلوان ومطار العروي.", "Corniche, Ouled Mimoun, Béni Ansar, Selouane et Aéroport.", "Corniche, Ouled Mimoun, Beni Ansar, Selouane & Airport.")
                        )
                        AuthFeatureRow(
                            icon = Icons.Rounded.TrendingUp,
                            title = tr("متابعة المداخيل اليومية", "Suivi des revenus", "Daily earnings tracking"),
                            subtitle = tr("سجّل رحلات التطبيق ورحلات الشارع في مكان واحد.", "Suivez vos courses app et rue au même endroit.", "Log app rides and street hails in one place.")
                        )
                    }

                    AuthMethodTab.EMAIL -> Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        isSignUpMode = false
                                        errorMessage = null
                                        infoMessage = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (!isSignUpMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("email_mode_login")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = tr("تسجيل الدخول", "Connexion", "Sign In"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (!isSignUpMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        isSignUpMode = true
                                        errorMessage = null
                                        infoMessage = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSignUpMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("email_mode_signup")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = tr("إنشاء حساب جديد", "Créer un compte", "Create Account"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSignUpMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (isSignUpMode) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { if (it.length <= 60) fullName = it },
                                    label = { Text(tr("الاسم الكامل", "Nom complet", "Full name")) },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_fullname_input")
                                )
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { if (it.length <= 20) phoneInput = it },
                                    label = {
                                        Text(
                                            tr(
                                                "رقم الهاتف (06/07 - بدون SMS)",
                                                "Téléphone (06/07 - sans SMS)",
                                                "Phone number (06/07 - no SMS)"
                                            )
                                        )
                                    },
                                    placeholder = { Text("0612345678") },
                                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    isError = phoneInput.isNotBlank() && !MoroccanPhoneHelper.isValid(phoneInput),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_signup_phone_input")
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { if (it.length <= 120) email = it },
                                label = { Text(tr("البريد الإلكتروني", "Adresse e-mail", "Email address")) },
                                placeholder = { Text("name@example.com") },
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { if (it.length <= 128) password = it },
                                label = { Text(tr("كلمة المرور", "Mot de passe", "Password")) },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = tr("إظهار أو إخفاء كلمة المرور", "Afficher mot de passe", "Toggle password")
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )

                            if (isSignUpMode) {
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { if (it.length <= 128) confirmPassword = it },
                                    label = { Text(tr("تأكيد كلمة المرور", "Confirmer mot de passe", "Confirm password")) },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_confirm_password_input")
                                )
                                Text(
                                    text = tr(
                                        "سنرسل رابط تأكيد حقيقي إلى بريدك الإلكتروني ولن يمكنك الدخول قبل تأكيده.",
                                        "Un vrai lien de vérification sera envoyé à votre e-mail avant l'accès.",
                                        "A real verification link will be sent to your email before you can enter."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        val cleanEmail = email.trim()
                                        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                            errorMessage = "أدخل بريدك الإلكتروني الصحيح أولاً لإرسال رابط إعادة التعيين."
                                            return@TextButton
                                        }
                                        scope.launch {
                                            isLoading = true
                                            errorMessage = null
                                            infoMessage = null
                                            sendPasswordReset(cleanEmail)
                                                .onSuccess {
                                                    infoMessage = "تم إرسال رابط إعادة تعيين كلمة المرور إلى بريدك الإلكتروني."
                                                }
                                                .onFailure {
                                                    errorMessage = it.message
                                                }
                                            isLoading = false
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(tr("نسيت كلمة المرور؟", "Mot de passe oublié ?", "Forgot password?"))
                                }
                            }

                            Button(
                                onClick = {
                                    val cleanEmail = email.trim()
                                    if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                                        errorMessage = "يرجى إدخال بريد إلكتروني صحيح."
                                        return@Button
                                    }
                                    if (password.length < 6) {
                                        errorMessage = "كلمة المرور يجب أن تحتوي على 6 أحرف على الأقل."
                                        return@Button
                                    }
                                    if (isSignUpMode && password != confirmPassword) {
                                        errorMessage = "كلمتا المرور غير متطابقتين."
                                        return@Button
                                    }
                                    if (isSignUpMode && phoneInput.isNotBlank() && !MoroccanPhoneHelper.isValid(phoneInput)) {
                                        errorMessage = "صيغة رقم الهاتف غير صحيحة (مثال: 0612345678)."
                                        return@Button
                                    }
                                    scope.launch {
                                        isLoading = true
                                        errorMessage = null
                                        infoMessage = null
                                        if (isSignUpMode) {
                                            signUpWithEmail(fullName, cleanEmail, password)
                                                .onSuccess {
                                                    infoMessage = "تم إنشاء الحساب وإرسال رابط التأكيد إلى بريدك الإلكتروني."
                                                    onAuthSuccess(phoneInput.trim())
                                                }
                                                .onFailure { errorMessage = it.message }
                                        } else {
                                            signInWithEmail(cleanEmail, password)
                                                .onSuccess { onAuthSuccess("") }
                                                .onFailure { errorMessage = it.message }
                                        }
                                        isLoading = false
                                    }
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = brand.limeVolt,
                                    contentColor = brand.onLimeVolt
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("email_auth_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = brand.onLimeVolt
                                    )
                                } else {
                                    Text(
                                        text = if (isSignUpMode) {
                                            tr("إنشاء الحساب وإرسال التأكيد", "Créer et vérifier", "Create & Verify Email")
                                        } else {
                                            tr("تسجيل الدخول بالبريد", "Se connecter", "Sign In with Email")
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = tr(
                    "دخول آمن ومرتبط بحسابك لحفظ رحلاتك ومداخيلك",
                    "Connexion sécurisée pour sauvegarder vos courses et revenus",
                    "Secure sign-in to keep your rides and earnings synced"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            PrivacyPolicyTextButton(testTag = "auth_privacy_policy_button")
        }
    }
}

@Composable
private fun AuthTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val brand = TaxiNadorThemeExtras.brandColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) brand.limeVolt else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) brand.onLimeVolt else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) brand.onLimeVolt else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
