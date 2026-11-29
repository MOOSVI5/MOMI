package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.AccountPerkItem
import com.example.data.model.AdMonetizationConfig
import com.example.data.model.AdminCreditActionMode
import com.example.data.model.ContentReport
import com.example.data.model.FollowEdge
import com.example.data.model.ModerationScopes
import com.example.data.model.MomiCreditCatalog
import com.example.data.model.MomiRoles
import com.example.data.model.Post
import com.example.data.model.ShowcaseAccount
import com.example.data.model.ShowcaseCatalog
import com.example.data.model.Story
import com.example.data.model.UserProfile
import com.example.data.model.UserWallet
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.FollowListBottomSheet
import com.example.ui.components.LumaAvatar
import com.example.ui.components.MomiStartIoSession
import com.example.ui.components.PostMediaImage
import com.example.ui.components.VideoNormalizationInfoTooltip
import com.example.ui.theme.AppColorScheme
import com.example.ui.theme.ThemePreference
import com.example.util.MediaAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ProfileHighlight(
    val title: String,
    val imageKey: String
)

private val DefaultHighlights = listOf(
    ProfileHighlight("Amalfi", "img_post_coastal"),
    ProfileHighlight("Espresso", "img_post_coffee"),
    ProfileHighlight("Atrium", "img_post_architecture"),
    ProfileHighlight("Tokyo", "img_post_neon_street")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile?,
    allCreators: List<UserProfile>,
    follows: List<FollowEdge> = emptyList(),
    followingUids: Set<String>,
    allPosts: List<Post>,
    allStories: List<Story> = emptyList(),
    wallet: UserWallet? = null,
    themePreference: ThemePreference,
    appColorScheme: AppColorScheme,
    isOwnerAccount: Boolean = false,
    isAdminViewActive: Boolean = false,
    currentRole: String = MomiRoles.USER,
    enrolledScopes: Set<String> = emptySet(),
    contentReports: List<ContentReport> = emptyList(),
    openReportsCount: Int = 0,
    onToggleAdminViewMode: (Boolean) -> Unit = {},
    onAssignTeamMemberRole: (targetUid: String, role: String, scopes: List<String>) -> Unit = { _, _, _ -> },
    onResolveReport: (report: ContentReport, removeContent: Boolean, resolutionNote: String) -> Unit = { _, _, _ -> },
    onThemeChange: (ThemePreference) -> Unit,
    onColorSchemeChange: (AppColorScheme) -> Unit,
    onCreateClick: () -> Unit,
    onOpenWallet: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onPostClick: (Post) -> Unit,
    onShareProfile: () -> Unit,
    onUpdateProfile: (
        displayName: String,
        username: String,
        category: String,
        bio: String,
        website: String,
        pickedAvatarLocalPath: String?,
        removeAvatar: Boolean
    ) -> Unit,
    onToggleFollowCreator: (UserProfile, Boolean) -> Unit,
    onToggleUserVerified: (UserProfile, Boolean) -> Unit = { _, _ -> },
    onMessageCreator: (UserProfile) -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    appVersionName: String = "",
    notificationSoundsEnabled: Boolean = true,
    canPostSystemNotifications: Boolean = true,
    onToggleNotificationSounds: (Boolean) -> Unit = {},
    onTestAlertSound: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    showcasePostsCount: Int = 0,
    showcaseStoriesCount: Int = 0,
    showcaseAccounts: List<ShowcaseAccount> = emptyList(),
    isShowcaseBusy: Boolean = false,
    onPublishShowcaseBurst: () -> Unit = {},
    onEngageWithShowcase: () -> Unit = {},
    onRemoveAllShowcase: () -> Unit = {},
    onAuthorizeShowcaseAccount: (ShowcaseAccount, Boolean) -> Unit = { _, _ -> },
    onCreateShowcaseAccount: (username: String, displayName: String, bio: String, category: String, location: String, isVerified: Boolean, pickedAvatarPath: String?, (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, cb -> cb(false) },
    onUpdateShowcasePersonaProfile: (ShowcaseAccount, String, String, String, String, Boolean, String?, (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, cb -> cb(false) },
    onDeleteShowcaseAccount: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPublishCustomShowcasePost: (ShowcaseAccount, String, String, String, String?, String?, Long, Boolean, (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, cb -> cb(false) },
    onPublishCustomShowcaseStory: (ShowcaseAccount, String, String, String, String?, String?, Long, String, String, (Boolean) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _, cb -> cb(false) },
    onUpdateShowcasePostCaption: (String, String, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onDeleteShowcasePost: (String) -> Unit = {},
    onDeleteShowcaseStory: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onBoostPostWithShowcase: (Post, ShowcaseAccount, Long, Long, String, (Boolean) -> Unit) -> Unit = { _, _, _, _, _, cb -> cb(false) },
    onPublishInAppAnnouncement: (String, String, String, String, (Boolean) -> Unit) -> Unit = { _, _, _, _, cb -> cb(false) },
    onMergeLegacyProfile: (UserProfile, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(false, "Unavailable") },
    monetizationConfig: AdMonetizationConfig = AdMonetizationConfig(),
    isSavingMonetization: Boolean = false,
    onSaveMonetizationConfig: (AdMonetizationConfig, (Boolean) -> Unit) -> Unit = { _, _ -> },
    onUpdatePartnerConsent: (Boolean) -> Unit = {},
    onGrantConsentingUser: (UserProfile, Long, AccountPerkItem?, Boolean) -> Unit = { _, _, _, _ -> },
    adminAllWallets: List<UserWallet> = emptyList(),
    onAdjustUserCredits: ((targetUser: UserProfile, mode: AdminCreditActionMode, amount: Long, markAsPurchased: Boolean, perk: AccountPerkItem?, grantVerified: Boolean) -> Unit)? = null,
    onAdminSetPostRecommended: (Post, Boolean, String) -> Unit = { _, _, _ -> },
    isSupabaseConfigured: Boolean = false,
    supabaseStatus: String? = null,
    isSupabaseBusy: Boolean = false,
    onTestSupabaseConnection: () -> Unit = {},
    onSyncSupabaseSnapshot: () -> Unit = {},
    onBuildSupabaseExportJson: () -> String = { "{}" },
    onPurgeNonWhitelistAccounts: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCreatorsSheet by remember { mutableStateOf(false) }
    var showAdminVerifySheet by remember { mutableStateOf(false) }
    var showTeamRolesSheet by remember { mutableStateOf(false) }
    var showModerationQueueSheet by remember { mutableStateOf(false) }
    var showPlayReadinessSheet by remember { mutableStateOf(false) }
    var showOwnerGrantsSheet by remember { mutableStateOf(false) }
    var showShowcaseManagerSheet by remember { mutableStateOf(false) }
    var showAnnouncementSheet by remember { mutableStateOf(false) }
    var showMergeLegacySheet by remember { mutableStateOf(false) }
    var followSheetTab by remember { mutableStateOf<Int?>(null) }

    val canAccessSafetyQueue = isAdminViewActive || (
        currentRole in setOf(MomiRoles.MODERATOR, MomiRoles.EDITOR) &&
            enrolledScopes.any { it in ModerationScopes.SURVEILLANCE_SCOPES }
        )

    val ownPosts = remember(allPosts, profile?.userId) {
        val uid = profile?.userId.orEmpty()
        allPosts.filter { it.userId == uid && !it.id.startsWith("showcase_") }
    }
    val ownClips = remember(ownPosts) { ownPosts.filter { it.isReel } }
    val savedPosts = remember(allPosts) { allPosts.filter { it.isBookmarked } }

    val gridPosts = when (selectedTab) {
        0 -> ownPosts
        1 -> ownClips
        else -> savedPosts
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditDialog = false },
            onSave = onUpdateProfile
        )
    }

    if (followSheetTab != null && profile != null) {
        FollowListBottomSheet(
            targetProfile = profile,
            initialTab = followSheetTab ?: 0,
            follows = follows,
            allProfiles = allCreators,
            currentUserId = profile.userId,
            followingUids = followingUids,
            onFollowToggle = onToggleFollowCreator,
            onUserClick = onOpenUserProfile,
            onDismiss = { followSheetTab = null }
        )
    }

    if (showCreatorsSheet) {
        val otherCreators = remember(allCreators, profile?.userId) {
            allCreators.filter { it.userId != profile?.userId }
        }
        ModalBottomSheet(
            onDismissRequest = { showCreatorsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Creators on Momi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Follow or message other signed-in Momi creators in real time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (otherCreators.isEmpty()) {
                    Text(
                        text = "No other signed-in creators yet. Sign in with another Google account on a second phone to see them appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(otherCreators, key = { it.userId }) { creator ->
                            val isFollowing = followingUids.contains(creator.userId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showCreatorsSheet = false
                                        onOpenUserProfile(creator.userId)
                                    }
                                    .padding(vertical = 4.dp),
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            showCreatorsSheet = false
                                            onMessageCreator(creator)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Message",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isFollowing) MaterialTheme.colorScheme.surfaceVariant
                                            else MaterialTheme.colorScheme.primary
                                        )
                                        .clickable { onToggleFollowCreator(creator, isFollowing) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (isFollowing) "Following" else "Follow",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFollowing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Appearance & Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Choose light or dark mode and your Momi color scheme",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple(ThemePreference.SYSTEM, "System", Icons.Outlined.PhoneAndroid),
                        Triple(ThemePreference.LIGHT, "Light", Icons.Outlined.LightMode),
                        Triple(ThemePreference.DARK, "Dark", Icons.Outlined.DarkMode)
                    ).forEach { (pref, label, icon) ->
                        val active = themePreference == pref
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (active) 1.5.dp else 0.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onThemeChange(pref) }
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Color scheme",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppColorScheme.entries.forEach { scheme ->
                        val active = appColorScheme == scheme
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (active) 1.5.dp else 0.dp,
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onColorSchemeChange(scheme) }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("color_scheme_${scheme.name}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(scheme.gradientColors))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scheme.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = scheme.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (active) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected theme",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Alerts & Notification Sounds
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alert Sounds & Chimes",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Play sound & vibration for new messages, activity & gifts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationSoundsEnabled,
                                onCheckedChange = onToggleNotificationSounds,
                                modifier = Modifier.testTag("notification_sounds_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTestAlertSound,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("test_alert_sound_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test Sound", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            if (!canPostSystemNotifications) {
                                OutlinedButton(
                                    onClick = onRequestNotificationPermission,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enable_system_alerts_button")
                                ) {
                                    Text("Enable Alerts", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        ) {
                            Text(
                                text = "Partner Boost & Perks Consent",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Opt in to receive free owner-granted credits, perks, or featured recommendations",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = profile?.partnerConsent == true,
                            onCheckedChange = onUpdatePartnerConsent,
                            modifier = Modifier.testTag("settings_partner_consent_switch")
                        )
                    }
                }

                if (isOwnerAccount) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isAdminViewActive) Icons.Filled.AdminPanelSettings else Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAdminViewActive) "Admin View Active" else "User View Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isAdminViewActive) {
                                        "Team roles, verification & full safety tools enabled"
                                    } else {
                                        "Browsing Momi cleanly as a normal community member"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isAdminViewActive,
                                onCheckedChange = { onToggleAdminViewMode(it) },
                                modifier = Modifier.testTag("owner_admin_mode_switch")
                            )
                        }
                    }
                }

                if (isAdminViewActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showSettingsSheet = false
                                showTeamRolesSheet = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_team_roles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Team & Roles", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                showSettingsSheet = false
                                showAdminVerifySheet = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_verify_users_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verify Users", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showPlayReadinessSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_play_monetization_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AdMob & Start.io Setup", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showOwnerGrantsSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_owner_grants_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Owner Perks, Grants & Recommendations", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showShowcaseManagerSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_showcase_accounts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Starter Showcase Accounts ($showcasePostsCount posts)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showAnnouncementSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_announcement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "In-App Announcement & Update Notice",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (canAccessSafetyQueue) {
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            showModerationQueueSheet = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("safety_queue_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (openReportsCount > 0) {
                                "Safety Surveillance Queue ($openReportsCount open)"
                            } else {
                                "Safety Surveillance Queue"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        onOpenWallet()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_wallet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOwnerAccount) {
                            "Momi Pay & Credits (∞ Unlimited)"
                        } else {
                            "Momi Pay & Credits (${wallet?.balance ?: 0L} cr)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        onCheckForUpdates()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("check_updates_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (appVersionName.isNotBlank()) {
                            "Check for updates (v$appVersionName)"
                        } else {
                            "Check for updates"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                OutlinedButton(
                    onClick = {
                        showSettingsSheet = false
                        onSignOut()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sign out of @${profile?.username ?: "account"}",
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showTeamRolesSheet && isAdminViewActive) {
        TeamRolesManagementSheet(
            currentUserId = profile?.userId.orEmpty(),
            allUsers = allCreators,
            onAssignRoleAndScopes = onAssignTeamMemberRole,
            onDismiss = { showTeamRolesSheet = false }
        )
    }

    if (showModerationQueueSheet && canAccessSafetyQueue) {
        ModerationQueueSheet(
            isAdminModeActive = isAdminViewActive,
            currentRole = currentRole,
            enrolledScopes = enrolledScopes,
            reports = contentReports,
            onResolveReport = onResolveReport,
            onDismiss = { showModerationQueueSheet = false }
        )
    }

    if (showPlayReadinessSheet && isOwnerAccount && isAdminViewActive) {
        OwnerMonetizationAndPlaySheet(
            currentConfig = monetizationConfig,
            isSaving = isSavingMonetization,
            onSaveConfig = onSaveMonetizationConfig,
            isSupabaseConfigured = isSupabaseConfigured,
            supabaseStatus = supabaseStatus,
            isSupabaseBusy = isSupabaseBusy,
            onTestSupabaseConnection = onTestSupabaseConnection,
            onSyncSupabaseSnapshot = onSyncSupabaseSnapshot,
            onBuildSupabaseExportJson = onBuildSupabaseExportJson,
            onPurgeNonWhitelistAccounts = onPurgeNonWhitelistAccounts,
            onDismiss = { showPlayReadinessSheet = false }
        )
    }

    if (showOwnerGrantsSheet && isOwnerAccount && isAdminViewActive) {
        OwnerPerksAndGrantsSheet(
            allCreators = allCreators,
            allPosts = allPosts,
            isProcessing = isSavingMonetization,
            onGrantCreator = onGrantConsentingUser,
            onRecommendPost = onAdminSetPostRecommended,
            onDismiss = { showOwnerGrantsSheet = false },
            allWallets = adminAllWallets,
            onAdjustCredits = onAdjustUserCredits
        )
    }

    if (showShowcaseManagerSheet && isOwnerAccount && isAdminViewActive) {
        ShowcaseAccountsManagerSheet(
            showcasePostsCount = showcasePostsCount,
            showcaseStoriesCount = showcaseStoriesCount,
            showcaseAccounts = showcaseAccounts,
            allPosts = allPosts,
            allStories = allStories,
            isBusy = isShowcaseBusy,
            onPublishBurst = onPublishShowcaseBurst,
            onEngageRecent = onEngageWithShowcase,
            onRemoveAll = onRemoveAllShowcase,
            onAuthorizeAccount = onAuthorizeShowcaseAccount,
            onCreateStarter = onCreateShowcaseAccount,
            onUpdatePersonaProfile = onUpdateShowcasePersonaProfile,
            onDeleteStarter = onDeleteShowcaseAccount,
            onPublishCustomPost = onPublishCustomShowcasePost,
            onPublishCustomStory = onPublishCustomShowcaseStory,
            onUpdatePostCaption = onUpdateShowcasePostCaption,
            onDeletePost = onDeleteShowcasePost,
            onDeleteStory = onDeleteShowcaseStory,
            onBoostPostMetrics = onBoostPostWithShowcase,
            onDismiss = { showShowcaseManagerSheet = false }
        )
    }

    if (showAnnouncementSheet && isOwnerAccount && isAdminViewActive) {
        InAppAnnouncementSheet(
            currentConfig = monetizationConfig,
            isSaving = isSavingMonetization,
            onPublish = { title, body, ver, notes ->
                onPublishInAppAnnouncement(title, body, ver, notes) { ok ->
                    if (ok) showAnnouncementSheet = false
                }
            },
            onDismiss = { showAnnouncementSheet = false }
        )
    }

    if (showMergeLegacySheet && isOwnerAccount && profile != null) {
        MergeLegacyProfileSheet(
            ownerProfile = profile,
            allCreators = allCreators,
            allPosts = allPosts,
            isBusy = isSupabaseBusy,
            onMerge = { source ->
                onMergeLegacyProfile(source) { ok, _ ->
                    if (ok) showMergeLegacySheet = false
                }
            },
            onDismiss = { showMergeLegacySheet = false }
        )
    }

    if (showAdminVerifySheet && isAdminViewActive) {
        var userFilter by remember { mutableStateOf("") }
        val filteredUsers = remember(allCreators, userFilter) {
            val q = userFilter.trim()
            if (q.isEmpty()) {
                allCreators
            } else {
                allCreators.filter {
                    it.username.contains(q, ignoreCase = true) ||
                        it.displayName.contains(q, ignoreCase = true)
                }
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showAdminVerifySheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Verified Checkmarks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Only you can grant or remove the verified badge for any user.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = userFilter,
                    onValueChange = { userFilter = it },
                    placeholder = { Text("Search users by name or @username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredUsers, key = { "verify_${it.userId}" }) { creator ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LumaAvatar(
                                username = creator.username,
                                avatarKey = creator.avatarKey,
                                avatarData = creator.avatarData,
                                avatarUrl = creator.avatarUrl,
                                size = 42.dp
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
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "@${creator.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = creator.isVerified,
                                onCheckedChange = { next ->
                                    onToggleUserVerified(creator, next)
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Profile Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile?.username ?: "momi.creator",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (profile?.isVerified == true) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Verified",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_assistant_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Ask Momi AI Assistant",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Color scheme and theme",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = onCreateClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddBox,
                        contentDescription = "Create post",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Settings and theme",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
        ) {
            item(key = "profile_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    // Avatar + Stats (Tap avatar to edit profile picture)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            LumaAvatar(
                                username = profile?.username ?: "momi",
                                avatarKey = profile?.avatarKey ?: "avatar_aria",
                                avatarData = profile?.avatarData,
                                avatarUrl = profile?.avatarUrl,
                                size = 76.dp,
                                hasActiveStory = true,
                                onClick = { showEditDialog = true }
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { showEditDialog = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = "Change profile photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileStatColumn(
                                count = ownPosts.size.toString(),
                                label = "posts",
                                onClick = { selectedTab = 0 },
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatColumn(
                                count = MediaAssets.formatCompactCount(profile?.followersCount ?: 0L),
                                label = "followers",
                                testTag = "profile_followers_stat",
                                onClick = { followSheetTab = 0 },
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatColumn(
                                count = MediaAssets.formatCompactCount(profile?.followingCount ?: 0L),
                                label = "following",
                                testTag = "profile_following_stat",
                                onClick = { followSheetTab = 1 },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Name, Category, Bio, Link
                    Text(
                        text = profile?.displayName ?: "Momi Creator",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!profile?.category.isNullOrBlank()) {
                        Text(
                            text = profile?.category ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = profile?.bio ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!profile?.website.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = profile?.website ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showEditDialog = true }
                                .testTag("edit_profile_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Edit profile",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = onShareProfile),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Share profile",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showCreatorsSheet = true }
                                .testTag("discover_creators_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonAdd,
                                contentDescription = "Discover creators",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Momi Pay, Credits, Gifts & Account Perks Card
                    val creditBalance = wallet?.balance ?: 0L
                    val tierName = MomiCreditCatalog.tierLabel(
                        wallet?.accountTier ?: MomiCreditCatalog.TIER_STANDARD
                    )
                    val verifLabel = if (profile?.isVerified == true) {
                        "Verified"
                    } else {
                        MomiCreditCatalog.verificationLabel(
                            wallet?.verificationTier ?: MomiCreditCatalog.VERIFICATION_NONE
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenWallet)
                            .testTag("profile_wallet_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Toll,
                                    contentDescription = "Momi Credits",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOwnerAccount) {
                                        "∞ Unlimited Credits"
                                    } else {
                                        "${MediaAssets.formatCompactCount(creditBalance)} Credits"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$tierName · $verifLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Top up, send gifts & unlock perks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Wallet",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    if (isOwnerAccount && isAdminViewActive) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Owner Admin Console",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .clickable { onToggleAdminViewMode(false) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("switch_to_user_view_button")
                                    ) {
                                        Text(
                                            text = "Switch to User",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { showTeamRolesSheet = true }
                                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                                .testTag("profile_team_roles_chip"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Team Roles",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { showModerationQueueSheet = true }
                                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                                .testTag("profile_safety_queue_chip"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (openReportsCount > 0) "Safety ($openReportsCount)" else "Safety Queue",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (openReportsCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { showAdminVerifySheet = true }
                                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                                .testTag("profile_verify_chip"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Verify Users",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                                .clickable { showPlayReadinessSheet = true }
                                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                                .testTag("profile_play_ads_chip"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Play & Ads",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { showShowcaseManagerSheet = true }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("profile_showcase_accounts_chip"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Starter Showcase Accounts",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "$showcasePostsCount posts · $showcaseStoriesCount stories",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { showAnnouncementSheet = true }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("profile_in_app_announcement_chip"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Campaign,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Broadcast In-App Update & Notice",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "v${monetizationConfig.latestVersionName.ifBlank { BuildConfig.VERSION_NAME }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                val mergeableProfilesCount = remember(allCreators, profile?.userId) {
                                    allCreators.count {
                                        it.userId != profile?.userId &&
                                            it.userId.isNotBlank() &&
                                            !it.userId.startsWith("showcase_")
                                    }
                                }
                                if (mergeableProfilesCount > 0) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .clickable { showMergeLegacySheet = true }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("profile_merge_legacy_chip"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SwapHoriz,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Claim / Merge Old Profile Posts",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "$mergeableProfilesCount found",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isOwnerAccount && !isAdminViewActive) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .clickable { onToggleAdminViewMode(true) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("switch_to_admin_view_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Using Member View · Switch to Admin",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (!isOwnerAccount && currentRole in setOf(MomiRoles.MODERATOR, MomiRoles.EDITOR) && enrolledScopes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Momi ${MomiRoles.labelOf(currentRole)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Enrolled: ${enrolledScopes.joinToString(", ") { ModerationScopes.labelOf(it) }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (canAccessSafetyQueue) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                            .clickable { showModerationQueueSheet = true }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("staff_open_safety_queue_button")
                                    ) {
                                        Text(
                                            text = if (openReportsCount > 0) "Queue ($openReportsCount)" else "Queue",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Story Highlights Row
            item(key = "highlights") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(DefaultHighlights) { highlight ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                            ) {
                                PostMediaImage(
                                    imageKey = highlight.imageKey,
                                    localImagePath = null,
                                    filterTag = "NONE",
                                    contentDescription = highlight.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = highlight.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Tab Strip (Posts / Clips / Saved)
            item(key = "profile_tabs") {
                Column {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            Triple(0, Icons.Filled.GridOn, "Posts"),
                            Triple(1, Icons.Filled.SmartDisplay, "Clips"),
                            Triple(
                                2,
                                if (selectedTab == 2) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                "Saved"
                            )
                        ).forEach { (index, icon, desc) ->
                            val selected = selectedTab == index
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedTab = index }
                                    .testTag("profile_tab_$index"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = desc,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(vertical = 11.dp)
                                        .size(24.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            if (gridPosts.isEmpty()) {
                item(key = "empty_profile_grid") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when (selectedTab) {
                                1 -> "No clips shared yet"
                                2 -> "Nothing saved yet"
                                else -> "Share your first photo"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (selectedTab) {
                                2 -> "Tap the bookmark icon on any feed post to save it here."
                                else -> "Tap + to capture or share a visual moment."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val rows = gridPosts.chunked(3)
                items(rows, key = { row -> "grid_row_${row.first().id}" }) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowItems.forEach { post ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onPostClick(post) }
                            ) {
                                PostMediaImage(
                                    imageKey = post.imageKey,
                                    localImagePath = post.localImagePath,
                                    imageData = post.imageData,
                                    imageUrl = post.imageUrl,
                                    filterTag = post.filterTag,
                                    contentDescription = "Post thumbnail",
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (post.isReel || post.isVideoPost) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Video clip",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        if (post.videoDurationMs > 0L) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = MediaAssets.formatDuration(post.videoDurationMs),
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                } else if (post.allImageFrames.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Collections,
                                            contentDescription = "Multiple photos",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStatColumn(
    count: String,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .let { base -> if (testTag != null) base.testTag(testTag) else base }
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
            .padding(horizontal = 2.dp, vertical = 6.dp)
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShowcaseAccountsManagerSheet(
    showcasePostsCount: Int,
    showcaseStoriesCount: Int,
    showcaseAccounts: List<ShowcaseAccount>,
    allPosts: List<Post>,
    allStories: List<Story>,
    isBusy: Boolean,
    onPublishBurst: () -> Unit,
    onEngageRecent: () -> Unit,
    onRemoveAll: () -> Unit,
    onAuthorizeAccount: (ShowcaseAccount, Boolean) -> Unit,
    onCreateStarter: (String, String, String, String, String, Boolean, String?, (Boolean) -> Unit) -> Unit,
    onUpdatePersonaProfile: (ShowcaseAccount, String, String, String, String, Boolean, String?, (Boolean) -> Unit) -> Unit,
    onDeleteStarter: (String, (Boolean) -> Unit) -> Unit,
    onPublishCustomPost: (ShowcaseAccount, String, String, String, String?, String?, Long, Boolean, (Boolean) -> Unit) -> Unit,
    onPublishCustomStory: (ShowcaseAccount, String, String, String, String?, String?, Long, String, String, (Boolean) -> Unit) -> Unit,
    onUpdatePostCaption: (String, String, (Boolean) -> Unit) -> Unit,
    onDeletePost: (String) -> Unit,
    onDeleteStory: (String, (Boolean) -> Unit) -> Unit,
    onBoostPostMetrics: (Post, ShowcaseAccount, Long, Long, String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmRemove by remember { mutableStateOf(false) }
    var showCreateStarterModal by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<ShowcaseAccount?>(null) }
    var postingAsAccount by remember { mutableStateOf<ShowcaseAccount?>(null) }
    var boostingAsAccount by remember { mutableStateOf<ShowcaseAccount?>(null) }
    var editingShowcasePost by remember { mutableStateOf<Post?>(null) }

    val personas = remember(showcaseAccounts) {
        showcaseAccounts.ifEmpty {
            ShowcaseCatalog.PERSONAS.map { p ->
                ShowcaseAccount(
                    username = p.username,
                    displayName = p.displayName,
                    avatarKey = p.avatarKey,
                    bio = "${p.category} creator in ${p.location}",
                    category = p.category,
                    location = p.location,
                    isVerified = true,
                    isAuthorized = false
                )
            }
        }
    }

    val showcasePosts = remember(allPosts) { allPosts.filter { it.id.startsWith("showcase_") } }
    val showcaseStories = remember(allStories) { allStories.filter { it.id.startsWith("showcase_") } }

    if (showCreateStarterModal) {
        var newHandle by remember { mutableStateOf("") }
        var newDisplayName by remember { mutableStateOf("") }
        var newBio by remember { mutableStateOf("") }
        var newCategory by remember { mutableStateOf("Creator") }
        var newLocation by remember { mutableStateOf("Karachi, Pakistan") }
        var newVerified by remember { mutableStateOf(true) }
        var pickedAvatarPath by remember { mutableStateOf<String?>(null) }
        var creatingStarter by remember { mutableStateOf(false) }

        val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    pickedAvatarPath = withContext(Dispatchers.IO) { MediaAssets.copyPickedImageToInternalStorage(context, uri) }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showCreateStarterModal = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Create New Starter Account",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (pickedAvatarPath != null) "Avatar Photo Selected ✓" else "Pick Avatar Photo (Optional)")
                }
                OutlinedTextField(
                    value = newHandle,
                    onValueChange = { newHandle = it },
                    label = { Text("Username (e.g. zara.studio)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_starter_username_input")
                )
                OutlinedTextField(
                    value = newDisplayName,
                    onValueChange = { newDisplayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_starter_display_name_input")
                )
                OutlinedTextField(
                    value = newBio,
                    onValueChange = { newBio = it },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Category") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newLocation,
                        onValueChange = { newLocation = it },
                        label = { Text("Location") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Verified Badge", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = newVerified, onCheckedChange = { newVerified = it })
                }
                Button(
                    enabled = !creatingStarter && newHandle.trim().length >= 3,
                    onClick = {
                        creatingStarter = true
                        onCreateStarter(
                            newHandle,
                            newDisplayName,
                            newBio,
                            newCategory,
                            newLocation,
                            newVerified,
                            pickedAvatarPath
                        ) { ok ->
                            creatingStarter = false
                            if (ok) showCreateStarterModal = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (creatingStarter) "Creating..." else "Create & Authorize Starter", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    editingAccount?.let { target ->
        var draftName by remember(target.username) { mutableStateOf(target.displayName) }
        var draftBio by remember(target.username) { mutableStateOf(target.bio) }
        var draftCategory by remember(target.username) { mutableStateOf(target.category) }
        var draftLocation by remember(target.username) { mutableStateOf(target.location) }
        var draftVerified by remember(target.username) { mutableStateOf(target.isVerified) }
        var pickedAvatarPath by remember(target.username) { mutableStateOf<String?>(null) }
        var confirmDeleteStarter by remember(target.username) { mutableStateOf(false) }
        var savingProfile by remember { mutableStateOf(false) }

        val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    pickedAvatarPath = withContext(Dispatchers.IO) { MediaAssets.copyPickedImageToInternalStorage(context, uri) }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { editingAccount = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LumaAvatar(
                        username = target.username,
                        avatarKey = target.avatarKey,
                        avatarUrl = target.avatarUrl,
                        size = 52.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit @${target.username}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (pickedAvatarPath != null) "New Avatar Ready ✓" else "Change Avatar Photo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftBio,
                    onValueChange = { draftBio = it },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftCategory,
                        onValueChange = { draftCategory = it },
                        label = { Text("Category") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draftLocation,
                        onValueChange = { draftLocation = it },
                        label = { Text("Location") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Verified Creator Badge", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = draftVerified, onCheckedChange = { draftVerified = it })
                }
                Button(
                    enabled = !savingProfile,
                    onClick = {
                        savingProfile = true
                        onUpdatePersonaProfile(
                            target,
                            draftName,
                            draftBio,
                            draftCategory,
                            draftLocation,
                            draftVerified,
                            pickedAvatarPath
                        ) { ok ->
                            savingProfile = false
                            if (ok) editingAccount = null
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (savingProfile) "Saving..." else "Save Starter Profile", fontWeight = FontWeight.Bold)
                }
                if (!confirmDeleteStarter) {
                    OutlinedButton(
                        enabled = !savingProfile,
                        onClick = { confirmDeleteStarter = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text("Remove Starter Account", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        enabled = !savingProfile,
                        onClick = {
                            savingProfile = true
                            onDeleteStarter(target.username) { ok ->
                                savingProfile = false
                                if (ok) editingAccount = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text("Confirm Remove @${target.username}", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    editingShowcasePost?.let { targetPost ->
        var draftCaption by remember(targetPost.id) { mutableStateOf(targetPost.caption) }
        var savingCaption by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { editingShowcasePost = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Edit @${targetPost.authorUsername}'s Post",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = draftCaption,
                    onValueChange = { draftCaption = it },
                    label = { Text("Post Caption (#hashtags & @mentions supported)") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !savingCaption,
                    onClick = {
                        savingCaption = true
                        onUpdatePostCaption(targetPost.id, draftCaption) { ok ->
                            savingCaption = false
                            if (ok) editingShowcasePost = null
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (savingCaption) "Updating..." else "Save Post Caption", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    postingAsAccount?.let { author ->
        var publishMode by remember(author.username) { mutableStateOf("POST") } // POST | VIDEO | STORY
        var caption by remember(author.username) { mutableStateOf("") }
        var mediaType by remember(author.username) { mutableStateOf("IMAGE") }
        var pickedImagePath by remember(author.username) { mutableStateOf<String?>(null) }
        var pickedVideoPath by remember(author.username) { mutableStateOf<String?>(null) }
        var videoDurationMs by remember(author.username) { mutableStateOf(0L) }
        var storyBgColorKey by remember(author.username) { mutableStateOf("peach") }
        var storyTextOverlay by remember(author.username) { mutableStateOf("") }
        var imageKey by remember(author.username) { mutableStateOf("img_post_coastal") }
        var shareAsClip by remember(author.username) { mutableStateOf(false) }
        var publishing by remember { mutableStateOf(false) }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { MediaAssets.copyPickedImageToInternalStorage(context, uri) }
                    if (saved != null) {
                        pickedImagePath = saved
                        if (publishMode == "POST") {
                            pickedVideoPath = null
                            videoDurationMs = 0L
                            mediaType = "IMAGE"
                        }
                    }
                }
            }
        }
        val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val extracted = withContext(Dispatchers.IO) { MediaAssets.copyPickedVideoToInternalStorage(context, uri) }
                    if (extracted != null) {
                        pickedVideoPath = extracted.localVideoPath
                        if (pickedImagePath == null) pickedImagePath = extracted.thumbnailPath
                        videoDurationMs = extracted.durationMs.coerceIn(0L, MediaAssets.MAX_POST_VIDEO_DURATION_MS)
                        mediaType = "VIDEO"
                        if (publishMode == "POST") shareAsClip = true
                    }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { postingAsAccount = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Publish as @${author.username}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("POST" to "Photo Post", "VIDEO" to "Video (80m)", "STORY" to "24h Story").forEach { (key, label) ->
                        val selected = publishMode == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    publishMode = key
                                    if (key == "VIDEO") {
                                        mediaType = "VIDEO"
                                        shareAsClip = true
                                    } else if (key == "POST" && pickedVideoPath == null) {
                                        mediaType = "IMAGE"
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = when {
                                publishMode == "VIDEO" && pickedImagePath != null -> "Cover Thumbnail ✓"
                                publishMode == "VIDEO" -> "Pick Cover Photo"
                                pickedImagePath != null -> "Photo Ready ✓"
                                else -> "Pick Photo"
                            },
                            maxLines = 1
                        )
                    }
                    if (publishMode != "POST" || pickedVideoPath != null) {
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (pickedVideoPath != null) "Video Ready (${MediaAssets.formatDuration(videoDurationMs)})" else "Pick Video",
                                maxLines = 1
                            )
                        }
                    }
                }

                if (publishMode != "POST" || pickedVideoPath != null) {
                    VideoNormalizationInfoTooltip(
                        testTag = "showcase_video_normalization_tooltip"
                    )
                }

                if (publishMode == "STORY") {
                    OutlinedTextField(
                        value = storyTextOverlay,
                        onValueChange = { storyTextOverlay = it },
                        label = { Text("Story Text Overlay (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("peach", "ocean", "berry", "emerald", "midnight"), key = { it }) { bg ->
                            val selected = storyBgColorKey == bg
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { storyBgColorKey = bg }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = bg.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption (#hashtags & @mentions supported)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (publishMode != "STORY") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Publish as Momi Clip", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = shareAsClip, onCheckedChange = { shareAsClip = it })
                    }
                }
                Button(
                    enabled = !publishing && (publishMode != "VIDEO" || pickedVideoPath != null),
                    onClick = {
                        publishing = true
                        if (publishMode == "STORY") {
                            onPublishCustomStory(
                                author,
                                caption,
                                if (pickedVideoPath != null) "VIDEO" else "IMAGE",
                                imageKey,
                                pickedImagePath,
                                pickedVideoPath,
                                videoDurationMs,
                                if (pickedImagePath == null && pickedVideoPath == null) storyBgColorKey else "",
                                storyTextOverlay
                            ) { ok ->
                                publishing = false
                                if (ok) postingAsAccount = null
                            }
                        } else {
                            val effectiveMediaType = if (pickedVideoPath != null) "VIDEO" else "IMAGE"
                            onPublishCustomPost(
                                author,
                                caption,
                                effectiveMediaType,
                                imageKey,
                                pickedImagePath,
                                pickedVideoPath,
                                videoDurationMs,
                                shareAsClip || effectiveMediaType == "VIDEO"
                            ) { ok ->
                                publishing = false
                                if (ok) postingAsAccount = null
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (publishing) "Publishing..." else when (publishMode) {
                            "STORY" -> "Publish 24h Story as @${author.username}"
                            "VIDEO" -> "Publish Video as @${author.username}"
                            else -> "Publish Post as @${author.username}"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    boostingAsAccount?.let { starter ->
        val candidatePosts = remember(allPosts) { allPosts.take(15) }
        var selectedPost by remember(candidatePosts) { mutableStateOf(candidatePosts.firstOrNull()) }
        var addLikes by remember { mutableStateOf("10") }
        var addViews by remember { mutableStateOf("120") }
        var commentText by remember { mutableStateOf("") }
        var savingBoost by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { boostingAsAccount = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Engage Post as @${starter.username}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (candidatePosts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(candidatePosts, key = { "boost_pick_${it.id}" }) { post ->
                            val active = selectedPost?.id == post.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { selectedPost = post }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "@${post.authorUsername}: ${post.caption.take(18)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addLikes,
                        onValueChange = { addLikes = it.filter(Char::isDigit).take(4) },
                        label = { Text("+ Likes") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = addViews,
                        onValueChange = { addViews = it.filter(Char::isDigit).take(5) },
                        label = { Text("+ Views") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text("Optional comment as @${starter.username}") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !savingBoost && selectedPost != null,
                    onClick = {
                        val targetPost = selectedPost ?: return@Button
                        savingBoost = true
                        onBoostPostMetrics(
                            targetPost,
                            starter,
                            addLikes.toLongOrNull() ?: 0L,
                            addViews.toLongOrNull() ?: 0L,
                            commentText
                        ) { ok ->
                            savingBoost = false
                            if (ok) boostingAsAccount = null
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (savingBoost) "Applying..." else "Apply Likes, Views & Comment", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Starter Showcase Control",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { showCreateStarterModal = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 40.dp).testTag("create_starter_account_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Starter", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Complete Admin authority: create or edit starter accounts & avatars, publish photos, 80-min videos + covers, 24h stories, or edit/delete any starter content.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Active Starter Feed Footprint",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$showcasePostsCount showcase posts · $showcaseStoriesCount active stories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "${personas.count { it.isAuthorized }}/${personas.size} authorized",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPublishBurst,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("showcase_burst_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isBusy) "Working..." else "Publish 4 Starter Posts", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onEngageRecent,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("showcase_engage_button")
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Engage Recent Posts", fontWeight = FontWeight.Bold)
                    }

                    if (!confirmRemove) {
                        OutlinedButton(
                            onClick = { confirmRemove = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("showcase_remove_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Remove All Starter Content", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                confirmRemove = false
                                onRemoveAll()
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("showcase_confirm_remove_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Confirm Delete All", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Manage Showcase Starters",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            items(personas, key = { it.username }) { persona ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LumaAvatar(
                                username = persona.username,
                                avatarKey = persona.avatarKey,
                                avatarUrl = persona.avatarUrl,
                                size = 42.dp,
                                hasActiveStory = true
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "@${persona.username}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (persona.isVerified) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Verified persona",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${persona.displayName} · ${persona.category} · ${persona.location}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = persona.isAuthorized,
                                onCheckedChange = { checked -> onAuthorizeAccount(persona, checked) },
                                modifier = Modifier.testTag("authorize_starter_${persona.username}")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { editingAccount = persona },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Profile", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                enabled = persona.isAuthorized && !isBusy,
                                onClick = { postingAsAccount = persona },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                            ) {
                                Text("Post / Story", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                enabled = persona.isAuthorized && !isBusy,
                                onClick = { boostingAsAccount = persona },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                            ) {
                                Text("Likes/Views", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (showcasePosts.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Manage Starter Posts (${showcasePosts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(showcasePosts.take(20), key = { "manage_sc_post_${it.id}" }) { post ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${post.authorUsername} · ${if (post.isVideoPost) "Video" else "Photo"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = post.caption.ifBlank { "(No caption)" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { editingShowcasePost = post }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit starter post", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDeletePost(post.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete starter post", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (showcaseStories.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Manage Starter 24h Stories (${showcaseStories.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(showcaseStories, key = { "manage_sc_story_${it.id}" }) { story ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${story.username} · 24h Story",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = story.textOverlay.ifBlank { story.caption }.ifBlank { "Visual story" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteStory(story.id) {} }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete starter story", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InAppAnnouncementSheet(
    currentConfig: AdMonetizationConfig,
    isSaving: Boolean,
    onPublish: (title: String, body: String, latestVersionName: String, releaseNotes: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(currentConfig) { mutableStateOf(currentConfig.announcementTitle) }
    var body by remember(currentConfig) { mutableStateOf(currentConfig.announcementBody) }
    var latestVersion by remember(currentConfig) { mutableStateOf(currentConfig.latestVersionName.ifBlank { BuildConfig.VERSION_NAME.ifBlank { "2.3" } }) }
    var releaseNotes by remember(currentConfig) { mutableStateOf(currentConfig.releaseNotes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "In-App Announcement & Update Notice",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Broadcast release notes and announcements inside Android & Web notifications + Home banner without asking members to redownload an APK.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Announcement Title") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_title_input")
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Announcement Message") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_body_input")
            )
            OutlinedTextField(
                value = latestVersion,
                onValueChange = { latestVersion = it },
                label = { Text("Release Label (e.g. 2.3)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = releaseNotes,
                onValueChange = { releaseNotes = it },
                label = { Text("What's New / Release Notes") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = !isSaving,
                onClick = { onPublish(title, body, latestVersion, releaseNotes) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("publish_announcement_button")
            ) {
                Text(if (isSaving) "Publishing..." else "Broadcast Inside App", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MergeLegacyProfileSheet(
    ownerProfile: UserProfile,
    allCreators: List<UserProfile>,
    allPosts: List<Post>,
    isBusy: Boolean,
    onMerge: (UserProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val candidates = remember(allCreators, allPosts, ownerProfile.userId) {
        allCreators
            .filter {
                it.userId != ownerProfile.userId &&
                    it.userId.isNotBlank() &&
                    !it.userId.startsWith("showcase_")
            }
            .sortedByDescending { creator ->
                allPosts.count { it.userId == creator.userId && !it.id.startsWith("showcase_") }
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Claim / Merge Old Profile into @${ownerProfile.username}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Move all posts, stories, comments, and followers from an older UID profile (for example user.nMyAI9) into your current @${ownerProfile.username} profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (candidates.isEmpty()) {
                Text(
                    text = "No separate legacy profiles found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(candidates, key = { it.userId }) { candidate ->
                        val postCount = allPosts.count { it.userId == candidate.userId && !it.id.startsWith("showcase_") }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LumaAvatar(
                                    username = candidate.username,
                                    avatarKey = candidate.avatarKey,
                                    size = 40.dp,
                                    avatarData = candidate.avatarData,
                                    avatarUrl = candidate.avatarUrl
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${candidate.username}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$postCount posts · ${candidate.followersCount} followers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    enabled = !isBusy,
                                    onClick = { onMerge(candidate) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text(if (isBusy) "Merging..." else "Merge", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
