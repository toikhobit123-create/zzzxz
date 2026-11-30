package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CardCatalog
import com.example.model.CardTemplate
import com.example.model.CardType
import com.example.model.DeckCardEntry
import com.example.model.ItemTemplate
import com.example.model.MapNode
import com.example.model.PowerTemplate
import com.example.model.RunState
import com.example.ui.components.CardTile
import com.example.ui.components.ChampionAvatarBadge
import com.example.ui.components.CurrencyPill
import com.example.ui.components.LorBrassButton
import com.example.ui.components.LorMetalTone
import com.example.ui.components.LorMetallicPanel
import com.example.ui.components.LorScreenBackdrop
import com.example.ui.components.LorSecondaryMetalButton
import com.example.ui.components.cardPortraitRes
import com.example.ui.components.isFullFrameCardArt
import com.example.ui.components.rarityColor
import com.example.ui.components.regionAccentColor
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentIce
import com.example.ui.theme.AccentSpellMana
import com.example.ui.theme.BgDeep
import com.example.ui.theme.BorderGoldMuted
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.GameRadius
import com.example.ui.theme.GameSpacing
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SemanticAttack
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticEpic
import com.example.ui.theme.SemanticHeal
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.statNumericStyle
import com.example.ui.theme.titleHeadingStyle
import com.example.ui.theme.uiBodyStyle
import com.example.viewmodel.CardRewardOffer
import com.example.viewmodel.NarrativeEventData
import com.example.viewmodel.RunRewardsSummary
import com.example.viewmodel.ShopCardOffer
import com.example.viewmodel.ShopItemOffer
import com.example.viewmodel.ShopPowerOffer

@Composable
fun CardDraftScreen(
    run: RunState,
    offers: List<CardRewardOffer>,
    onPick: (CardRewardOffer) -> Unit,
    onReroll: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onSkip)

    EncounterFrame(
        title = "Chọn bài tiếp viện",
        subtitle = if (offers.any { it.attachedItem != null }) {
            "Mỗi lá bài đều được trang bị sẵn 1 vật phẩm cộng dồn"
        } else {
            "Chọn 1 lá bài thêm vào bộ bài hành trình"
        },
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    offers.forEachIndexed { idx, offer ->
                        val item = offer.attachedItem
                        val baseCost = if (item?.overrideCostToOne == true) 1 else offer.card.cost
                        LandscapeCompactCardTile(
                            template = offer.card,
                            effectiveCost = maxOf(0, baseCost - (item?.costReduction ?: 0)),
                            bonusPower = item?.bonusPower ?: 0,
                            bonusHealth = item?.bonusHealth ?: 0,
                            attachedItems = listOfNotNull(item),
                            testTag = "draft_card_option_$idx",
                            onClick = { onPick(offer) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    itemsIndexed(offers) { idx, offer ->
                        val item = offer.attachedItem
                        val baseCost = if (item?.overrideCostToOne == true) 1 else offer.card.cost
                        CardTile(
                            template = offer.card,
                            effectiveCost = maxOf(0, baseCost - (item?.costReduction ?: 0)),
                            bonusPower = item?.bonusPower ?: 0,
                            bonusHealth = item?.bonusHealth ?: 0,
                            attachedItems = listOfNotNull(item),
                            testTag = "draft_card_option_$idx",
                            onClick = { onPick(offer) }
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(GameSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LorSecondaryMetalButton(
                text = "Đổi lại (${run.rerollsRemaining})",
                onClick = onReroll,
                enabled = run.rerollsRemaining > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("reroll_card_draft_button"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Casino,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            TextButton(
                onClick = onSkip,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Bỏ qua",
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun PowerDraftScreen(
    run: RunState,
    powers: List<PowerTemplate>,
    onPick: (PowerTemplate) -> Unit,
    onReroll: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { /* Must choose a Power to proceed on Power Shrine */ }

    EncounterFrame(
        title = "Đền sức mạnh",
        subtitle = "Chọn 1 sức mạnh nội tại cho phần còn lại của hành trình",
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    powers.forEach { power ->
                        val accent = rarityColor(power.rarity)
                        LorMetallicPanel(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("draft_power_${power.id}"),
                            tone = LorMetalTone.CUSTOM,
                            customBorderColor = accent,
                            cornerRadius = GameRadius.card,
                            borderWidth = 1.5.dp,
                            onClick = { onPick(power) },
                            contentPadding = PaddingValues(GameSpacing.md)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(SurfaceElevated)
                                            .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Bolt,
                                            contentDescription = power.name,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = power.rarity.displayName,
                                        fontFamily = PlusJakartaSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = accent
                                    )
                                }
                                Text(
                                    text = power.name,
                                    style = titleHeadingStyle(15.sp, accent)
                                )
                                Text(
                                    text = power.description,
                                    style = uiBodyStyle(12.5.sp, TextPrimary)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    items(powers, key = { it.id }) { power ->
                        val accent = rarityColor(power.rarity)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("draft_power_${power.id}")
                                .clickable { onPick(power) },
                            shape = RoundedCornerShape(GameRadius.card),
                            color = SurfaceBase,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(GameSpacing.lg),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = power.name,
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                                ) {
                                    Text(
                                        text = "${power.name} (${power.rarity.displayName})",
                                        style = titleHeadingStyle(15.sp, accent)
                                    )
                                    Text(
                                        text = power.description,
                                        style = uiBodyStyle(12.5.sp, TextPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(GameSpacing.sm))
        LorSecondaryMetalButton(
            text = "Đổi lại sức mạnh (${run.rerollsRemaining})",
            onClick = onReroll,
            enabled = run.rerollsRemaining > 0,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reroll_power_draft_button"),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Casino,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}

@Composable
fun ShopScreen(
    run: RunState,
    shopCards: List<ShopCardOffer>,
    shopItems: List<ShopItemOffer>,
    shopPower: ShopPowerOffer?,
    pendingShopItemIndex: Int?,
    onBuyCard: (Int) -> Unit,
    onSelectItem: (Int?) -> Unit,
    onAttachItemToCard: (String) -> Unit,
    onBuyPower: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onLeave)

    EncounterFrame(
        title = "Thương nhân nhạc công",
        subtitle = if (shopItems.isEmpty()) "Dùng vàng mua bài & sức mạnh" else "Dùng vàng mua bài, vật phẩm cộng dồn & sức mạnh",
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    // Left Pane: Power + Items + Leave button
                    Column(
                        modifier = Modifier
                            .weight(0.39f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                    ) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                        ) {
                            shopPower?.let { powOffer ->
                                item {
                                    Text(
                                        text = "Sức mạnh nổi bật",
                                        style = titleHeadingStyle(12.sp, SemanticEpic)
                                    )
                                    Spacer(modifier = Modifier.height(GameSpacing.xs))
                                    ShopOfferRowCard(
                                        title = powOffer.power.name,
                                        description = powOffer.power.description,
                                        borderColor = rarityColor(powOffer.power.rarity),
                                        buttonText = if (powOffer.purchased) "Đã sở hữu" else "${powOffer.goldCost}V",
                                        enabled = !powOffer.purchased && run.gold >= powOffer.goldCost,
                                        isCyan = false,
                                        testTag = "buy_shop_power_button",
                                        onClick = onBuyPower
                                    )
                                }
                            }

                            if (shopItems.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Vật phẩm cộng dồn",
                                        style = titleHeadingStyle(12.sp, AccentIce)
                                    )
                                }
                                itemsIndexed(shopItems) { idx, itemOffer ->
                                    ShopOfferRowCard(
                                        title = itemOffer.item.name,
                                        description = itemOffer.item.description,
                                        borderColor = rarityColor(itemOffer.item.rarity),
                                        buttonText = if (itemOffer.purchased) "Đã mua" else "${itemOffer.goldCost}V",
                                        enabled = !itemOffer.purchased && run.gold >= itemOffer.goldCost,
                                        isCyan = true,
                                        testTag = "buy_shop_item_$idx",
                                        onClick = { onSelectItem(idx) }
                                    )
                                }
                            }
                        }

                        LorSecondaryMetalButton(
                            text = "Tiếp tục hành trình",
                            onClick = onLeave,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leave_shop_button")
                        )
                    }

                    // Right Pane: 3 Shop Cards side-by-side
                    Column(
                        modifier = Modifier
                            .weight(0.61f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                    ) {
                        Text(
                            text = "Bài đang bán",
                            style = titleHeadingStyle(12.5.sp, AccentGold)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                        ) {
                            shopCards.forEachIndexed { idx, cardOffer ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                                ) {
                                    val cardItem = cardOffer.attachedItem
                                    val baseCost = if (cardItem?.overrideCostToOne == true) 1 else cardOffer.card.cost
                                    LandscapeCompactCardTile(
                                        template = cardOffer.card,
                                        effectiveCost = maxOf(0, baseCost - (cardItem?.costReduction ?: 0)),
                                        bonusPower = cardItem?.bonusPower ?: 0,
                                        bonusHealth = cardItem?.bonusHealth ?: 0,
                                        attachedItems = listOfNotNull(cardItem),
                                        playable = !cardOffer.purchased && run.gold >= cardOffer.goldCost,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    )
                                    LorBrassButton(
                                        text = if (cardOffer.purchased) "Đã mua" else "${cardOffer.goldCost} Vàng",
                                        onClick = { onBuyCard(idx) },
                                        enabled = !cardOffer.purchased && run.gold >= cardOffer.goldCost,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("buy_shop_card_$idx"),
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.ShoppingBag,
                                                contentDescription = null,
                                                tint = BgDeep,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                    ) {
                        shopPower?.let { powOffer ->
                            item {
                                Text(
                                    text = "Sức mạnh nổi bật",
                                    style = titleHeadingStyle(13.sp, SemanticEpic)
                                )
                                Spacer(modifier = Modifier.height(GameSpacing.xs))
                                ShopOfferRowCard(
                                    title = powOffer.power.name,
                                    description = powOffer.power.description,
                                    borderColor = rarityColor(powOffer.power.rarity),
                                    buttonText = if (powOffer.purchased) "Đã sở hữu" else "${powOffer.goldCost} Vàng",
                                    enabled = !powOffer.purchased && run.gold >= powOffer.goldCost,
                                    isCyan = false,
                                    testTag = "buy_shop_power_button",
                                    onClick = onBuyPower
                                )
                            }
                        }

                        if (shopItems.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Vật phẩm cộng dồn (gắn vào bộ bài)",
                                    style = titleHeadingStyle(13.sp, AccentIce)
                                )
                            }
                            itemsIndexed(shopItems) { idx, itemOffer ->
                                ShopOfferRowCard(
                                    title = itemOffer.item.name,
                                    description = itemOffer.item.description,
                                    borderColor = rarityColor(itemOffer.item.rarity),
                                    buttonText = if (itemOffer.purchased) "Đã mua" else "${itemOffer.goldCost} Vàng",
                                    enabled = !itemOffer.purchased && run.gold >= itemOffer.goldCost,
                                    isCyan = true,
                                    testTag = "buy_shop_item_$idx",
                                    onClick = { onSelectItem(idx) }
                                )
                            }
                        }

                        item {
                            Text(
                                text = "Bài đang bán",
                                style = titleHeadingStyle(13.sp, AccentGold)
                            )
                            Spacer(modifier = Modifier.height(GameSpacing.sm))
                            Column(verticalArrangement = Arrangement.spacedBy(GameSpacing.md)) {
                                shopCards.forEachIndexed { idx, cardOffer ->
                                    Column(verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)) {
                                        CardTile(
                                            template = cardOffer.card,
                                            attachedItems = listOfNotNull(cardOffer.attachedItem),
                                            playable = !cardOffer.purchased && run.gold >= cardOffer.goldCost
                                        )
                                        LorBrassButton(
                                            text = if (cardOffer.purchased) "Đã mua" else "Mua bài (${cardOffer.goldCost} Vàng)",
                                            onClick = { onBuyCard(idx) },
                                            enabled = !cardOffer.purchased && run.gold >= cardOffer.goldCost,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("buy_shop_card_$idx"),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.ShoppingBag,
                                                    contentDescription = null,
                                                    tint = BgDeep,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(GameSpacing.sm))
                    LorSecondaryMetalButton(
                        text = "Tiếp tục hành trình",
                        onClick = onLeave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leave_shop_button")
                    )
                }
            }
        }
    }

    if (pendingShopItemIndex != null) {
        val selectedShopItem = shopItems.getOrNull(pendingShopItemIndex)?.item
        val eligibleDeck = if (selectedShopItem != null) {
            filterCompatibleDeckEntries(run.runDeck, selectedShopItem)
        } else {
            run.runDeck
        }
        DeckCardTargetDialog(
            title = "Gắn vật phẩm vào bài",
            deck = eligibleDeck,
            onSelectCard = onAttachItemToCard,
            onDismiss = { onSelectItem(null) }
        )
    }
}

@Composable
private fun ShopOfferRowCard(
    title: String,
    description: String,
    borderColor: Color,
    buttonText: String,
    enabled: Boolean,
    isCyan: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GameRadius.card),
        color = SurfaceBase,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = GameSpacing.sm, vertical = GameSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = if (isCyan) TextPrimary else AccentGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = uiBodyStyle(11.sp, TextSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LorBrassButton(
                text = buttonText,
                onClick = onClick,
                enabled = enabled,
                isCyanVariant = isCyan,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .widthIn(min = 84.dp)
                    .testTag(testTag)
            )
        }
    }
}

@Composable
fun HealerScreen(
    run: RunState,
    activeNode: MapNode? = null,
    onHeal: () -> Unit,
    onCutCard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { /* Choose Heal or Cut Card */ }
    var showCutDialog by remember { mutableStateOf(false) }

    val healTitle = when {
        activeNode?.isFullHeal == true -> "Hồi đầy 100% máu Nhà Chính"
        (activeNode?.healAmount ?: 0) > 0 -> "Hồi +${activeNode!!.healAmount} máu Nhà Chính"
        else -> "Hồi 40% máu Nhà Chính"
    }
    val healSubtitle = when {
        activeNode?.isFullHeal == true ->
            "Hồi phục toàn bộ về ${run.maxNexusHp}/${run.maxNexusHp} Máu (Hiện tại: ${run.currentNexusHp}/${run.maxNexusHp})"
        (activeNode?.healAmount ?: 0) > 0 ->
            "Hồi +${activeNode!!.healAmount} Máu (Hiện tại: ${run.currentNexusHp}/${run.maxNexusHp})"
        else ->
            "Hồi tối đa +${maxOf(6, (run.maxNexusHp * 0.4f).toInt())} Máu (Hiện tại: ${run.currentNexusHp}/${run.maxNexusHp})"
    }

    EncounterFrame(
        title = activeNode?.title?.takeIf { it.isNotBlank() } ?: "Thánh đường trị liệu",
        subtitle = "Hồi máu Nhà Chính hoặc loại bỏ 1 lá bài yếu khỏi bộ bài",
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HealerOptionCard(
                        icon = Icons.Outlined.FavoriteBorder,
                        iconDesc = "Hồi máu",
                        accent = SemanticHeal,
                        title = healTitle,
                        subtitle = healSubtitle,
                        hpProgress = (run.currentNexusHp.toFloat() / run.maxNexusHp.coerceAtLeast(1)).coerceIn(0f, 1f),
                        testTag = "healer_restore_button",
                        onClick = onHeal,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(0.82f)
                    )
                    HealerOptionCard(
                        icon = Icons.Outlined.ContentCut,
                        iconDesc = "Loại bỏ bài",
                        accent = SemanticDanger,
                        title = "Cắt 1 lá khỏi bộ bài",
                        subtitle = "Tăng độ ổn định khi rút bài bằng cách bỏ 1 bản sao yếu khỏi bộ bài (${run.runDeck.sumOf { it.copies }} lá).",
                        testTag = "healer_cut_button",
                        onClick = { showCutDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(0.82f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    HealerOptionCard(
                        icon = Icons.Outlined.FavoriteBorder,
                        iconDesc = "Hồi máu",
                        accent = SemanticHeal,
                        title = healTitle,
                        subtitle = healSubtitle,
                        hpProgress = (run.currentNexusHp.toFloat() / run.maxNexusHp.coerceAtLeast(1)).coerceIn(0f, 1f),
                        testTag = "healer_restore_button",
                        onClick = onHeal,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HealerOptionCard(
                        icon = Icons.Outlined.ContentCut,
                        iconDesc = "Loại bỏ bài",
                        accent = SemanticDanger,
                        title = "Cắt 1 lá khỏi bộ bài",
                        subtitle = "Tăng độ ổn định khi rút bài bằng cách bỏ 1 bản sao.",
                        testTag = "healer_cut_button",
                        onClick = { showCutDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showCutDialog) {
        DeckCardTargetDialog(
            title = "Chọn lá bài để loại bỏ",
            deck = run.runDeck,
            onSelectCard = {
                showCutDialog = false
                onCutCard(it)
            },
            onDismiss = { showCutDialog = false }
        )
    }
}

@Composable
private fun HealerOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconDesc: String,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hpProgress: Float? = null
) {
    LorMetallicPanel(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        tone = LorMetalTone.CUSTOM,
        customBorderColor = accent,
        cornerRadius = GameRadius.card,
        borderWidth = 1.5.dp,
        onClick = onClick,
        contentPadding = PaddingValues(GameSpacing.lg)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = iconDesc,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = title,
                    style = titleHeadingStyle(15.5.sp, accent)
                )
            }
            Spacer(modifier = Modifier.height(GameSpacing.sm))
            Text(
                text = subtitle,
                style = uiBodyStyle(12.5.sp, TextSecondary)
            )
            if (hpProgress != null) {
                Spacer(modifier = Modifier.height(GameSpacing.md))
                LinearProgressIndicator(
                    progress = { hpProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(GameRadius.badge)),
                    color = SemanticHeal,
                    trackColor = SurfaceElevated
                )
            }
        }
    }
}

@Composable
fun ReinforcementScreen(
    run: RunState,
    packages: List<CardCatalog.ReinforcementPackage>,
    onPick: (CardCatalog.ReinforcementPackage) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { packages.firstOrNull()?.let(onPick) }

    EncounterFrame(
        title = "Tướng hỗ trợ tiếp viện",
        subtitle = "Chiêu mộ 1 gói Tướng phụ vào bộ bài của bạn",
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    packages.forEach { pkg ->
                        ReinforcementCard(
                            pkg = pkg,
                            onClick = { onPick(pkg) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    items(packages, key = { it.championId }) { pkg ->
                        ReinforcementCard(
                            pkg = pkg,
                            onClick = { onPick(pkg) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReinforcementCard(
    pkg: CardCatalog.ReinforcementPackage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val champ = CardCatalog.findChampionOrNull(pkg.championId)
    val accent = champ?.let { regionAccentColor(it.region) } ?: AccentIce

    LorMetallicPanel(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("reinf_pkg_${pkg.championId}"),
        tone = LorMetalTone.CUSTOM,
        customBorderColor = accent,
        cornerRadius = GameRadius.card,
        borderWidth = 1.dp,
        onClick = onClick,
        contentPadding = PaddingValues(GameSpacing.md)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
            ) {
                if (champ != null) {
                    ChampionAvatarBadge(
                        championId = champ.id,
                        name = champ.name,
                        region = champ.region,
                        size = 38.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.GroupAdd,
                        contentDescription = null,
                        tint = AccentIce,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = pkg.title,
                        style = titleHeadingStyle(14.5.sp, AccentGold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pkg.subtitle,
                        style = uiBodyStyle(11.sp, TextSecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = BorderSubtle)
            Column(verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)) {
                pkg.cardIds.distinct().forEach { cardId ->
                    val card = CardCatalog.getCard(cardId)
                    val count = pkg.cardIds.count { it == cardId }
                    Surface(
                        shape = RoundedCornerShape(GameRadius.badge),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = GameSpacing.sm, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${count}x ${card.name}",
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (card.isChampion) AccentGold else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${card.cost} NL",
                                style = statNumericStyle(10.sp, AccentIce)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemChestScreen(
    run: RunState,
    item: ItemTemplate?,
    championItemOptions: List<ItemTemplate> = emptyList(),
    onAttachToCard: (String) -> Unit,
    onPickChampionItem: (String) -> Unit = {},
    onSkipEmptyChest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (championItemOptions.isNotEmpty()) {
        BackHandler { championItemOptions.firstOrNull()?.let { onPickChampionItem(it.id) } }

        val champCardName = CardCatalog.findChampionOrNull(run.championId)?.cardId
            ?.let { CardCatalog.findCardOrNull(it)?.name }
            ?: run.runDeck.firstOrNull { CardCatalog.findCardOrNull(it.cardId)?.isChampion == true }
                ?.let { CardCatalog.findCardOrNull(it.cardId)?.name }
            ?: "Anh Hùng"

        EncounterFrame(
            title = "Rương Vật Phẩm Anh Hùng",
            subtitle = "Chọn 1 vật phẩm để gắn trực tiếp vào $champCardName",
            run = run,
            modifier = modifier
        ) {
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                if (maxWidth >= 560.dp) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                    ) {
                        championItemOptions.forEach { opt ->
                            ChampionChestItemCard(
                                opt = opt,
                                targetName = champCardName,
                                onClick = { onPickChampionItem(opt.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                    ) {
                        items(championItemOptions, key = { it.id }) { opt ->
                            ChampionChestItemCard(
                                opt = opt,
                                targetName = champCardName,
                                onClick = { onPickChampionItem(opt.id) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (item == null) {
        BackHandler(onBack = onSkipEmptyChest)

        EncounterFrame(
            title = "Rương vật phẩm",
            subtitle = "Vật phẩm nhận trong bản đồ đã được xóa để thay bộ mới",
            run = run,
            modifier = modifier
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                LorMetallicPanel(
                    modifier = Modifier.widthIn(max = 460.dp),
                    tone = LorMetalTone.CUSTOM,
                    customBorderColor = AccentGold,
                    cornerRadius = GameRadius.card,
                    borderWidth = 1.5.dp,
                    contentPadding = PaddingValues(GameSpacing.lg)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "Rương trống",
                            tint = AccentGold,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Kho vật phẩm hiện đang trống",
                            style = titleHeadingStyle(16.sp, AccentGold)
                        )
                        Text(
                            text = "Toàn bộ vật phẩm nhận được trong map đã được xóa để sẵn sàng thêm bộ vật phẩm mới.",
                            style = uiBodyStyle(12.5.sp, TextPrimary)
                        )
                        LorBrassButton(
                            text = "Tiếp tục hành trình",
                            onClick = onSkipEmptyChest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skip_empty_chest_button")
                        )
                    }
                }
            }
        }
        return
    }

    val eligibleDeck = remember(run.runDeck, item) {
        filterCompatibleDeckEntries(run.runDeck, item)
    }

    BackHandler { eligibleDeck.firstOrNull()?.let { onAttachToCard(it.cardId) } }

    EncounterFrame(
        title = "Kho vật phẩm",
        subtitle = "Chọn 1 lá bài trong bộ bài để gắn vĩnh viễn vật phẩm này",
        run = run,
        modifier = modifier
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    // Left Pane: Offered Item Showcase
                    val rarityTint = rarityColor(item.rarity)
                    LorMetallicPanel(
                        modifier = Modifier
                            .weight(0.32f)
                            .fillMaxHeight(),
                        tone = LorMetalTone.CUSTOM,
                        customBorderColor = rarityTint,
                        cornerRadius = GameRadius.card,
                        borderWidth = 1.5.dp,
                        contentPadding = PaddingValues(GameSpacing.md)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceElevated)
                                    .border(1.dp, rarityTint.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = item.name,
                                    tint = rarityTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = item.rarity.displayName,
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = rarityTint
                            )
                            Text(
                                text = item.name,
                                style = titleHeadingStyle(15.sp, AccentGold)
                            )
                            Text(
                                text = item.description,
                                style = uiBodyStyle(12.sp, TextPrimary)
                            )
                            Text(
                                text = "Chạm vào lá bài bên phải để gắn trang bị.",
                                style = uiBodyStyle(11.sp, TextSecondary)
                            )
                        }
                    }

                    // Right Pane: 2-Column Grid of Deck Card Targets
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .weight(0.68f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                    ) {
                        items(eligibleDeck, key = { it.cardId }) { entry ->
                            DeckTargetGridRow(
                                entry = entry,
                                testTag = "chest_target_${entry.cardId}",
                                onClick = { onAttachToCard(entry.cardId) }
                            )
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(GameRadius.card),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, rarityColor(item.rarity).copy(alpha = 0.7f)),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(GameSpacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = item.name,
                                tint = rarityColor(item.rarity),
                                modifier = Modifier.size(26.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)) {
                                Text(
                                    text = "${item.name} (${item.rarity.displayName})",
                                    style = titleHeadingStyle(15.sp, AccentGold)
                                )
                                Text(
                                    text = item.description,
                                    style = uiBodyStyle(12.5.sp, TextPrimary)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(GameSpacing.md))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                    ) {
                        items(eligibleDeck, key = { it.cardId }) { entry ->
                            val card = CardCatalog.getCard(entry.cardId)
                            val items = entry.attachedItemIds.map { CardCatalog.getItem(it) }
                            val baseCost = if (items.any { it.overrideCostToOne }) 1 else card.cost
                            CardTile(
                                template = card,
                                effectiveCost = maxOf(0, baseCost - items.sumOf { it.costReduction }),
                                bonusPower = items.sumOf { it.bonusPower },
                                bonusHealth = items.sumOf { it.bonusHealth },
                                attachedItems = items,
                                testTag = "chest_target_${entry.cardId}",
                                onClick = { onAttachToCard(entry.cardId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChampionChestItemCard(
    opt: ItemTemplate,
    targetName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = rarityColor(opt.rarity)
    LorMetallicPanel(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("champ_chest_item_${opt.id}"),
        tone = LorMetalTone.CUSTOM,
        customBorderColor = accent,
        cornerRadius = GameRadius.card,
        borderWidth = 1.5.dp,
        onClick = onClick,
        contentPadding = PaddingValues(GameSpacing.md)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = opt.name,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = opt.rarity.displayName,
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = accent
                )
            }
            Text(
                text = opt.name,
                style = titleHeadingStyle(15.sp, accent)
            )
            Text(
                text = opt.description,
                style = uiBodyStyle(12.5.sp, TextPrimary)
            )
            Text(
                text = "Gắn trực tiếp vào $targetName",
                style = uiBodyStyle(11.sp, TextSecondary)
            )
        }
    }
}

@Composable
fun NarrativeEventScreen(
    run: RunState,
    event: NarrativeEventData,
    onChooseOption: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { /* Mandatory encounter choice: player must explicitly select an option */ }

    EncounterFrame(
        title = event.title,
        subtitle = "Sự kiện hành trình • Chọn 1 hướng giải quyết",
        run = run,
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(GameRadius.card),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, BorderSubtle)
        ) {
            Text(
                text = event.flavor,
                style = uiBodyStyle(12.5.sp, TextPrimary),
                modifier = Modifier.padding(horizontal = GameSpacing.md, vertical = GameSpacing.sm)
            )
        }
        Spacer(modifier = Modifier.height(GameSpacing.sm))
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    event.options.forEach { opt ->
                        LorMetallicPanel(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .minimumInteractiveComponentSize()
                                .testTag("event_opt_${opt.id}"),
                            tone = LorMetalTone.GOLD,
                            cornerRadius = GameRadius.card,
                            borderWidth = 1.dp,
                            onClick = { onChooseOption(opt.id) },
                            contentPadding = PaddingValues(GameSpacing.md)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(opt.title, style = titleHeadingStyle(15.sp, AccentGold))
                                Spacer(modifier = Modifier.height(GameSpacing.xs))
                                Text(opt.description, style = uiBodyStyle(12.5.sp, TextPrimary))
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                ) {
                    event.options.forEach { opt ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("event_opt_${opt.id}")
                                .clickable { onChooseOption(opt.id) },
                            shape = RoundedCornerShape(GameRadius.card),
                            color = SurfaceBase,
                            border = BorderStroke(1.dp, BorderGoldMuted),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(GameSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                            ) {
                                Text(opt.title, style = titleHeadingStyle(15.sp, AccentGold))
                                Text(opt.description, style = uiBodyStyle(12.5.sp, TextPrimary))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RunSummaryScreen(
    summary: RunRewardsSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDone)

    LorScreenBackdrop(modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(GameSpacing.md),
            contentAlignment = Alignment.Center
        ) {
            if (maxWidth >= 560.dp) {
                LorMetallicPanel(
                    modifier = Modifier
                        .widthIn(max = 780.dp)
                        .fillMaxWidth(),
                    tone = if (summary.isVictory) LorMetalTone.GOLD else LorMetalTone.CUSTOM,
                    customBorderColor = SemanticDanger,
                    cornerRadius = GameRadius.panel,
                    borderWidth = 1.dp,
                    contentPadding = PaddingValues(GameSpacing.lg)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GameSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(0.45f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = "Hoàn thành hành trình",
                                tint = if (summary.isVictory) AccentGold else SemanticDanger,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (summary.isVictory) "Chinh phục thành công" else "Kết thúc hành trình",
                                style = titleHeadingStyle(18.sp, if (summary.isVictory) AccentGold else SemanticDanger)
                            )
                            Text(
                                text = "${summary.championName} • ${summary.adventureName}",
                                style = uiBodyStyle(13.sp, TextPrimary)
                            )
                            Spacer(modifier = Modifier.height(GameSpacing.xs))
                            LorBrassButton(
                                text = "Quay về sảnh",
                                onClick = onDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_summary_done_button")
                            )
                        }

                        Surface(
                            modifier = Modifier.weight(0.55f),
                            shape = RoundedCornerShape(GameRadius.card),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, BorderSubtle),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(GameSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                            ) {
                                Text(
                                    text = "Tổng kết phần thưởng",
                                    style = titleHeadingStyle(13.sp, AccentGold)
                                )
                                HorizontalDivider(thickness = 1.dp, color = BorderSubtle)
                                SummaryRow("Trận thắng", "${summary.battlesWon}")
                                SummaryRow("XP tướng nhận được", "+${summary.xpGained} XP")
                                if (summary.leveledUpTo != null) {
                                    SummaryRow("Tăng cấp tướng", "Cấp ${summary.leveledUpTo}")
                                }
                                SummaryRow("Mảnh tướng", "+${summary.fragmentsGained}")
                                SummaryRow("Mảnh vạn năng", "+${summary.wildFragmentsGained}")
                                SummaryRow("Điểm Huyền thoại", "+${summary.legendPointsGained}")
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    LorMetallicPanel(
                        modifier = Modifier
                            .widthIn(max = 580.dp)
                            .fillMaxWidth(),
                        tone = if (summary.isVictory) LorMetalTone.GOLD else LorMetalTone.CUSTOM,
                        customBorderColor = SemanticDanger,
                        cornerRadius = GameRadius.panel,
                        borderWidth = 1.dp,
                        contentPadding = PaddingValues(GameSpacing.lg)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(GameSpacing.md)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = "Hoàn thành hành trình",
                                tint = if (summary.isVictory) AccentGold else SemanticDanger,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = if (summary.isVictory) "Chinh phục thành công" else "Kết thúc hành trình",
                                style = titleHeadingStyle(20.sp, if (summary.isVictory) AccentGold else SemanticDanger)
                            )
                            Text(
                                text = "${summary.championName} • ${summary.adventureName}",
                                style = uiBodyStyle(14.sp, TextPrimary)
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(GameRadius.card),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderSubtle),
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(GameSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                                ) {
                                    SummaryRow("Trận thắng", "${summary.battlesWon}")
                                    SummaryRow("XP tướng nhận được", "+${summary.xpGained} XP")
                                    if (summary.leveledUpTo != null) {
                                        SummaryRow("Tăng cấp tướng", "Cấp ${summary.leveledUpTo}")
                                    }
                                    SummaryRow("Mảnh tướng", "+${summary.fragmentsGained}")
                                    SummaryRow("Mảnh vạn năng", "+${summary.wildFragmentsGained}")
                                    SummaryRow("Điểm Huyền thoại", "+${summary.legendPointsGained}")
                                }
                            }

                            LorBrassButton(
                                text = "Quay về sảnh",
                                onClick = onDone,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_summary_done_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = uiBodyStyle(12.5.sp, TextSecondary))
        Text(value, style = statNumericStyle(12.5.sp, AccentIce))
    }
}

@Composable
private fun EncounterFrame(
    title: String,
    subtitle: String,
    run: RunState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    LorScreenBackdrop(modifier = modifier) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1080.dp)
                    .padding(horizontal = GameSpacing.md, vertical = GameSpacing.sm)
            ) {
                LorMetallicPanel(
                    modifier = Modifier.fillMaxWidth(),
                    tone = LorMetalTone.GOLD,
                    cornerRadius = GameRadius.card,
                    borderWidth = 1.dp,
                    contentPadding = PaddingValues(horizontal = GameSpacing.md, vertical = GameSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = title,
                                style = titleHeadingStyle(15.sp, AccentGold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = uiBodyStyle(11.sp, TextSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(GameSpacing.sm))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(GameSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CurrencyPill(
                                icon = Icons.Outlined.FavoriteBorder,
                                label = "${run.currentNexusHp}/${run.maxNexusHp}",
                                tint = SemanticDanger
                            )
                            CurrencyPill(
                                icon = Icons.Outlined.MonetizationOn,
                                label = "${run.gold} Vàng",
                                tint = AccentGold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GameSpacing.sm))
                content()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapeCompactCardTile(
    template: CardTemplate,
    effectiveCost: Int = template.cost,
    bonusPower: Int = 0,
    bonusHealth: Int = 0,
    attachedItems: List<ItemTemplate> = emptyList(),
    playable: Boolean = true,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val artRes = cardPortraitRes(template.id)
    val regionColor = regionAccentColor(template.region)
    val hasUnitStats = template.type == CardType.UNIT ||
        template.type == CardType.CHAMPION ||
        template.type == CardType.EQUIPMENT

    Surface(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(
                if (onClick != null) Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClick)
                else Modifier
            ),
        shape = RoundedCornerShape(GameRadius.card),
        color = if (playable) SurfaceBase else BgDeep,
        border = BorderStroke(
            width = if (template.isChampion) 1.5.dp else 1.dp,
            color = if (template.isChampion) AccentGold else BorderSubtle
        ),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(GameSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(GameSpacing.xs)
        ) {
            // Header: Mana + Name + Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GameSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .border(1.dp, AccentIce, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$effectiveCost",
                        style = statNumericStyle(11.5.sp, TextPrimary)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.name,
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (template.isChampion) AccentGold else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${template.region.displayName} • ${template.type.displayName}",
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = 9.5.sp,
                        color = regionColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasUnitStats) {
                    Surface(
                        shape = RoundedCornerShape(GameRadius.badge),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderGoldMuted)
                    ) {
                        val basePow = if (attachedItems.any { it.setStatsToOneOne }) 1 else template.basePower
                        val baseHp = if (attachedItems.any { it.setStatsToOneOne }) 1 else template.baseHealth
                        Text(
                            text = "${basePow + bonusPower}|${baseHp + bonusHealth}",
                            style = statNumericStyle(11.sp, SemanticAttack),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Compact Art Strip
            if (artRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clip(RoundedCornerShape(GameRadius.control))
                        .background(BgDeep)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(GameRadius.control)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = artRes),
                        contentDescription = template.name,
                        contentScale = if (isFullFrameCardArt(template.id)) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Keywords & Description
            val allKeywords = (template.keywords + attachedItems.flatMap { it.allGrantedKeywords }).toList()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(GameRadius.control))
                    .background(BgDeep)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(GameRadius.control))
                    .padding(horizontal = GameSpacing.sm, vertical = GameSpacing.xs)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (allKeywords.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(GameSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        allKeywords.take(3).forEach { kw ->
                            Text(
                                text = kw.displayName,
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentIce
                            )
                        }
                    }
                }
                if (template.description.isNotBlank()) {
                    Text(
                        text = template.description,
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = TextPrimary
                    )
                }
            }

            // Attached Item Strip
            if (attachedItems.isNotEmpty()) {
                val firstItem = attachedItems.first()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(GameRadius.badge),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, AccentSpellMana.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = GameSpacing.xs, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Vật phẩm",
                            tint = AccentSpellMana,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${firstItem.name}: ${firstItem.description}",
                            fontFamily = InterFontFamily,
                            fontSize = 9.5.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckTargetGridRow(
    entry: DeckCardEntry,
    testTag: String,
    onClick: () -> Unit
) {
    val card = CardCatalog.getCard(entry.cardId)
    val items = entry.attachedItemIds.map { CardCatalog.getItem(it) }
    val baseCost = if (items.any { it.overrideCostToOne }) 1 else card.cost
    val basePow = if (items.any { it.setStatsToOneOne }) 1 else card.basePower
    val baseHp = if (items.any { it.setStatsToOneOne }) 1 else card.baseHealth
    val effCost = maxOf(0, baseCost - items.sumOf { it.costReduction })
    val effPow = basePow + items.sumOf { it.bonusPower }
    val effHp = baseHp + items.sumOf { it.bonusHealth }
    val artRes = cardPortraitRes(card.id)
    val hasStats = card.type == CardType.UNIT || card.type == CardType.CHAMPION || card.type == CardType.EQUIPMENT

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(GameRadius.control),
        color = SurfaceBase,
        border = BorderStroke(1.dp, if (card.isChampion) AccentGold.copy(alpha = 0.7f) else BorderSubtle),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(GameSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(GameRadius.badge))
                    .background(BgDeep)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(GameRadius.badge)),
                contentAlignment = Alignment.Center
            ) {
                if (artRes != null) {
                    Image(
                        painter = painterResource(id = artRes),
                        contentDescription = card.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("$effCost", style = statNumericStyle(13.sp, AccentIce))
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.xs)
                ) {
                    Text("${entry.copies}x", style = statNumericStyle(11.sp, AccentGold))
                    Text(
                        text = card.name,
                        style = titleHeadingStyle(12.5.sp, if (card.isChampion) AccentGold else TextPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (items.isNotEmpty()) "${items.size} vật phẩm • ${card.description}" else card.description,
                    style = uiBodyStyle(10.5.sp, TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("$effCost NL", style = statNumericStyle(10.5.sp, AccentIce))
                if (hasStats) {
                    Text("$effPow|$effHp", style = statNumericStyle(10.5.sp, SemanticAttack))
                }
            }
        }
    }
}

@Composable
private fun DeckCardTargetDialog(
    title: String,
    deck: List<DeckCardEntry>,
    onSelectCard: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LorMetallicPanel(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 780.dp)
                .heightIn(max = 330.dp),
            tone = LorMetalTone.GOLD,
            cornerRadius = GameRadius.panel,
            borderWidth = 1.dp,
            contentPadding = PaddingValues(GameSpacing.md)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = titleHeadingStyle(16.sp, AccentGold))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Hủy",
                            tint = TextSecondary
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = BorderSubtle)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 240.dp),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(GameSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(GameSpacing.sm)
                ) {
                    items(deck, key = { it.cardId }) { entry ->
                        DeckTargetGridRow(
                            entry = entry,
                            testTag = "dialog_target_${entry.cardId}",
                            onClick = { onSelectCard(entry.cardId) }
                        )
                    }
                }
            }
        }
    }
}

private fun filterCompatibleDeckEntries(
    deck: List<DeckCardEntry>,
    item: ItemTemplate
): List<DeckCardEntry> {
    val compatible = deck.filter { entry ->
        val card = CardCatalog.findCardOrNull(entry.cardId) ?: return@filter false
        if (card.type == CardType.SPELL || card.type == CardType.LANDMARK) {
            item.costReduction > 0 ||
                item.farsightGameStartDraw ||
                item.forSpellsOnly ||
                item.onPlayDrawOne ||
                item.refillManaOnPlay > 0 ||
                item.onPlayHealNexusEqualToCurrentMana
        } else {
            !item.forSpellsOnly && (item.minBaseCost == 0 || card.cost >= item.minBaseCost)
        }
    }
    return compatible.ifEmpty { deck }
}
