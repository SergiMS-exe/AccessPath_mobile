package org.s3m4su.accesspath.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.s3m4su.accesspath.data.legal.LegalLinks
import org.s3m4su.accesspath.ui.components.AppLogo
import org.s3m4su.accesspath.ui.components.FormField
import org.s3m4su.accesspath.ui.components.LabeledCheckbox
import org.s3m4su.accesspath.ui.components.LegalLink
import org.s3m4su.accesspath.ui.components.LinkText
import org.s3m4su.accesspath.ui.components.PrimaryButton
import org.s3m4su.accesspath.ui.components.SecondaryButton
import org.s3m4su.accesspath.ui.theme.AccessPathTheme

@OptIn(ExperimentalLayoutApi::class)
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

    val isLogin = state.tab == AuthTab.LOGIN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 32.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLogo(size = 56.dp)
            Text(
                text = "AccessPath",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        }
        Spacer(Modifier.height(48.dp))

        AnimatedContent(
            targetState = state.tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "auth"
        ) { currentTab ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (currentTab == AuthTab.LOGIN) "Entrar" else "Crear una cuenta",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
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

        state.infoMessage?.let { msg ->
            Text(
                text = msg,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        state.errorMessage?.let { msg ->
            Text(
                text = msg,
                color = colors.error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Assertive }
            )
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = when {
                state.isLoading -> "Un momento…"
                isLogin -> "Entrar"
                else -> "Crear una cuenta"
            },
            onClick = viewModel::submit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading
        )
        Spacer(Modifier.height(16.dp))
        SecondaryButton(
            text = if (isLogin) "Crear una cuenta" else "Ya tengo cuenta",
            onClick = { viewModel.switchTab(if (isLogin) AuthTab.REGISTER else AuthTab.LOGIN) },
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading
        )

        if (isLogin) {
            Spacer(Modifier.height(40.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                LegalLink("Privacidad", LegalLinks.PRIVACY, color = colors.textSecondary)
                LegalLink("Términos", LegalLinks.TERMS, color = colors.textSecondary)
                LegalLink("Aviso legal", LegalLinks.LEGAL_NOTICE, color = colors.textSecondary)
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(32.dp))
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
        label = "Correo",
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = password,
        onValueChange = onPasswordChange,
        label = "Contraseña",
        isPassword = true,
        imeAction = ImeAction.Done,
        onImeAction = { onSubmit() }
    )
    LinkText(text = "He olvidado la contraseña", onClick = onForgotPassword)
}

@OptIn(ExperimentalLayoutApi::class)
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
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = email,
        onValueChange = onEmailChange,
        label = "Correo",
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = password,
        onValueChange = onPasswordChange,
        label = "Contraseña",
        isPassword = true,
        imeAction = ImeAction.Next,
        onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
    )
    AuthField(
        value = passwordConfirm,
        onValueChange = onPasswordConfirmChange,
        label = "Confirmar contraseña",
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        LegalLink("Términos de uso", LegalLinks.TERMS)
        LegalLink("Política de privacidad", LegalLinks.PRIVACY)
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {}
) {
    var passwordVisible by remember { mutableStateOf(value = false) }

    FormField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                        tint = AccessPathTheme.colors.textSecondary
                    )
                }
            }
        } else {
            null
        }
    )
}
