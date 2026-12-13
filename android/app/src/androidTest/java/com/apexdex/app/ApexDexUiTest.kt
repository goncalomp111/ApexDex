package com.apexdex.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.apexdex.app.feature.auth.AuthScreen
import com.apexdex.app.feature.auth.AuthScreenMode
import com.apexdex.app.feature.auth.AuthUiState
import com.apexdex.app.ui.theme.ApexDexTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ApexDexUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun authScreen_rendersWelcomeOptions_andNavigatesToGuestAndLogin() {
        var guestClicked = false
        var uiState by mutableStateOf(AuthUiState(mode = AuthScreenMode.WELCOME))

        composeTestRule.setContent {
            ApexDexTheme {
                AuthScreen(
                    state = uiState,
                    onModeChange = { uiState = uiState.copy(mode = it) },
                    onUsernameChanged = {},
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onFullNameChanged = {},
                    onBioChanged = {},
                    onToggleInterest = {},
                    onSubmitLogin = {},
                    onSubmitRegister = {},
                    onContinueAsGuest = { guestClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("APEXDEX").assertIsDisplayed()
        composeTestRule.onNodeWithText("Iniciar Sessão").assertIsDisplayed()
        composeTestRule.onNodeWithText("Criar Conta").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continuar como Visitante").assertIsDisplayed()

        composeTestRule.onNodeWithText("Continuar como Visitante").performClick()
        assertTrue(guestClicked)

        composeTestRule.onNodeWithText("Iniciar Sessão").performClick()
        composeTestRule.onNodeWithText("Bem-vindo de volta").assertIsDisplayed()
    }
}
