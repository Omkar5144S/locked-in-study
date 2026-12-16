package app.omkar.lockedin.nativeui.ui.store
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import app.omkar.lockedin.nativeui.ui.home.StudyPetPreview
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CoinVectorBadge
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.paletteForTheme
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyStoreSheet(
    economyState: EconomyState,
    onDismiss: () -> Unit,
    onOpenWardrobe: () -> Unit = {}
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
            // A null spendCoins leaves the ledger state untouched; only feedback changes here.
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
            // Header with Coin & XP balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Study Store",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${economyState.totalXp} Total XP • Pet Lv.${economyState.petLevel}",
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
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = "Coins",
                        tint = AmberStreak,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (economyState.isAdminUnlimited) "∞" else "${economyState.coins}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            feedback?.let { (ok, msg) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (ok) EmeraldDim.copy(alpha = 0.45f) else CrimsonAlert.copy(alpha = 0.18f))
                        .border(
                            1.dp,
                            if (ok) EmeraldFocus.copy(alpha = 0.6f) else CrimsonAlert.copy(alpha = 0.6f),
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .padding(horizontal = Dimens.space3, vertical = 8.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) EmeraldFocus else CrimsonAlert,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Active Pet XP & Treat Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(palette.elevated)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudyPetPreview(
                            petId = economyState.activePet,
                            petMood = economyState.petMood,
                            petLevel = economyState.petLevel,
                            equippedAccessories = economyState.equippedAccessories,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${economyState.effectivePetName} (Lv.${economyState.petLevel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("${economyState.petEvolutionTier.title} • ${economyState.petEvolutionTier.badgeLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Text(
                        text = economyState.petMood.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus
                    )
                }
                LinearProgressIndicator(
                    progress = { economyState.petLevelProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = palette.primaryBright,
                    trackColor = palette.surface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${economyState.petXp % 100}/100 XP to next level",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    OutlinedButton(
                        onClick = {
                            runPurchase("feed") { EconomyAndPetStore.feedOrCheerPet(context) }
                        },
                        enabled = pendingPurchase == null,
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null, // decorative
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.store_feed_pet, EconomyAndPetStore.PET_TREAT_PRICE), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // App Themes Section
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null, // decorative
                    tint = palette.primaryBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "App Themes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            AppThemeId.entries.forEach { themeId ->
                val unlocked = themeId in economyState.unlockedThemes
                val active = themeId == economyState.activeTheme
                val preview = paletteForTheme(themeId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (active) palette.primaryDim.copy(alpha = 0.35f) else palette.elevated)
                        .border(
                            1.dp,
                            if (active) palette.primaryBright else palette.border,
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .clickable(enabled = pendingPurchase == null) {
                            runPurchase("theme:${themeId.name}") {
                                EconomyAndPetStore.purchaseOrSelectTheme(context, themeId)
                            }
                        }
                        .padding(horizontal = Dimens.space3, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(preview.bg)
                                .border(2.dp, preview.primaryBright, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = themeId.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = themeId.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    when {
                        pendingPurchase == "theme:${themeId.name}" -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AmberStreak
                        )
                        active -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Active",
                            tint = EmeraldFocus
                        )
                        unlocked -> Text(
                            text = "Apply",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold
                        )
                        else -> CoinVectorBadge(
                            amountLabel = "${themeId.priceCoins}",
                            tint = AmberStreak,
                            textColor = AmberStreak,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // Study Pets Section
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Pets,
                    contentDescription = null, // decorative
                    tint = palette.primaryBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Study Companions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            StudyPetId.entries.forEach { petId ->
                val unlocked = petId in economyState.unlockedPets
                val active = petId == economyState.activePet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (active) palette.primaryDim.copy(alpha = 0.35f) else palette.elevated)
                        .border(
                            1.dp,
                            if (active) palette.primaryBright else palette.border,
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .clickable(enabled = pendingPurchase == null) {
                            runPurchase("pet:${petId.name}") {
                                EconomyAndPetStore.purchaseOrSelectPet(context, petId)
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
                                .size(48.dp)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(palette.surface.copy(alpha = 0.72f))
                                .border(
                                    1.dp,
                                    if (active) palette.primaryBright.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.6f),
                                    RoundedCornerShape(Dimens.radiusSm)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            StudyPetPreview(
                                petId = petId,
                                petMood = if (!unlocked) PetMood.IDLE else if (active) economyState.petMood else PetMood.IDLE,
                                petLevel = if (active) economyState.petLevel else 1,
                                isLocked = !unlocked,
                                modifier = Modifier
                                    .size(44.dp)
                                    .alpha(if (unlocked) 1f else 0.78f)
                            )
                            if (!unlocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked companion",
                                    tint = AmberStreak,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                        .size(12.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = petId.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = petId.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    when {
                        pendingPurchase == "pet:${petId.name}" -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = AmberStreak
                        )
                        active -> Text(
                            text = "Equipped",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldFocus,
                            fontWeight = FontWeight.Bold
                        )
                        unlocked -> Text(
                            text = "Equip",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold
                        )
                        else -> CoinVectorBadge(
                            amountLabel = "${petId.priceCoins}",
                            tint = AmberStreak,
                            textColor = AmberStreak,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // Wardrobe entry point: accessories live in their own sheet.
            OutlinedButton(
                onClick = onOpenWardrobe,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(Dimens.radiusSm),
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.border)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null, // decorative
                    tint = palette.primaryBright,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Wardrobe • ${economyState.equippedAccessories.size} equipped",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }

            // Streak Freeze Booster
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.elevated)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .padding(Dimens.space3),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null, // decorative
                        tint = palette.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Streak Freeze Shield",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Protects streak if you miss 1 day • Owned: ${economyState.streakFreezes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Button(
                    onClick = {
                        runPurchase("freeze") { EconomyAndPetStore.buyStreakFreeze(context) }
                    },
                    enabled = pendingPurchase == null,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    if (pendingPurchase == "freeze") {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TextPrimary
                        )
                    } else {
                        CoinVectorBadge(
                            amountLabel = "${EconomyAndPetStore.STREAK_FREEZE_PRICE}",
                            tint = AmberStreak,
                            textColor = TextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
