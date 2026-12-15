package app.omkar.lockedin.nativeui.ui.home
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.PetAccessory
import app.omkar.lockedin.nativeui.data.PetAccessoryCategory
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import kotlinx.coroutines.launch
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CoinVectorBadge
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

/**
 * Companion wardrobe. Six procedural accessories grouped by slot; each one unlocks with coins
 * (or is free once the pet reaches its level) and the equipped set is persisted by
 * [EconomyAndPetStore] so the look survives a relaunch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetWardrobeSheet(
    economyState: EconomyState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingPurchase by remember { mutableStateOf<String?>(null) }
    val purchaseScope = rememberCoroutineScope()
    val haptics = rememberLockedInHaptics()

    fun runPurchase(key: String, action: () -> Pair<Boolean, String>) {
        if (pendingPurchase != null) return
        pendingPurchase = key
        purchaseScope.launch {
            val result = action()
            feedback = if (result.first) {
                true to context.getString(R.string.store_purchase_unlocked)
            } else {
                false to context.getString(R.string.store_purchase_not_enough_coins)
            }
            if (result.first) haptics.confirm() else haptics.reject()
            pendingPurchase = null
        }
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Wardrobe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${economyState.activePet.displayName} • Lv.${economyState.petLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AmberDim.copy(alpha = 0.45f))
                        .border(1.dp, AmberStreak.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = Dimens.space3, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoinVectorBadge(
                        amountLabel = if (economyState.isAdminUnlimited) "∞" else "${economyState.coins}",
                        tint = AmberStreak,
                        textColor = AmberStreak,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(palette.elevated)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg)),
                contentAlignment = Alignment.Center
            ) {
                StudyPetPreview(
                    petId = economyState.activePet,
                    petMood = PetMood.IDLE,
                    petLevel = economyState.petLevel,
                    equippedAccessories = economyState.equippedAccessories,
                    modifier = Modifier.size(112.dp)
                )
            }

            feedback?.let { (ok, message) ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (ok) EmeraldFocus else AmberStreak
                )
            }

            PetAccessoryCategory.entries.forEach { category ->
                val items = PetAccessory.entries.filter { it.category == category }
                if (items.isEmpty()) return@forEach
                Text(
                    text = category.label(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary
                )
                items.forEach { accessory ->
                    val unlocked = accessory in economyState.unlockedAccessories
                    val equipped = accessory in economyState.equippedAccessories
                    val levelLocked = economyState.petLevel < accessory.minLevel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (equipped) palette.primaryDim.copy(alpha = 0.35f) else palette.elevated)
                            .border(
                                1.dp,
                                if (equipped) palette.primaryBright else palette.border,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .clickable(enabled = pendingPurchase == null) {
                                runPurchase("accessory:${accessory.name}") {
                                    EconomyAndPetStore.purchaseOrSelectAccessory(context, accessory)
                                }
                            }
                            .padding(horizontal = Dimens.space3, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(androidx.compose.ui.graphics.Color(accessory.accent)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!unlocked) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked accessory",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else if (equipped) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Equipped",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = accessory.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (levelLocked) {
                                        "Unlocks at Lv.${accessory.minLevel}"
                                    } else {
                                        accessory.category.label()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        if (pendingPurchase == "accessory:${accessory.name}") {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AmberStreak
                            )
                        } else if (!equipped && !levelLocked && !unlocked) {
                            CoinVectorBadge(
                                amountLabel = "${accessory.priceCoins}",
                                tint = AmberStreak,
                                textColor = AmberStreak,
                                style = MaterialTheme.typography.labelMedium
                            )
                        } else {
                            Text(
                                text = when {
                                    equipped -> "Equipped"
                                    levelLocked -> "Lv.${accessory.minLevel}"
                                    else -> "Equip"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    equipped -> EmeraldFocus
                                    levelLocked -> TextSecondary
                                    else -> palette.primaryBright
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun PetAccessoryCategory.label(): String = when (this) {
    PetAccessoryCategory.HAT -> "Hats"
    PetAccessoryCategory.GLASSES -> "Glasses"
    PetAccessoryCategory.SCARF -> "Scarves"
    PetAccessoryCategory.BOW -> "Bows"
    PetAccessoryCategory.COLLAR -> "Neckwear"
}
