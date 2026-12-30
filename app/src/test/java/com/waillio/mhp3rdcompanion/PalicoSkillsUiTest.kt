package com.waillio.mhp3rdcompanion

import androidx.compose.ui.test.*
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-port-xhdpi")
class PalicoSkillsUiTest : MainActivityUiTestBase() {
    @Test fun skillTabsAndCategoryControlsUseTheSameHeight() {
        rule.onNodeWithTag("nav-search").performClick()
        rule.onNodeWithTag("field-guide-category-strip").performScrollToNode(hasTestTag("field-filter-skill"))
        rule.onNodeWithTag("field-filter-skill").performClick()
        fun height(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.height
        val tabHeight = height("hunter-skills-tab")
        assertEquals(tabHeight, height("palico-skills-tab"), .5f)
        assertEquals(tabHeight, height("skills-category-filter-button"), .5f)
        val hunterCategory = rule.onNodeWithTag("skills-category-filter-button").fetchSemanticsNode()
        assertEquals(hunterCategory.size.width.toFloat(), hunterCategory.boundsInRoot.width, .5f)
        rule.onNodeWithTag("palico-skills-tab").performClick()
        assertEquals(tabHeight, height("palico-category-filter-button"), .5f)
        val palicoCategory = rule.onNodeWithTag("palico-category-filter-button").fetchSemanticsNode()
        assertEquals(palicoCategory.size.width.toFloat(), palicoCategory.boundsInRoot.width, .5f)
    }
    @Test fun categoryToolbarFreezesForAlphabetAndResumesForListScroll() {
        rule.onNodeWithTag("nav-search").performClick()
        rule.onNodeWithTag("field-guide-category-strip").performScrollToNode(hasTestTag("field-filter-skill"))
        rule.onNodeWithTag("field-filter-skill").performClick()
        rule.onNodeWithTag("palico-skills-tab").performClick()
        rule.onNodeWithTag("palico-category-filter-button").assertIsDisplayed()
        rule.onNodeWithTag("palico-alphabet-scrubber").performTouchInput {
            swipe(Offset(centerX, height * .12f), Offset(centerX, height * .88f), durationMillis = 900)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("palico-category-filter-button").assertIsDisplayed()
        rule.onNodeWithTag("palico-skills-list").performTouchInput { swipeDown() }
        rule.onNodeWithTag("palico-skills-list").performTouchInput { swipeUp() }
        rule.waitForIdle()
        rule.onNodeWithTag("palico-category-filter-button").assertDoesNotExist()
    }
    @Test fun palicoAlphabetAndCategoryDialogAreAvailable() {
        rule.onNodeWithTag("nav-search").performClick()
        rule.onNodeWithTag("field-guide-category-strip").performScrollToNode(hasTestTag("field-filter-skill"))
        rule.onNodeWithTag("field-filter-skill").performClick()
        rule.onNodeWithTag("palico-skills-tab").performClick()
        rule.onNodeWithTag("palico-alphabet-scrubber").assertIsDisplayed()
        rule.onNodeWithTag("palico-category-filter-button").performScrollTo().performClick()
        rule.onNodeWithTag("palico-category-filter-dialog").assertIsDisplayed()
        rule.onNodeWithText("Offense").performClick()
        rule.onNodeWithText("Done").performClick()
        rule.onNodeWithTag("palico-skills-list").assertIsDisplayed()
    }
    @Test fun switchingAndSearchingPreservesHunterSkills() {
        rule.onNodeWithTag("nav-search").performClick()
        rule.onNodeWithTag("field-guide-category-strip").performScrollToNode(hasTestTag("field-filter-skill"))
        rule.onNodeWithTag("field-filter-skill").performClick()
        rule.onNodeWithTag("skills-browser").assertIsDisplayed()
        rule.onNodeWithTag("palico-skills-tab").performClick()
        rule.onNodeWithTag("palico-skills-browser").assertIsDisplayed()
        rule.onNodeWithTag("global-search").performTextInput("Boomerang Up")
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("palico-skill-big_boomerang").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("palico-skill-big_boomerang").performClick()
        rule.onNodeWithTag("palico-skill-unlock-big_boomerang", useUnmergedTree = true).assertTextContains("Nargacuga or Barioth or Duramboros", substring = true)
        rule.onNodeWithTag("global-search").performTextClearance()
        rule.onNodeWithTag("hunter-skills-tab").performClick()
        rule.onNodeWithTag("skills-browser").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w620dp-h540dp-land-xhdpi")
class PalicoSkillsThorUiTest : MainActivityUiTestBase() {
    @Test fun sectionsAndPalicoSearchAreReachableOnThor() {
        rule.onNodeWithTag("nav-search").performClick()
        rule.onNodeWithTag("field-guide-category-strip").performScrollToNode(hasTestTag("field-filter-skill"))
        rule.onNodeWithTag("field-filter-skill").performClick()
        rule.onNodeWithTag("skills-browser").assertIsDisplayed()
        rule.onNodeWithTag("palico-skills-tab").assertIsDisplayed().performClick()
        rule.onNodeWithTag("global-search").performTextInput("Boomerang Up")
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("palico-skill-big_boomerang").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("palico-skill-big_boomerang").assertIsDisplayed().performClick()
        rule.onNodeWithTag("palico-skill-unlock-big_boomerang", useUnmergedTree = true)
            .assertTextContains("Nargacuga", substring = true)
    }
}
