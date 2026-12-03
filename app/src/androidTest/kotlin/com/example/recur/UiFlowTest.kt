package com.example.recur

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.recur.data.Store
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File

/** Starts every test from an empty app. */
class ClearDataRule : ExternalResource() {
    override fun before() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.filesDir, Store.FILE_NAME).delete()
        File(ctx.filesDir, Store.FILE_NAME + ".bak").delete()
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class UiFlowTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ClearDataRule()).around(compose)

    private fun waitForText(text: String, substring: Boolean = false) =
        compose.waitUntilAtLeastOneExists(hasText(text, substring = substring), 5_000)

    private fun addPreset(name: String) {
        compose.onNodeWithTag("fab_add").performClick()
        compose.onNodeWithTag("preset_$name").performScrollTo().performClick()
        compose.onNodeWithTag("save").performClick()
        compose.waitForIdle()
    }

    @Test fun emptyStateThenAddFromPreset() {
        compose.onNodeWithText("Every subscription, one place").assertIsDisplayed()
        compose.onNodeWithText("Add a subscription").performClick()
        compose.onNodeWithTag("preset_ChatGPT Plus").performScrollTo().performClick()
        compose.onNodeWithTag("price").assertTextContains("20")
        compose.onNodeWithTag("save").performClick()
        waitForText("$20.00")
        compose.onNodeWithTag("monthly_total").assertTextContains("$20.00")
        compose.onNodeWithTag("tab_Subscriptions").performClick()
        compose.onNodeWithTag("sub_ChatGPT Plus").assertIsDisplayed()
    }

    @Test fun editPriceFromDetail() {
        compose.onNodeWithText("Add a subscription").performClick()
        compose.onNodeWithTag("preset_Claude Pro").performScrollTo().performClick()
        compose.onNodeWithTag("save").performClick()
        compose.onNodeWithTag("tab_Subscriptions").performClick()
        compose.onNodeWithTag("sub_Claude Pro").performClick()
        compose.onNodeWithContentDescription("Edit").performClick()
        compose.onNodeWithTag("price").performTextClearance()
        compose.onNodeWithTag("price").performTextInput("25")
        compose.onNodeWithTag("save").performClick()
        waitForText("$25.00 / month", substring = true)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("sub_Claude Pro").assertTextContains("$25.00")
    }

    @Test fun swipeToDeleteAndUndo() {
        compose.onNodeWithText("Add a subscription").performClick()
        compose.onNodeWithTag("preset_Netflix").performScrollTo().performClick()
        compose.onNodeWithTag("save").performClick()
        compose.onNodeWithTag("tab_Subscriptions").performClick()
        compose.onNodeWithTag("sub_Netflix").performTouchInput { swipeLeft() }
        waitForText("Netflix deleted")
        compose.onNodeWithText("Undo").performClick()
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasTestTag("sub_Netflix"), 5_000)
    }

    @Test fun creditsAddLowAndUpdate() {
        compose.onNodeWithTag("tab_Credits").performClick()
        compose.onNodeWithText("Add credits").performClick()
        compose.onNodeWithText("OpenAI API").performClick()
        compose.onNodeWithTag("pool_remaining").performTextInput("3")
        compose.onNodeWithTag("pool_save").performScrollTo().performClick()
        waitForText("Low")
        compose.onNodeWithTag("pool_OpenAI API").assertIsDisplayed()
        compose.onNodeWithTag("update_OpenAI API").performClick()
        compose.onNodeWithTag("remaining_field").performTextClearance()
        compose.onNodeWithTag("remaining_field").performTextInput("20")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntilDoesNotExist(hasText("Low"), 5_000)
    }

    @Test fun changingCurrencyConvertsTotals() {
        compose.onNodeWithText("Add a subscription").performClick()
        compose.onNodeWithTag("preset_Claude Pro").performScrollTo().performClick()
        compose.onNodeWithTag("save").performClick()
        waitForText("$20.00")
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithTag("currency_Show totals in").performClick()
        compose.onNodeWithText("EUR").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("€17.24", substring = true) // 20 USD at the default 1.16 USD per EUR
    }

    @Test fun editorKeepsInputAcrossRecreation() {
        compose.onNodeWithText("Add a subscription").performClick()
        compose.onNodeWithTag("name").performTextInput("Side project VPS")
        compose.onNodeWithTag("price").performTextInput("6")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("name").assertTextContains("Side project VPS")
        compose.onNodeWithTag("price").assertTextContains("6")
    }

    @Test fun sampleDataAndDetail() {
        compose.onNodeWithText("Explore with sample data").performClick()
        waitForText("Coming up")
        compose.onNodeWithTag("tab_Subscriptions").performClick()
        compose.onNodeWithTag("sub_Claude Max").performClick()
        waitForText("Paid so far")
        compose.onNodeWithText("Payment history").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("sub_Claude Max").assertIsDisplayed()
    }
}
