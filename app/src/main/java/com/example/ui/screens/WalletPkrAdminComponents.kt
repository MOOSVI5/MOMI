package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountPerkItem
import com.example.data.model.AdminCreditActionMode
import com.example.data.model.CreditTransaction
import com.example.data.model.MomiCreditCatalog
import com.example.data.model.PkrPaymentConfig
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.ui.components.LumaAvatar
import com.example.ui.theme.MaroonVibrant
import com.example.ui.theme.SilkBlueDeep
import com.example.util.MediaAssets

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PkrPaymentBottomSheet(
    initialCredits: Long,
    pkrConfig: PkrPaymentConfig,
    isProcessing: Boolean,
    onSubmitPkrPayment: (credits: Long, amountPkr: Long, channel: String, tid: String, senderAccount: String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var creditsText by remember(initialCredits) { mutableStateOf(initialCredits.coerceAtLeast(50L).toString()) }
    var selectedChannel by remember { mutableStateOf("JazzCash") }
    var senderAccount by remember { mutableStateOf("") }
    var tidInput by remember { mutableStateOf("") }
    var copiedAccount by remember { mutableStateOf(false) }

    val parsedCredits = creditsText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val matchedPkg = MomiCreditCatalog.packages.firstOrNull { it.credits == parsedCredits }
    val amountPkr = remember(parsedCredits, pkrConfig) {
        if (parsedCredits <= 0L) 0L
        else if (matchedPkg != null) pkrConfig.pricePkrForPackage(matchedPkg)
        else pkrConfig.pricePkrForCustomCredits(parsedCredits)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Payments,
                    contentDescription = null,
                    tint = Color(0xFF15803D),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pay in PKR (Pakistan)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Send PKR to the Momi official account below, then submit your TID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Admin's PKR Receiving Account Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF15803D).copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color(0xFF15803D).copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = pkrConfig.methodLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D)
                        )
                        Text(
                            text = "Account Title: ${pkrConfig.accountTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = pkrConfig.accountNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(pkrConfig.accountNumber))
                            copiedAccount = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("pkr_copy_account_button")
                    ) {
                        Icon(
                            imageVector = if (copiedAccount) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = "Copy account number",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (copiedAccount) "Copied" else "Copy", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Select Credits or Enter Custom Amount",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MomiCreditCatalog.packages.forEach { pkg ->
                    val pkr = pkrConfig.pricePkrForPackage(pkg)
                    FilterChip(
                        selected = parsedCredits == pkg.credits,
                        onClick = { creditsText = pkg.credits.toString() },
                        label = { Text("${pkg.credits} cr · ${MomiCreditCatalog.formatPkr(pkr)}") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = creditsText,
                    onValueChange = { raw -> creditsText = raw.filter { it.isDigit() }.take(7) },
                    label = { Text("Credits") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pkr_custom_credits_input")
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = "Total Payable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = MomiCreditCatalog.formatPkr(amountPkr),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF15803D)
                        )
                    }
                }
            }

            Text(
                text = "Payment Method Used",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("JazzCash", "EasyPaisa", "SadaPay / NayaPay", "Bank IBAN").forEach { channel ->
                    FilterChip(
                        selected = selectedChannel == channel,
                        onClick = { selectedChannel = channel },
                        label = { Text(channel) }
                    )
                }
            }

            OutlinedTextField(
                value = senderAccount,
                onValueChange = { senderAccount = it },
                label = { Text("Your Sender Account / Phone") },
                placeholder = { Text("e.g. 03XX-XXXXXXX or Account Title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pkr_sender_account_input")
            )

            OutlinedTextField(
                value = tidInput,
                onValueChange = { tidInput = it },
                label = { Text("Transaction ID (TID / Reference)") },
                placeholder = { Text("e.g. TID 1048295821") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pkr_tid_input")
            )

            Button(
                enabled = !isProcessing && parsedCredits > 0L && amountPkr > 0L &&
                    senderAccount.isNotBlank() && tidInput.isNotBlank(),
                onClick = {
                    onSubmitPkrPayment(parsedCredits, amountPkr, selectedChannel, tidInput.trim(), senderAccount.trim())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF15803D),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("pkr_submit_payment_button")
            ) {
                Text(
                    text = "Submit ${MomiCreditCatalog.formatPkr(amountPkr)} Request (+$parsedCredits cr)",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCreditControlPanel(
    currentUserId: String,
    ownerProfile: UserProfile?,
    ownerWallet: UserWallet?,
    adminArcadeFeeTotal: Long,
    allCreators: List<UserProfile>,
    allWallets: List<UserWallet>,
    allCreditTransactions: List<CreditTransaction>,
    pkrConfig: PkrPaymentConfig,
    isProcessing: Boolean,
    onRefreshAdminData: () -> Unit,
    onAdjustUserCredits: (
        targetUid: String,
        targetUsername: String,
        mode: AdminCreditActionMode,
        amount: Long,
        markAsPurchased: Boolean,
        note: String,
        perk: AccountPerkItem?,
        grantVerified: Boolean
    ) -> Unit,
    onProcessPkrRequest: (tx: CreditTransaction, approve: Boolean) -> Unit,
    onSavePkrPaymentConfig: (PkrPaymentConfig) -> Unit
) {
    var ownerCustomAmountText by remember { mutableStateOf("50000") }
    var userSearchQuery by remember { mutableStateOf("") }
    var selectedUserUid by remember { mutableStateOf<String?>(null) }
    var selectedMode by remember { mutableStateOf(AdminCreditActionMode.ADD) }
    var userCreditsText by remember { mutableStateOf("500") }
    var userNoteText by remember { mutableStateOf("") }
    var markAsPurchased by remember { mutableStateOf(true) }
    var grantVerified by remember { mutableStateOf(false) }

    var receiverTitle by remember(pkrConfig.accountTitle) { mutableStateOf(pkrConfig.accountTitle) }
    var receiverMethod by remember(pkrConfig.methodLabel) { mutableStateOf(pkrConfig.methodLabel) }
    var receiverNumber by remember(pkrConfig.accountNumber) { mutableStateOf(pkrConfig.accountNumber) }
    var rateText by remember(pkrConfig.pkrPerCredit) { mutableStateOf(pkrConfig.pkrPerCredit.toString()) }

    val pendingRequests = remember(allCreditTransactions) {
        allCreditTransactions.filter { it.isPkrPendingRequest }
    }
    val walletByUid = remember(allWallets) { allWallets.associateBy { it.userId } }
    val filteredUsers = remember(allCreators, userSearchQuery) {
        val q = userSearchQuery.trim()
        allCreators.filter { u ->
            !u.userId.startsWith("showcase_") &&
                (q.isEmpty() || u.username.contains(q, ignoreCase = true) || u.displayName.contains(q, ignoreCase = true))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Owner Master Unlimited Reserve Control
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(SilkBlueDeep, MaroonVibrant)))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Owner Unlimited Control",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "DB Reserve: ${MediaAssets.formatCompactCount(ownerWallet?.balance ?: 0L)} cr · Fee Pool: $adminArcadeFeeTotal cr",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshAdminData,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Admin Data",
                            tint = Color.White
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AllInclusive,
                        contentDescription = "Unlimited",
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unlimited Credits Active for Owner",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10_000L, 100_000L, 1_000_000L).forEach { mintAmt ->
                        OutlinedButton(
                            enabled = !isProcessing,
                            onClick = {
                                onAdjustUserCredits(
                                    currentUserId,
                                    ownerProfile?.username ?: "syali6511",
                                    AdminCreditActionMode.ADD,
                                    mintAmt,
                                    true,
                                    "Owner Unlimited Mint",
                                    null,
                                    false
                                )
                            },
                            border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.85f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddCircle,
                                contentDescription = null,
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+${MediaAssets.formatCompactCount(mintAmt)} cr",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ownerCustomAmountText,
                        onValueChange = { raw -> ownerCustomAmountText = raw.filter { it.isDigit() }.take(10) },
                        placeholder = { Text("Custom reserve", color = Color.White.copy(alpha = 0.6f)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !isProcessing && (ownerCustomAmountText.toLongOrNull() ?: 0L) > 0L,
                        onClick = {
                            val amt = ownerCustomAmountText.toLongOrNull() ?: 0L
                            onAdjustUserCredits(
                                currentUserId,
                                ownerProfile?.username ?: "syali6511",
                                AdminCreditActionMode.SET,
                                amt,
                                true,
                                "Owner Reserve Set",
                                null,
                                false
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFD54F),
                            contentColor = Color(0xFF1A1025)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Set", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 2. Pending User PKR Top-Up Requests Queue
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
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
                    Text(
                        text = "Pending PKR Payment Requests (${pendingRequests.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (pendingRequests.isEmpty()) {
                    Text(
                        text = "No pending PKR payments right now. When users submit a JazzCash/EasyPaisa/Bank TID, approve or reject it here in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    pendingRequests.forEach { req ->
                        val meta = req.parsedPkrMeta
                        val targetName = req.recipientUsername.ifBlank { req.senderUsername }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "@$targetName · +${req.creditsAmount} cr",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = MomiCreditCatalog.formatPkr(req.effectivePricePkr),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF15803D)
                                    )
                                }
                                Text(
                                    text = "${meta?.channel ?: "PKR Transfer"} · From: ${meta?.senderAccount ?: targetName} · TID: ${meta?.transactionId ?: req.txId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        enabled = !isProcessing,
                                        onClick = { onProcessPkrRequest(req, false) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("pkr_reject_${req.txId}")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reject", fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        enabled = !isProcessing,
                                        onClick = { onProcessPkrRequest(req, true) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF15803D),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .heightIn(min = 44.dp)
                                            .testTag("pkr_approve_${req.txId}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Approve & Credit", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Complete Credit Control for Every User
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Manage Any User's Credits",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = userSearchQuery,
                    onValueChange = { userSearchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text("Search users by name or @username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                filteredUsers.take(25).forEach { user ->
                    val uWallet = walletByUid[user.userId]
                    val isSelected = selectedUserUid == user.userId
                    val bal = uWallet?.balance ?: 0L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedUserUid = if (isSelected) null else user.userId },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LumaAvatar(
                                    username = user.username,
                                    avatarKey = user.avatarKey,
                                    avatarData = user.avatarData,
                                    avatarUrl = user.avatarUrl,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.displayName.ifBlank { user.username },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (user.isVerified) {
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
                                        text = "@${user.username} · Balance: $bal cr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isSelected) "Close" else "Manage",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isSelected) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AdminCreditActionMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = selectedMode == mode,
                                            onClick = { selectedMode = mode },
                                            label = { Text(mode.label) }
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(50L, 200L, 500L, 1000L, 5000L, 0L).forEach { amt ->
                                        FilterChip(
                                            selected = userCreditsText.toLongOrNull() == amt,
                                            onClick = { userCreditsText = amt.toString() },
                                            label = { Text("$amt cr") }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = userCreditsText,
                                    onValueChange = { raw -> userCreditsText = raw.filter { it.isDigit() }.take(9) },
                                    label = { Text("Custom Credits Amount") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = userNoteText,
                                    onValueChange = { userNoteText = it },
                                    label = { Text("Note (optional)") },
                                    placeholder = { Text("e.g. Manual PKR cash top-up") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (selectedMode != AdminCreditActionMode.DEDUCT) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { markAsPurchased = !markAsPurchased }
                                    ) {
                                        Checkbox(
                                            checked = markAsPurchased,
                                            onCheckedChange = { markAsPurchased = it }
                                        )
                                        Text(
                                            text = "Mark as Purchased Credits (Stake-Eligible)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { grantVerified = !grantVerified }
                                ) {
                                    Checkbox(
                                        checked = grantVerified,
                                        onCheckedChange = { grantVerified = it }
                                    )
                                    Text(
                                        text = "Also Grant Verified Checkmark",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                val parsedUserAmt = userCreditsText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                                Button(
                                    enabled = !isProcessing && (parsedUserAmt > 0L || selectedMode == AdminCreditActionMode.SET || grantVerified),
                                    onClick = {
                                        onAdjustUserCredits(
                                            user.userId,
                                            user.username,
                                            selectedMode,
                                            parsedUserAmt,
                                            markAsPurchased,
                                            userNoteText,
                                            null,
                                            grantVerified
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_apply_credits_${user.userId}")
                                ) {
                                    Text(
                                        text = "${selectedMode.label}: $parsedUserAmt cr for @${user.username}",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. PKR Payment Receiving Settings
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalance,
                        contentDescription = null,
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PKR Receiving Details & Rate",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = receiverTitle,
                    onValueChange = { receiverTitle = it },
                    label = { Text("Account Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiverMethod,
                    onValueChange = { receiverMethod = it },
                    label = { Text("Payment Method Label") },
                    placeholder = { Text("JazzCash / EasyPaisa / Bank IBAN") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiverNumber,
                    onValueChange = { receiverNumber = it },
                    label = { Text("Account Number / IBAN") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { raw -> rateText = raw.filter { it.isDigit() }.take(5) },
                    label = { Text("PKR per Credit (0 = Pack Catalog Pricing)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !isProcessing && receiverTitle.isNotBlank() && receiverNumber.isNotBlank(),
                    onClick = {
                        onSavePkrPaymentConfig(
                            PkrPaymentConfig(
                                accountTitle = receiverTitle.trim(),
                                methodLabel = receiverMethod.trim().ifBlank { "JazzCash / EasyPaisa" },
                                accountNumber = receiverNumber.trim(),
                                pkrPerCredit = rateText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_pkr_config_button")
                ) {
                    Text("Save PKR Payment Settings", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
