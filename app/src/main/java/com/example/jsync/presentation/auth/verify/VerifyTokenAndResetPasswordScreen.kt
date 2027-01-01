package com.example.jsync.presentation.auth.verify

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.data.models.VerificationTokenIntent
import com.example.jsync.ui.theme.JSyncTheme
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel

@Composable
fun VerifyTokenAndResetPasswordScreen(
    purpose: VerificationTokenIntent,
    viewModel: VerifyTokenViewModel = koinViewModel(),
    onBack: () -> Unit = {},
    onVerified: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val handleBack: () -> Unit = {
        if (!uiState.isSubmitting) {
            viewModel.clearTemporaryAuthData(purpose)
            onBack()
        }
    }

    BackHandler(enabled = !uiState.isSubmitting) {
        handleBack()
    }

    VerifyTokenAndResetPasswordContent(
        purpose = purpose,
        uiState = uiState,
        onBack = handleBack,
        onTokenChanged = viewModel::onTokenChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
        onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
        onToggleConfirmPasswordVisibility = viewModel::toggleConfirmPasswordVisibility,
        onSubmitClick = { viewModel.submit(purpose, onVerified) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerifyTokenAndResetPasswordContent(
    purpose: VerificationTokenIntent,
    uiState: VerifyTokenUiState,
    onBack: () -> Unit = {},
    onTokenChanged: (String) -> Unit = {},
    onPasswordChanged: (String) -> Unit = {},
    onConfirmPasswordChanged: (String) -> Unit = {},
    onTogglePasswordVisibility: () -> Unit = {},
    onToggleConfirmPasswordVisibility: () -> Unit = {},
    onSubmitClick: () -> Unit = {},
) {
    val isPasswordReset = purpose == VerificationTokenIntent.ACCOUNT_PASSWORD_RESET
    val title = if (isPasswordReset) "Reset Password" else "Verify Email"
    val subtitle = if (isPasswordReset) {
        "Enter the 6-digit verification token sent to your email and set your new password."
    } else {
        "Enter the 6-digit verification token sent to your email address to verify your account."
    }
    val headerIcon = if (isPasswordReset) Icons.Default.LockReset else Icons.Default.MarkEmailRead
    val actionButtonText = if (isPasswordReset) "Set Password" else "Verify Token"

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = blue80,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.size(72.dp),
                shape = RoundedCornerShape(20.dp),
                color = blue80.copy(alpha = 0.14f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = blue80,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(32.dp))

            SixDigitTokenField(
                token = uiState.token,
                isError = uiState.tokenError != null,
                enabled = !uiState.isSubmitting,
                imeAction = if (isPasswordReset) ImeAction.Next else ImeAction.Done,
                onTokenChanged = onTokenChanged,
                onDone = {
                    if (!isPasswordReset) onSubmitClick()
                },
            )

            if (uiState.tokenError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = uiState.tokenError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }

            if (isPasswordReset) {
                Spacer(modifier = Modifier.height(24.dp))

                PasswordInputField(
                    value = uiState.password,
                    onValueChange = onPasswordChanged,
                    label = "New Password",
                    placeholder = "Enter new password",
                    isVisible = uiState.isPasswordVisible,
                    onToggleVisibility = onTogglePasswordVisibility,
                    enabled = !uiState.isSubmitting,
                    errorText = uiState.passwordError,
                    imeAction = ImeAction.Next,
                )

                Spacer(modifier = Modifier.height(14.dp))

                PasswordInputField(
                    value = uiState.confirmPassword,
                    onValueChange = onConfirmPasswordChanged,
                    label = "Confirm Password",
                    placeholder = "Re-enter new password",
                    isVisible = uiState.isConfirmPasswordVisible,
                    onToggleVisibility = onToggleConfirmPasswordVisibility,
                    enabled = !uiState.isSubmitting,
                    errorText = uiState.confirmPasswordError,
                    imeAction = ImeAction.Done,
                    onDone = onSubmitClick,
                )
            }

            if (uiState.submitError != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = uiState.submitError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onSubmitClick,
                enabled = uiState.canSubmit(purpose),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = blue80,
                    contentColor = Color.White,
                ),
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = actionButtonText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    enabled: Boolean,
    errorText: String?,
    imeAction: ImeAction,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Password,
                contentDescription = null,
                tint = blue80,
            )
        },
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isVisible) "Hide $label" else "Show $label",
                )
            }
        },
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        enabled = enabled,
        isError = errorText != null,
        supportingText = if (errorText != null) {
            { Text(errorText) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone() },
        ),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = blue80,
            focusedLabelColor = blue80,
            cursorColor = blue80,
        ),
    )
}

@Composable
private fun SixDigitTokenField(
    token: String,
    isError: Boolean,
    enabled: Boolean,
    imeAction: ImeAction,
    onTokenChanged: (String) -> Unit,
    onDone: () -> Unit,
) {
    BasicTextField(
        value = token,
        onValueChange = onTokenChanged,
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(blue80),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone() },
        ),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(VerifyTokenUiState.TOKEN_LENGTH) { index ->
                    val char = token.getOrNull(index)?.toString() ?: ""
                    val isFocusedBox = token.length == index
                    val borderColor = when {
                        isError -> MaterialTheme.colorScheme.error
                        isFocusedBox || char.isNotEmpty() -> blue80
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    }
                    val borderWidth = if (isFocusedBox || char.isNotEmpty()) 2.dp else 1.dp

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .background(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = char,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun VerifyEmailTokenPreview() {
    JSyncTheme(darkTheme = false) {
        VerifyTokenAndResetPasswordContent(
            purpose = VerificationTokenIntent.EMAIL_VERIFICATION,
            uiState = VerifyTokenUiState(token = "4829"),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VerifyPasswordResetTokenPreview() {
    JSyncTheme(darkTheme = true) {
        VerifyTokenAndResetPasswordContent(
            purpose = VerificationTokenIntent.ACCOUNT_PASSWORD_RESET,
            uiState = VerifyTokenUiState(
                token = "482910",
                password = "secret123",
                confirmPassword = "secret123",
            ),
        )
    }
}
