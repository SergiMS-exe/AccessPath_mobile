package org.s3m4su.accesspath.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.defaultMinSize
import org.s3m4su.accesspath.data.legal.LegalLinks
import org.s3m4su.accesspath.ui.components.LabeledCheckbox
import org.s3m4su.accesspath.ui.components.LegalLink
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

@Composable
fun AuthScreen(onAuthenticated: () -> Unit) {
    val colors = AccessPathTheme.colors
    val viewModel: AuthViewModel = viewModel(key = "auth") { AuthViewModel() }
    val state by viewModel.state.collectAsState()

    // One-shot: navega cuando el VM emite Authenticated.
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AuthEvent.Authenticated -> onAuthenticated()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.primary.copy(alpha = 0.10f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Accessibility,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(40.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "AccessPath",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = colors.textPrimary
            )
            Text(
                text = "Accesibilidad para todos",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(32.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    AuthTab.entries.forEach { t ->
                        val selected = t == state.tab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.primary else colors.surfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .selectable(
                                    selected = selected,
                                    onClick = { viewModel.switchTab(t) },
                                    role = Role.Tab
                                )
                                .semantics {
                                    stateDescription = if (selected) "Seleccionado" else "No seleccionado"
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (t == AuthTab.LOGIN) "Iniciar sesión" else "Registrarse",
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        colors.textSecondary
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surface,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = state.tab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() }
                ) { currentTab ->
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (currentTab == AuthTab.LOGIN) {
                            LoginForm(
                                email = state.loginEmail,
                                onEmailChange = viewModel::onLoginEmailChange,
                                password = state.loginPassword,
                                onPasswordChange = viewModel::onLoginPasswordChange,
                                onSubmit = viewModel::submit,
                                onForgotPassword = viewModel::forgotPassword
                            )
                        } else {
                            RegisterForm(
                                username = state.regUsername,
                                onUsernameChange = viewModel::onRegUsernameChange,
                                email = state.regEmail,
                                onEmailChange = viewModel::onRegEmailChange,
                                password = state.regPassword,
                                onPasswordChange = viewModel::onRegPasswordChange,
                                passwordConfirm = state.regPasswordConfirm,
                                onPasswordConfirmChange = viewModel::onRegPasswordConfirmChange,
                                ageConfirmed = state.regAgeConfirmed,
                                onAgeConfirmedChange = viewModel::onRegAgeConfirmedChange,
                                termsAccepted = state.regTermsAccepted,
                                onTermsAcceptedChange = viewModel::onRegTermsAcceptedChange,
                                onSubmit = viewModel::submit
                            )
                        }
                    }
                }
            }

            state.infoMessage?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.primary.copy(alpha = 0.10f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(
                        text = msg,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            state.errorMessage?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.error.copy(alpha = 0.1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                ) {
                    Text(
                        text = msg,
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = viewModel::submit,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = if (state.tab == AuthTab.LOGIN) "Iniciar sesión" else "Crear cuenta",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginForm(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    AuthField(
        value = email,
        onValueChange = onEmailChange,
        label = "Correo electrónico",
        icon = Icons.Filled.Email,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = password,
        onValueChange = onPasswordChange,
        label = "Contraseña",
        icon = Icons.Filled.Lock,
        isPassword = true,
        imeAction = ImeAction.Done,
        onImeAction = { onSubmit() }
    )
    TextButton(
        onClick = onForgotPassword,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Text("¿Has olvidado tu contraseña?", color = AccessPathTheme.colors.primary)
    }
}

@Composable
private fun RegisterForm(
    username: String,
    onUsernameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordConfirm: String,
    onPasswordConfirmChange: (String) -> Unit,
    ageConfirmed: Boolean,
    onAgeConfirmedChange: (Boolean) -> Unit,
    termsAccepted: Boolean,
    onTermsAcceptedChange: (Boolean) -> Unit,
    onSubmit: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    AuthField(
        value = username,
        onValueChange = onUsernameChange,
        label = "Nombre de usuario (opcional)",
        icon = Icons.Filled.Person,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = email,
        onValueChange = onEmailChange,
        label = "Correo electrónico",
        icon = Icons.Filled.Email,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = password,
        onValueChange = onPasswordChange,
        label = "Contraseña",
        icon = Icons.Filled.Lock,
        isPassword = true,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = passwordConfirm,
        onValueChange = onPasswordConfirmChange,
        label = "Confirmar contraseña",
        icon = Icons.Filled.Lock,
        isPassword = true,
        imeAction = ImeAction.Done,
        onImeAction = { onSubmit() }
    )
    Text(
        text = "Mínimo $MIN_PASSWORD_LENGTH caracteres.",
        style = MaterialTheme.typography.bodySmall,
        color = AccessPathTheme.colors.textSecondary
    )
    LabeledCheckbox(
        checked = ageConfirmed,
        onCheckedChange = onAgeConfirmedChange,
        label = "Declaro que tengo 14 años o más."
    )
    LabeledCheckbox(
        checked = termsAccepted,
        onCheckedChange = onTermsAcceptedChange,
        label = "He leído y acepto los términos de uso y la política de privacidad (enlaces debajo)."
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LegalLink("Términos de uso", LegalLinks.TERMS)
        LegalLink("Política de privacidad", LegalLinks.PRIVACY)
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {}
) {
    val colors = AccessPathTheme.colors
    var passwordVisible by remember { mutableStateOf(value = false) }
    val visualTransformation = if (isPassword && !passwordVisible)
        PasswordVisualTransformation() else VisualTransformation.None

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary
            )
        },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Ocultar contrasena" else "Mostrar contrasena",
                        tint = colors.textSecondary
                    )
                }
            }
        } else null,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = visualTransformation,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceVariant,
            unfocusedContainerColor = colors.surfaceVariant,
            disabledContainerColor = colors.surfaceVariant,
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = colors.primary,
            focusedLeadingIconColor = colors.textSecondary,
            unfocusedLeadingIconColor = colors.textSecondary,
            focusedTrailingIconColor = colors.textSecondary,
            unfocusedTrailingIconColor = colors.textSecondary,
            focusedLabelColor = colors.primary,
            unfocusedLabelColor = colors.textSecondary
        )
    )
}