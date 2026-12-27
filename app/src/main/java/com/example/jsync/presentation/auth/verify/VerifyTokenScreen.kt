package com.example.jsync.presentation.auth.verify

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.jsync.data.models.VerificationTokenPurpose
import com.example.jsync.ui.theme.JSyncTheme
import com.example.jsync.ui.theme.blue80
import org.koin.androidx.compose.koinViewModel

@Composable
fun VerifyTokenScreen(
    purpose: VerificationTokenPurpose,
    viewModel: VerifyTokenViewModel = koinViewModel(),
    onBack: () -> Unit = {},
    onVerified: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    VerifyTokenScreenContent(
        purpose = purpose,
        uiState = uiState,
        onBack = onBack,
        onTokenChanged = viewModel::onTokenChanged,
        onVerifyClick = { viewModel.verifyToken(purpose, onVerified) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerifyTokenScreenContent(
    purpose: VerificationTokenPurpose,
    uiState: VerifyTokenUiState,
    onBack: () -> Unit = {},
    onTokenChanged: (String) -> Unit = {},
    onVerifyClick: () -> Unit = {},
) {
    val title = when (purpose) {
        VerificationTokenPurpose.EMAIL_VERIFICATION -> "Verify Email"
        VerificationTokenPurpose.PASSWORD_RESET -> "Verify Reset Code"
    }
    val subtitle = when (purpose) {
        VerificationTokenPurpose.EMAIL_VERIFICATION ->
            "Enter the 6-digit verification token sent to your email address to verify your account."
        VerificationTokenPurpose.PASSWORD_RESET ->
            "Enter the 6-digit verification token sent to your email address to continue resetting your password."
    }
    val headerIcon = when (purpose) {
        VerificationTokenPurpose.EMAIL_VERIFICATION -> Icons.Default.MarkEmailRead
        VerificationTokenPurpose.PASSWORD_RESET -> Icons.Default.VerifiedUser
    }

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
                enabled = !uiState.isVerifying,
                onTokenChanged = onTokenChanged,
                onDone = onVerifyClick,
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

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onVerifyClick,
                enabled = uiState.isTokenComplete && !uiState.isVerifying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = blue80,
                    contentColor = Color.White,
                ),
            ) {
                if (uiState.isVerifying) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = "Verify",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SixDigitTokenField(
    token: String,
    isError: Boolean,
    enabled: Boolean,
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
            imeAction = ImeAction.Done,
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
        VerifyTokenScreenContent(
            purpose = VerificationTokenPurpose.EMAIL_VERIFICATION,
            uiState = VerifyTokenUiState(token = "4829"),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VerifyPasswordResetTokenPreview() {
    JSyncTheme(darkTheme = true) {
        VerifyTokenScreenContent(
            purpose = VerificationTokenPurpose.PASSWORD_RESET,
            uiState = VerifyTokenUiState(token = "482910"),
        )
    }
}
