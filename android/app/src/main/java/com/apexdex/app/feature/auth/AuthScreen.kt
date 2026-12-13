package com.apexdex.app.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.ui.theme.ApexDexThemeTokens

@Composable
fun AuthRoute(
    viewModel: AuthViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AuthScreen(
        state = state,
        onModeChange = viewModel::setMode,
        onUsernameChanged = viewModel::onUsernameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onFullNameChanged = viewModel::onFullNameChanged,
        onBioChanged = viewModel::onBioChanged,
        onToggleInterest = viewModel::toggleInterest,
        onSubmitLogin = viewModel::submitLogin,
        onSubmitRegister = viewModel::submitRegister,
        onContinueAsGuest = viewModel::continueAsGuest
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    state: AuthUiState,
    onModeChange: (AuthScreenMode) -> Unit,
    onUsernameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onFullNameChanged: (String) -> Unit,
    onBioChanged: (String) -> Unit,
    onToggleInterest: (ContentCategory) -> Unit,
    onSubmitLogin: () -> Unit,
    onSubmitRegister: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (state.mode != AuthScreenMode.WELCOME) {
                IconButton(
                    onClick = { onModeChange(AuthScreenMode.WELCOME) },
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar",
                        tint = colors.textPrimary
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(28.dp))
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                // Identidade tipográfica editorial APEXDEX
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(3.dp)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "TELEMETRIA · ROAD TRIPS · POKÉDEX",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = when (state.mode) {
                        AuthScreenMode.WELCOME -> "APEXDEX"
                        AuthScreenMode.LOGIN -> "Bem-vindo de volta"
                        AuthScreenMode.REGISTER -> "Criar Conta"
                    },
                    style = if (state.mode == AuthScreenMode.WELCOME) {
                        MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp
                        )
                    } else {
                        MaterialTheme.typography.displaySmall
                    },
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when (state.mode) {
                        AuthScreenMode.WELCOME ->
                            "Regista estradas com telemetria ao vivo, mede forças G e cataloga carros e motas na tua garagem editorial."
                        AuthScreenMode.LOGIN ->
                            "Inicia sessão para sincronizar o teu feed, garagens e dados de telemetria."
                        AuthScreenMode.REGISTER ->
                            "Define os teus interesses para personalizar rotas e avistamentos."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )

                Spacer(modifier = Modifier.height(28.dp))

                if (state.errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.statusError.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, colors.statusError.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.statusError,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                when (state.mode) {
                    AuthScreenMode.WELCOME -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { onModeChange(AuthScreenMode.LOGIN) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text(
                                    text = "Iniciar Sessão",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }

                            OutlinedButton(
                                onClick = { onModeChange(AuthScreenMode.REGISTER) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.textPrimary)
                            ) {
                                Text(
                                    text = "Criar Conta",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                thickness = 0.5.dp,
                                color = colors.borderSubtle
                            )

                            OutlinedButton(
                                onClick = onContinueAsGuest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.surfaceSecondary,
                                    contentColor = colors.textPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Explore,
                                    contentDescription = "Continuar como Visitante",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Continuar como Visitante",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }

                    AuthScreenMode.LOGIN -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.username,
                                    onValueChange = onUsernameChanged,
                                    label = { Text("Username ou Email") },
                                    placeholder = { Text("ex.: diogo_gt") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.password,
                                    onValueChange = onPasswordChanged,
                                    label = { Text("Palavra-passe") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = onSubmitLogin,
                                    enabled = !state.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = "Entrar",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AuthScreenMode.REGISTER -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.username,
                                    onValueChange = onUsernameChanged,
                                    label = { Text("Username") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.email,
                                    onValueChange = onEmailChanged,
                                    label = { Text("Email") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.fullName,
                                    onValueChange = onFullNameChanged,
                                    label = { Text("Nome completo (opcional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.bio,
                                    onValueChange = onBioChanged,
                                    label = { Text("Biografia (opcional)") },
                                    maxLines = 3,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.password,
                                    onValueChange = onPasswordChanged,
                                    label = { Text("Palavra-passe (mín. 6 carateres)") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "OS TEUS INTERESSES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ContentCategory.entries.forEach { category ->
                                        val selected = category in state.selectedInterests
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.background
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    colors.borderSubtle
                                                }
                                            ),
                                            modifier = Modifier.clickable { onToggleInterest(category) }
                                        ) {
                                            Text(
                                                text = category.labelPt,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    colors.textPrimary
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = onSubmitRegister,
                                    enabled = !state.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (state.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = "Criar Conta e Entrar",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
