package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.billing.PlayBillingUiState
import com.example.data.model.AccountPerkItem
import com.example.data.model.AdminCreditActionMode
import com.example.data.model.CreditPackageOption
import com.example.data.model.CreditTransaction
import com.example.data.model.LiveGiftItem
import com.example.data.model.MomiCreditCatalog
import com.example.data.model.PkrPaymentConfig
import com.example.data.model.Post
import com.example.data.model.PostBoostOption
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.ui.components.LumaAvatar
import com.example.ui.components.PostBoostBottomSheet
import com.example.ui.components.SendGiftBottomSheet
import com.example.ui.theme.MaroonVibrant
import com.example.ui.theme.SilkBlueDeep
import com.example.util.MediaAssets

@Composable
fun WalletScreen(
    currentUserId: String,
    profile: UserProfile?,
    wallet: UserWallet?,
    transactions: List<CreditTransaction>,
    allCreators: List<UserProfile>,
    billingState: PlayBillingUiState,
    isProcessing: Boolean,
    onRefreshBilling: () -> Unit,
    onBuyWithPlay: (CreditPackageOption) -> Unit,
    onSandboxTopUp: (CreditPackageOption) -> Unit,
    onSendGiftToCreator: (recipientUid: String, recipientUsername: String, gift: LiveGiftItem) -> Unit,
    onUnlockPerk: (AccountPerkItem) -> Unit,
    ownPosts: List<Post> = emptyList(),
    onUpdatePartnerConsent: (Boolean) -> Unit = {},
    onBoostPostWithCredits: (Post, PostBoostOption) -> Unit = { _, _ -> },
    isOwnerAccount: Boolean = false,
    adminArcadeFeeTotal: Long = 0L,
    adminAllWallets: List<UserWallet> = emptyList(),
    adminAllCreditTransactions: List<CreditTransaction> = emptyList(),
    pkrPaymentConfig: PkrPaymentConfig = PkrPaymentConfig(),
    onSubmitPkrTopUp: (
        credits: Long,
        amountPkr: Long,
        channel: String,
        tid: String,
        senderAccount: String,
        onDone: (Boolean) -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onAdminAdjustCredits: (
        targetUid: String,
        targetUsername: String,
        mode: AdminCreditActionMode,
        amount: Long,
        markAsPurchased: Boolean,
        note: String,
        perk: AccountPerkItem?,
        grantVerified: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAdminProcessPkrRequest: (tx: CreditTransaction, approve: Boolean) -> Unit = { _, _ -> },
    onSavePkrPaymentConfig: (PkrPaymentConfig) -> Unit = {},
    onRefreshAdminData: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var giftTargetCreator by remember { mutableStateOf<UserProfile?>(null) }
    var boostTargetPost by remember { mutableStateOf<Post?>(null) }
    var pkrCheckoutCredits by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(selectedTab, isOwnerAccount) {
        if (isOwnerAccount && selectedTab == 4) {
            onRefreshAdminData()
        }
    }

    val balance = wallet?.balance ?: 0L
    val totalPurchased = wallet?.totalPurchased ?: 0L
    val totalEarned = wallet?.totalEarned ?: 0L
    val totalSpent = wallet?.totalSpent ?: 0L
    val unlockedPerks = wallet?.unlockedPerks.orEmpty()
    val accountTierLabel = if (isOwnerAccount) {
        "Owner Unlimited"
    } else {
        MomiCreditCatalog.tierLabel(wallet?.accountTier ?: MomiCreditCatalog.TIER_STANDARD)
    }
    val verificationLabel = when {
        isOwnerAccount -> "Owner Control"
        profile?.isVerified == true -> "Verified Creator"
        else -> MomiCreditCatalog.verificationLabel(wallet?.verificationTier ?: MomiCreditCatalog.VERIFICATION_NONE)
    }
    val pendingPkrCount = remember(adminAllCreditTransactions) {
        adminAllCreditTransactions.count { it.isPkrPendingRequest }
    }

    val otherCreators = remember(allCreators, currentUserId) {
        allCreators.filter { it.userId != currentUserId }
    }

    giftTargetCreator?.let { creator ->
        SendGiftBottomSheet(
            recipientUsername = creator.username,
            isLiveContext = false,
            wallet = wallet,
            isProcessing = isProcessing,
            isOwnerAccount = isOwnerAccount,
            onSendGift = { gift ->
                onSendGiftToCreator(creator.userId, creator.username, gift)
                giftTargetCreator = null
            },
            onOpenWallet = { selectedTab = 0 },
            onDismiss = { giftTargetCreator = null }
        )
    }

    boostTargetPost?.let { post ->
        PostBoostBottomSheet(
            post = post,
            wallet = wallet,
            isProcessing = isProcessing,
            isOwnerAccount = isOwnerAccount,
            onSelectBoost = { option ->
                onBoostPostWithCredits(post, option)
                boostTargetPost = null
            },
            onOpenWallet = {
                boostTargetPost = null
                selectedTab = 0
            },
            onDismiss = { boostTargetPost = null }
        )
    }

    pkrCheckoutCredits?.let { initialCredits ->
        PkrPaymentBottomSheet(
            initialCredits = initialCredits,
            pkrConfig = pkrPaymentConfig,
            isProcessing = isProcessing,
            onSubmitPkrPayment = { credits, amountPkr, channel, tid, senderAcc ->
                onSubmitPkrTopUp(credits, amountPkr, channel, tid, senderAcc) { ok ->
                    if (ok) {
                        pkrCheckoutCredits = null
                        selectedTab = 3
                    }
                }
            },
            onDismiss = { pkrCheckoutCredits = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wallet_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Momi Pay & Credits",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${profile?.username ?: "creator"} · $accountTierLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefreshBilling,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh Play Billing",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "wallet_hero_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(SilkBlueDeep, MaroonVibrant)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Momi Credit Account",
                                    color = Color.White.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = verificationLabel,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.Bottom) {
                            Icon(
                                imageVector = if (isOwnerAccount) Icons.Filled.AllInclusive else Icons.Filled.Toll,
                                contentDescription = "Credits",
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier
                                    .size(30.dp)
                                    .padding(bottom = 3.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOwnerAccount) "∞ Unlimited" else MediaAssets.formatCompactCount(balance),
                                color = Color.White,
                                fontSize = if (isOwnerAccount) 30.sp else 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("wallet_balance_text")
                            )
                            if (!isOwnerAccount) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "credits",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }

                        if (isOwnerAccount) {
                            Text(
                                text = "Master Reserve: ${MediaAssets.formatCompactCount(balance)} cr · 5% Fee Pool: $adminArcadeFeeTotal cr",
                                color = Color.White.copy(alpha = 0.86f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalletStatChip(
                                label = if (isOwnerAccount) "Reserve" else "Purchased",
                                value = if (isOwnerAccount) balance else totalPurchased,
                                modifier = Modifier.weight(1f)
                            )
                            WalletStatChip("Gift Earned", totalEarned, Modifier.weight(1f))
                            WalletStatChip("Spent", totalSpent, Modifier.weight(1f))
                        }
                    }
                }
            }

            item(key = "wallet_tabs") {
                val tabs = buildList {
                    add(Triple(0, "Top Up", Icons.Filled.ShoppingBag))
                    add(Triple(1, "Gift", Icons.Filled.CardGiftcard))
                    add(Triple(2, "Perks", Icons.Filled.WorkspacePremium))
                    add(Triple(3, "History", Icons.Filled.History))
                    if (isOwnerAccount) {
                        add(
                            Triple(
                                4,
                                if (pendingPkrCount > 0) "Control ($pendingPkrCount)" else "Control",
                                Icons.Filled.AdminPanelSettings
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tabs.forEach { (idx, label, icon) ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 3.dp, vertical = 7.dp)
                                .testTag("wallet_tab_$idx"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (isOwnerAccount) {
                        item(key = "owner_unlimited_banner") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFFFD54F).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Owner Unlimited Credits Active",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "You have unlimited credits and full control to add, deduct, or approve user PKR requests.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { selectedTab = 4 },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 44.dp)
                                    ) {
                                        Text("Control", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "pkr_custom_topup_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF15803D).copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.30f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Payments,
                                    contentDescription = null,
                                    tint = Color(0xFF15803D),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Pay in PKR (${pkrPaymentConfig.methodLabel})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${pkrPaymentConfig.accountTitle} · ${pkrPaymentConfig.accountNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { pkrCheckoutCredits = 200L },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("open_custom_pkr_button")
                                ) {
                                    Text("Custom PKR", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    items(MomiCreditCatalog.packages, key = { it.productId }) { pkg ->
                        val pricePkr = pkrPaymentConfig.pricePkrForPackage(pkg)
                        val pkrPriceLabel = MomiCreditCatalog.formatPkr(pricePkr)
                        val skuPublishedInPlay = pkg.productId in billingState.loadedProductIds
                        CreditPackCard(
                            pkg = pkg,
                            pkrPriceLabel = pkrPriceLabel,
                            skuPublishedInPlay = skuPublishedInPlay,
                            isProcessing = isProcessing,
                            onPayWithPkr = { pkrCheckoutCredits = pkg.credits },
                            onBuyWithPlay = { onBuyWithPlay(pkg) },
                            onSandboxTopUp = { onSandboxTopUp(pkg) }
                        )
                    }
                }

                1 -> {
                    item(key = "gift_intro") {
                        Text(
                            text = "Send credit gifts directly to creators or join a Live Stream room to celebrate streamers on air.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (otherCreators.isEmpty()) {
                        item(key = "gift_empty_creators") {
                            Text(
                                text = "No other signed-in creators available yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 20.dp)
                            )
                        }
                    } else {
                        items(otherCreators, key = { "gift_creator_${it.userId}" }) { creator ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LumaAvatar(
                                        username = creator.username,
                                        avatarKey = creator.avatarKey,
                                        avatarData = creator.avatarData,
                                        avatarUrl = creator.avatarUrl,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = creator.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (creator.isVerified) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Filled.Verified,
                                                    contentDescription = "Verified",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "@${creator.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { giftTargetCreator = creator },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("wallet_gift_creator_${creator.userId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CardGiftcard,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gift", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "partner_consent_card") {
                        val consented = profile?.partnerConsent == true
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Partner Boost & Perks Consent",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (consented) {
                                            "Opted In — eligible to receive free owner-granted credits, featured recommendations, and VIP perks."
                                        } else {
                                            "Enable consent so the Momi owner can grant bonus credits, verified status, or featured post recommendations."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = consented,
                                    onCheckedChange = { onUpdatePartnerConsent(it) },
                                    modifier = Modifier.testTag("wallet_partner_consent_switch")
                                )
                            }
                        }
                    }

                    if (ownPosts.isNotEmpty()) {
                        item(key = "boost_own_posts_panel") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Boost Your Posts",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Promote any of your Momi posts to the top of Home For You & Explore using wallet credits.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    ownPosts.take(4).forEach { post ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = post.caption.ifBlank { "${post.category} post" },
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (post.isBoosted) {
                                                            post.recommendedLabel.ifBlank { "Boosted" }
                                                        } else {
                                                            "${post.likesCount} likes · ${post.viewsCount} views"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (post.isBoosted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                OutlinedButton(
                                                    onClick = { boostTargetPost = post },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 44.dp)
                                                        .testTag("wallet_boost_post_${post.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.AutoAwesome,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (post.isBoosted) "Boosted" else "Boost",
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "perks_roadmap_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Stars,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Account Perks & Verification Roadmap",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Unlock supporter tiers and queue for priority creator verification now. Upcoming Momi updates will expand these perks with ID KYC badges, creator cashouts, and VIP lounges.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(MomiCreditCatalog.perks, key = { it.key }) { perk ->
                        val isUnlocked = perk.key in unlockedPerks
                        val canAfford = isOwnerAccount || balance >= perk.creditsCost
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = perk.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isUnlocked) Color(0xFF16A34A).copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (isUnlocked) "Active" else "${perk.creditsCost} cr",
                                            color = if (isUnlocked) Color(0xFF16A34A) else MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = perk.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (perk.comingSoonFeatures.isNotEmpty()) {
                                    Text(
                                        text = "Future perks included: ${perk.comingSoonFeatures.joinToString(" · ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (isUnlocked) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Unlocked",
                                            tint = Color(0xFF16A34A),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Unlocked on your Momi account",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF16A34A),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    Button(
                                        enabled = canAfford && !isProcessing,
                                        onClick = { onUnlockPerk(perk) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .testTag("unlock_perk_${perk.key}")
                                    ) {
                                        Text(
                                            text = if (canAfford) "Unlock for ${perk.creditsCost} Credits"
                                            else "Need ${perk.creditsCost} Credits",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (transactions.isEmpty()) {
                        item(key = "history_empty") {
                            Text(
                                text = "No credit transactions yet. Submit a PKR top-up or play Arcade matches!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(transactions, key = { it.txId.ifBlank { it.id } }) { tx ->
                            TransactionRowCard(currentUserId = currentUserId, tx = tx)
                        }
                    }
                }

                4 -> {
                    if (isOwnerAccount) {
                        item(key = "admin_credit_control_panel") {
                            AdminCreditControlPanel(
                                currentUserId = currentUserId,
                                ownerProfile = profile,
                                ownerWallet = wallet,
                                adminArcadeFeeTotal = adminArcadeFeeTotal,
                                allCreators = allCreators,
                                allWallets = adminAllWallets,
                                allCreditTransactions = adminAllCreditTransactions,
                                pkrConfig = pkrPaymentConfig,
                                isProcessing = isProcessing,
                                onRefreshAdminData = onRefreshAdminData,
                                onAdjustUserCredits = onAdminAdjustCredits,
                                onProcessPkrRequest = onAdminProcessPkrRequest,
                                onSavePkrPaymentConfig = onSavePkrPaymentConfig
                            )
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun WalletStatChip(
    label: String,
    value: Long,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
        Text(
            text = "${MediaAssets.formatCompactCount(value)} cr",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CreditPackCard(
    pkg: CreditPackageOption,
    pkrPriceLabel: String,
    skuPublishedInPlay: Boolean,
    isProcessing: Boolean,
    onPayWithPkr: () -> Unit,
    onBuyWithPlay: () -> Unit,
    onSandboxTopUp: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (pkg.isPopular) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Toll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${pkg.credits} Credits · ${pkg.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = pkg.bonusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = pkrPriceLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF15803D)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !isProcessing,
                    onClick = onPayWithPkr,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("buy_pkr_${pkg.productId}")
                ) {
                    Text(
                        text = "Pay in PKR ($pkrPriceLabel)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (skuPublishedInPlay) {
                    OutlinedButton(
                        enabled = !isProcessing,
                        onClick = onBuyWithPlay,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("buy_credits_${pkg.productId}")
                    ) {
                        Text("Play", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                if (BuildConfig.DEBUG && !skuPublishedInPlay) {
                    OutlinedButton(
                        enabled = !isProcessing,
                        onClick = onSandboxTopUp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("sandbox_topup_${pkg.productId}")
                    ) {
                        Text("Dev +${pkg.credits}", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    currentUserId: String,
    tx: CreditTransaction
) {
    val pkrMeta = tx.parsedPkrMeta
    val adminMeta = tx.parsedAdminMeta
    val isPkrTx = tx.paymentMethod == CreditTransaction.METHOD_PKR_TRANSFER || pkrMeta != null
    val isPending = tx.isPkrPendingRequest
    val isRejected = tx.isPkrRejected

    val isInbound = when {
        isPending || isRejected -> false
        tx.type == CreditTransaction.TYPE_OWNER_GRANT && adminMeta != null ->
            adminMeta.action != AdminCreditActionMode.DEDUCT
        tx.type in setOf(
            CreditTransaction.TYPE_TOP_UP,
            CreditTransaction.TYPE_OWNER_GRANT,
            CreditTransaction.TYPE_ARCADE_WIN,
            CreditTransaction.TYPE_ARCADE_REFUND,
            CreditTransaction.TYPE_ARCADE_FEE
        ) -> true
        tx.type == CreditTransaction.TYPE_GIFT -> tx.recipientUid == currentUserId
        else -> false
    }

    val deltaText = when {
        isPending -> "Pending"
        isRejected -> "Rejected"
        adminMeta?.action == AdminCreditActionMode.SET -> "Set ${adminMeta.resultingBalance} cr"
        isInbound -> "+${tx.creditsAmount} cr"
        else -> "-${tx.creditsAmount} cr"
    }
    val deltaColor = when {
        isPending -> Color(0xFFD97706)
        isRejected -> MaterialTheme.colorScheme.error
        isInbound -> Color(0xFF16A34A)
        else -> MaterialTheme.colorScheme.secondary
    }

    val title = when (tx.type) {
        CreditTransaction.TYPE_TOP_UP -> if (isPkrTx) {
            "PKR Top-Up (${MomiCreditCatalog.formatPkr(tx.effectivePricePkr)} · ${tx.creditsAmount} cr)"
        } else {
            "Credit Top-Up (${tx.creditsAmount} cr)"
        }
        CreditTransaction.TYPE_GIFT -> if (isInbound) {
            "Gift ${tx.giftName ?: "Gift"} from @${tx.senderUsername}"
        } else {
            "Sent ${tx.giftName ?: "Gift"} to @${tx.recipientUsername}"
        }
        CreditTransaction.TYPE_POST_BOOST -> "Post Boost Activated"
        CreditTransaction.TYPE_ARCADE_STAKE -> "Arcade Match Stake (Room ${tx.paymentRef.orEmpty()})"
        CreditTransaction.TYPE_ARCADE_WIN -> "Arcade Match Winnings (Room ${tx.paymentRef.orEmpty()})"
        CreditTransaction.TYPE_ARCADE_FEE -> "5% Admin Match Fee (Room ${tx.paymentRef.orEmpty()})"
        CreditTransaction.TYPE_ARCADE_REFUND -> "Arcade Room Refund (Room ${tx.paymentRef.orEmpty()})"
        CreditTransaction.TYPE_OWNER_GRANT -> {
            val perkName = tx.perkKey?.let { MomiCreditCatalog.perkByKey(it) }?.title
            when {
                perkName != null -> "Owner Grant · $perkName"
                adminMeta != null -> "Admin ${adminMeta.action.label}" +
                    if (adminMeta.note.isNotBlank()) " · ${adminMeta.note}" else ""
                else -> "Owner Bonus Credits"
            }
        }
        else -> "Perk Unlocked (${tx.perkKey ?: "Perk"})"
    }

    val methodLabel = when {
        isPkrTx && pkrMeta != null -> "${pkrMeta.channel} · TID: ${pkrMeta.transactionId}"
        tx.paymentMethod == CreditTransaction.METHOD_PKR_TRANSFER -> "PKR Transfer"
        tx.paymentMethod == CreditTransaction.METHOD_GOOGLE_PLAY -> "Google Play"
        tx.paymentMethod == CreditTransaction.METHOD_DEBUG_SANDBOX -> "Dev Sandbox"
        tx.paymentMethod == CreditTransaction.METHOD_OWNER_ADMIN -> "Admin Control"
        else -> "Momi Credits"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$methodLabel · ${MediaAssets.formatRelativeTime(tx.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = deltaText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = deltaColor
            )
        }
    }
}
