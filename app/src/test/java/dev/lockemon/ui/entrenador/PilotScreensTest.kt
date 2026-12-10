package dev.lockemon.ui.entrenador

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import dev.lockemon.data.EconomyStatus
import dev.lockemon.data.MemberView
import dev.lockemon.data.RewardRecord
import dev.lockemon.data.ShopOffer
import dev.lockemon.data.ShopRotation
import dev.lockemon.data.RouletteResult
import dev.lockemon.data.RouletteSlot
import dev.lockemon.data.RouletteSpin
import dev.lockemon.data.RoomState
import dev.lockemon.data.RoomDto
import dev.lockemon.data.TrainerProfile
import dev.lockemon.ui.TestGameData
import dev.lockemon.ui.sala.RewardsScreen
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PilotScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun trainerCanPreviewAndSaveAppearance() {
        var saved: List<String>? = null
        val profile = TrainerProfile("Lucía", "girl", "grass", "", 160, 2, 0, 0, emptyMap(), emptyList(), false)
        compose.setContent {
            TrainerScreen(profile, TestGameData, editable = true, busy = false, failed = false, onRetry = {},
                onSave = { avatar, banner, title, done -> saved = listOf(avatar, banner, title); done() }, onClose = {})
        }
        compose.onNodeWithText("Dominguero · Nv. 3").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-edit-trainer").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("edit")
        compose.onNodeWithTag("option-banner").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-save-trainer").performClick()
        assertEquals(listOf("girl", "beach", "default"), saved)
    }

    @Test
    fun wheelRequestsTheEarnedTurnAndShowsServerPrize() {
        val turn = RouletteSpin("turn1", 1, listOf(RouletteSlot("nothing", 1)))
        var requested = ""
        compose.setContent {
            var result by remember { mutableStateOf<Pair<String, RouletteResult>?>(null) }
            val room = RoomState(RoomDto("r1", "Sala"), emptyList(), emptyList(), listOf(turn))
            RewardsScreen(room, TestGameData, busy = false, lastResult = result,
                onSpin = { id -> requested = id; result = id to RouletteResult("nothing", 0) },
                loadEconomy = { error("La ruleta no carga la economía") }, refresh = 0,
                economyResult = null, onClaim = { _, _, _ -> })
        }
        compose.onNodeWithTag("menu-spin").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("turn1", requested) }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("wheel")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Nada").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Nada").assertExists()
        compose.onNodeWithTag("menu-spin").assertDoesNotExist()
    }
    @Test
    fun shopShowsDailyDiscountAndConfirmsTheOfferId() {
        val offer = ShopOffer("2026-12-04-2", item = 2, regularPrice = 1200, price = 900, purchased = false)
        val status = EconomyStatus("2026-12-04", emptyList(), false, false, false, false,
            ShopRotation(43_200_000, listOf(offer)))
        val mine = MemberView("m1", "Lucía", "", true, 0, null, emptyList(), pokedollars = 2000)
        val room = RoomState(RoomDto("r1", "Sala"), listOf(mine), emptyList())
        var request: Pair<String, String>? = null
        compose.setContent {
            RewardsScreen(room, TestGameData, busy = false, lastResult = null, onSpin = {},
                loadEconomy = { status }, refresh = 0, economyResult = null,
                onClaim = { action, id, _ -> request = action to id })
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("reward-sections")
        compose.onNodeWithTag("shop").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("economy")
        compose.onNodeWithText("OFERTAS DEL DÍA").assertExists()
        compose.onNodeWithText("1200 ₽").assertExists()
        compose.onNodeWithText("900 ₽").assertExists()
        compose.onNodeWithTag("shop-offer-2").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(null, request) }
        compose.onNodeWithText("CONFIRMAR · 900 ₽").assertExists()
        compose.onNodeWithTag("shop-offer-2").performClick()
        compose.runOnIdle { assertEquals("shop_offer" to offer.id, request) }
    }

    @Test
    fun trainerPickGridsAndWrappedCopyWork() {
        var saved: List<String>? = null
        val profile = TrainerProfile("Lucía", "girl", "grass", "", 160, 2, 0, 0, emptyMap(), emptyList(), false)
        compose.setContent {
            TrainerScreen(profile, TestGameData, editable = true, busy = false, failed = false, onRetry = {},
                onSave = { avatar, banner, title, done -> saved = listOf(avatar, banner, title); done() }, onClose = {})
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-wrapped").performClick()
        compose.onNodeWithText("RESUMEN DEL AÑO ·", substring = true).assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-close-trainer").performClick()
        compose.onNodeWithTag("menu-edit-trainer").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("edit")
        compose.onNodeWithTag("banner-pick-night").performScrollTo().performClick()
        compose.onNodeWithTag("avatar-pick-oak").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("actions")
        compose.onNodeWithTag("menu-save-trainer").performClick()
        assertEquals(listOf("oak", "night", "default"), saved)
    }

    @Test
    fun rewardsTabsFitIn360dpRewardSourcesTranslateAndShopConfirmCanCancel() {
        val offer = ShopOffer("2026-12-04-2", item = 2, regularPrice = 1200, price = 900, purchased = false)
        val status = EconomyStatus("2026-12-04", emptyList(), false, false, false, false,
            ShopRotation(43_200_000, listOf(offer)))
        val mine = MemberView("m1", "Lucía", "", true, 0, null, emptyList(), pokedollars = 1000)
        val pending = listOf(
            RewardRecord("r-shop", buildJsonObject { put("op", "give_item"); put("item", 13); put("qty", 1) }, "shop"),
            RewardRecord("r-gacha", buildJsonObject { put("op", "give_egg"); put("species", 1) }, "gacha"),
        )
        val room = RoomState(RoomDto("r1", "Sala"), listOf(mine), emptyList(), pendingRewards = pending)
        var claims = 0
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                RewardsScreen(room, TestGameData, busy = false, lastResult = null, onSpin = {},
                    loadEconomy = { status }, refresh = 0, economyResult = null,
                    onClaim = { _, _, _ -> claims++ })
            }
        }
        val maxRight = 360f * compose.density.density + 0.5f
        for (tag in listOf("wheel", "shop", "objectives", "games")) {
            val bounds = compose.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("$tag exceeds 360dp: $bounds", bounds.right <= maxRight && bounds.left >= 0f)
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("edit-r-shop")
        compose.onNodeWithText("Tienda").assertExists()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("edit-r-gacha")
        compose.onNodeWithText("Gachapón").assertExists()

        compose.onNode(hasScrollToIndexAction()).performScrollToKey("reward-sections")
        compose.onNodeWithTag("shop").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("economy")
        compose.onNodeWithTag("shop-offer-2").performScrollTo().performClick()
        compose.onNodeWithTag("shop-offer-cancel-2").performClick()
        compose.onNodeWithText("COMPRAR · 900 ₽").assertExists()
        compose.onNodeWithTag("shop-potion").performScrollTo().performClick()
        compose.onNodeWithTag("shop-cancel-potion").performClick()
        compose.onNodeWithTag("shop-rare-candy").assertIsNotEnabled()
        assertEquals(0, claims)
    }

    @Test
    fun shopConfirmShowsPriceAndTitleSeparatelyAt360dp() {
        val status = EconomyStatus("2026-12-04", emptyList(), false, false, false, false, null)
        val mine = MemberView("m1", "Lucía", "", true, 0, null, emptyList(), pokedollars = 2000)
        val room = RoomState(RoomDto("r1", "Sala"), listOf(mine), emptyList())
        compose.setContent {
            Box(Modifier.width(360.dp)) {
                RewardsScreen(room, TestGameData, busy = false, lastResult = null, onSpin = {},
                    loadEconomy = { status }, refresh = 0, economyResult = null,
                    onClaim = { _, _, _ -> })
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("reward-sections")
        compose.onNodeWithTag("shop").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("economy")
        compose.onNodeWithTag("shop-rare-candy").performScrollTo().performClick()
        compose.onNodeWithText("CONFIRMAR · 1200 ₽").assertIsDisplayed()
        compose.onNodeWithText("Caramelo raro").assertIsDisplayed()
        compose.onNodeWithTag("shop-cancel-rare-candy").assertIsDisplayed()
    }
}
