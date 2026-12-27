package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.*
import com.example.ui.components.CategoryPickerBottomSheet
import com.example.ui.components.CommunePickerBottomSheet
import com.example.ui.components.HirfaCard
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalHirfaStrings

private enum class AuthMode { LOGIN, REGISTER, OTP }

@Composable
fun AuthScreen(
    loading: Boolean,
    error: String,
    info: String,
    otpSent: Boolean,
    showResendConfirmation: Boolean = false,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String, String, UserRole, String, String, String) -> Unit,
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String, String) -> Unit,
    onResendConfirmation: (String) -> Unit = {},
    onResetOtp: () -> Unit = {},
    onToggleLanguage: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val s = LocalHirfaStrings.current
    val lang = LocalAppLanguage.current
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.CUSTOMER) }
    var commune by remember { mutableStateOf("البويرة") }
    var craft by remember { mutableStateOf("plumbing") }

    var showCommuneSheet by remember { mutableStateOf(false) }
    var showCraftSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language Switcher Top Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(
                onClick = onToggleLanguage,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.testTag("auth_language_toggle")
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (lang == AppLanguage.AR) "Français" else "العربية")
            }
        }

        Spacer(Modifier.height(10.dp))

        // Clean Brand Header with Generated App Icon
        Image(
            painter = painterResource(R.drawable.hirfa_app_icon),
            contentDescription = s.appName,
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
        )
        Spacer(Modifier.height(12.dp))
        Text(s.authWelcomeTitle, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            s.authWelcomeSub,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        // 100% Free Forever Pill
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(50)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(s.freeForeverBadge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        Spacer(Modifier.height(18.dp))

        // Auth Mode Selector (Email/Password Sign In, Register, Email OTP — zero SHA-1!)
        HirfaCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    AuthMode.LOGIN to s.authTabLogin,
                    AuthMode.REGISTER to s.authTabRegister,
                    AuthMode.OTP to s.authTabOtp
                ).forEach { (itemMode, label) ->
                    val active = mode == itemMode
                    Button(
                        onClick = { mode = itemMode; onClearFeedback() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                            contentColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (error.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (info.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(info, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (mode == AuthMode.REGISTER) {
                // Role toggle
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = role == UserRole.CUSTOMER,
                        onClick = { role = UserRole.CUSTOMER },
                        label = { Text(s.roleCustomer) },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = role == UserRole.ARTISAN,
                        onClick = { role = UserRole.ARTISAN },
                        label = { Text(s.roleArtisan) },
                        leadingIcon = { Icon(Icons.Rounded.Handyman, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(s.fullNameLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_name_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.phoneLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showCommuneSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(BouiraData.findCommuneDisplay(commune, lang))
                }
                if (role == UserRole.ARTISAN) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showCraftSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Construction, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(BouiraData.findCategoryDisplay(craft, lang))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(s.emailLabel) },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
            )

            if (mode != AuthMode.OTP) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(s.passwordLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                )
            } else if (otpSent) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { otpCode = it },
                    label = { Text(s.otpCodeLabel) },
                    leadingIcon = { Icon(Icons.Rounded.Pin, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    when (mode) {
                        AuthMode.LOGIN -> onSignIn(email, password)
                        AuthMode.REGISTER -> onSignUp(email, password, fullName, role, commune, if (role == UserRole.ARTISAN) craft else "", phone)
                        AuthMode.OTP -> if (!otpSent) onSendOtp(email) else onVerifyOtp(email, otpCode)
                    }
                },
                enabled = !loading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("auth_submit_button")
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(
                        when (mode) {
                            AuthMode.LOGIN -> s.signInBtn
                            AuthMode.REGISTER -> s.registerBtn
                            AuthMode.OTP -> if (!otpSent) s.sendOtpBtn else s.verifyOtpBtn
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (showResendConfirmation && mode != AuthMode.OTP) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { onResendConfirmation(email) },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().testTag("auth_resend_confirmation_btn")
                ) {
                    Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.resendConfirmBtn)
                }
            }

            if (mode == AuthMode.OTP && otpSent) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { onSendOtp(email) }, enabled = !loading) {
                        Text(s.resendOtpBtn)
                    }
                    TextButton(onClick = { otpCode = ""; onResetOtp() }, enabled = !loading) {
                        Text(s.changeEmailBtn)
                    }
                }
            }
        }
    }

    if (showCommuneSheet) {
        CommunePickerBottomSheet(
            selectedCommune = commune,
            allowAll = false,
            onSelect = { if (it != null) commune = it },
            onDismiss = { showCommuneSheet = false }
        )
    }

    if (showCraftSheet) {
        CategoryPickerBottomSheet(
            selectedCategory = craft,
            allowAll = false,
            onSelect = { if (it != null) craft = it },
            onDismiss = { showCraftSheet = false }
        )
    }
}
