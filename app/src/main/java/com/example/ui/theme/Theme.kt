package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemePreference {
    SYSTEM, LIGHT, DARK
}

enum class AppColorScheme(
    val displayName: String,
    val subtitle: String,
    val gradientColors: List<Color>
) {
    WHITE_GREY(
        displayName = "White + Grey",
        subtitle = "Crisp Minimal Studio",
        gradientColors = WhiteGreyGradientColors
    ),
    EMERALD_MAROON(
        displayName = "Emerald Green + Maroon",
        subtitle = "Deep Emerald & Rich Maroon",
        gradientColors = EmeraldMaroonGradientColors
    ),
    GOLD_EMERALD(
        displayName = "Gold + Emerald Green",
        subtitle = "Warm Gold & Deep Emerald",
        gradientColors = GoldEmeraldGradientColors
    )
}

val LocalMomiBrandGradient = staticCompositionLocalOf { EmeraldMaroonGradientColors }

object AppearancePrefs {
    private const val PREFS_NAME = "momi_appearance_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_COLOR_SCHEME = "color_scheme"
    private const val KEY_ADMIN_VIEW_MODE = "owner_admin_view_mode"
    private const val KEY_AUTO_SIGN_IN = "stay_signed_in_auto"
    private const val KEY_NOTIFICATION_SOUNDS = "notification_sounds_enabled"
    private const val KEY_NOTIF_PERM_PROMPTED = "notification_permission_prompted"
    private const val KEY_SUPA_ACCESS_TOKEN = "supabase_access_token"
    private const val KEY_SUPA_REFRESH_TOKEN = "supabase_refresh_token"
    private const val KEY_SUPA_USER_ID = "supabase_user_id"
    private const val KEY_SUPA_EMAIL = "supabase_email"
    private const val KEY_SUPA_PHONE = "supabase_phone"
    private const val KEY_SUPA_DISPLAY_NAME = "supabase_display_name"
    private const val KEY_SUPA_AVATAR_URL = "supabase_avatar_url"
    private const val KEY_USER_GEMINI_API_KEY = "user_gemini_api_key"
    private const val KEY_CACHED_PROFILE_PREFIX = "cached_profile_json_"
    private const val KEY_AVATAR_REMOVED_PREFIX = "avatar_explicitly_removed_"
    private const val KEY_CACHED_FEED_POSTS = "cached_feed_posts_json"
    private const val KEY_PKR_PAYMENT_CONFIG_JSON = "pkr_payment_config_json"
    private const val KEY_VIDEO_RESUME_PREFIX = "video_resume_ms_"
    private const val KEY_BOOKMARKED_POST_IDS_PREFIX = "cached_bookmarked_post_ids_"

    fun saveBookmarkedPostIds(context: Context, userId: String, postIds: Set<String>) {
        if (userId.isBlank()) return
        val arr = org.json.JSONArray()
        postIds.asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .forEach { arr.put(it) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_BOOKMARKED_POST_IDS_PREFIX$userId", arr.toString())
            .apply()
    }

    fun loadBookmarkedPostIds(context: Context, userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_BOOKMARKED_POST_IDS_PREFIX$userId", null)
            ?.takeIf { it.isNotBlank() }
            ?: return emptySet()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildSet(arr.length()) {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotBlank() && id != "null") add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun savePkrPaymentConfig(context: Context, config: com.example.data.model.PkrPaymentConfig) {
        val json = org.json.JSONObject().apply {
            put("accountTitle", config.accountTitle)
            put("methodLabel", config.methodLabel)
            put("accountNumber", config.accountNumber)
            put("pkrPerCredit", config.pkrPerCredit)
        }.toString()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PKR_PAYMENT_CONFIG_JSON, json)
            .apply()
    }

    fun loadPkrPaymentConfig(context: Context): com.example.data.model.PkrPaymentConfig {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PKR_PAYMENT_CONFIG_JSON, null)
            ?.takeIf { it.isNotBlank() }
            ?: return com.example.data.model.PkrPaymentConfig()
        return runCatching {
            val o = org.json.JSONObject(raw)
            com.example.data.model.PkrPaymentConfig(
                accountTitle = o.optString("accountTitle").ifBlank { "Syed Ali" },
                methodLabel = o.optString("methodLabel").ifBlank { "JazzCash / EasyPaisa / Bank IBAN" },
                accountNumber = o.optString("accountNumber").ifBlank { "0300-0000000" },
                pkrPerCredit = o.optLong("pkrPerCredit", 0L).coerceAtLeast(0L)
            )
        }.getOrDefault(com.example.data.model.PkrPaymentConfig())
    }

    fun isAvatarExplicitlyRemoved(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("$KEY_AVATAR_REMOVED_PREFIX$userId", false)
    }

    fun setAvatarExplicitlyRemoved(context: Context, userId: String, removed: Boolean) {
        if (userId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$KEY_AVATAR_REMOVED_PREFIX$userId", removed)
            .apply()
    }

    fun saveVideoResumePosition(context: Context, mediaId: String, positionMs: Long) {
        if (mediaId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong("$KEY_VIDEO_RESUME_PREFIX$mediaId", positionMs.coerceAtLeast(0L))
            .apply()
    }

    fun loadVideoResumePosition(context: Context, mediaId: String): Long {
        if (mediaId.isBlank()) return 0L
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("$KEY_VIDEO_RESUME_PREFIX$mediaId", 0L)
            .coerceAtLeast(0L)
    }

    fun loadThemePreference(context: Context): ThemePreference {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, ThemePreference.SYSTEM.name)
        return runCatching { ThemePreference.valueOf(raw ?: ThemePreference.SYSTEM.name) }
            .getOrDefault(ThemePreference.SYSTEM)
    }

    fun saveThemePreference(context: Context, preference: ThemePreference) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, preference.name)
            .apply()
    }

    fun loadColorScheme(context: Context): AppColorScheme {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_COLOR_SCHEME, AppColorScheme.EMERALD_MAROON.name)
            ?.trim()
            .orEmpty()
        return when (raw) {
            "WHITE_GREY" -> AppColorScheme.WHITE_GREY
            "EMERALD_MAROON", "SILK_MAROON" -> AppColorScheme.EMERALD_MAROON
            "GOLD_EMERALD", "EMERALD_GOLD" -> AppColorScheme.GOLD_EMERALD
            else -> AppColorScheme.EMERALD_MAROON
        }
    }

    fun saveColorScheme(context: Context, scheme: AppColorScheme) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COLOR_SCHEME, scheme.name)
            .apply()
    }

    fun loadAdminViewMode(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ADMIN_VIEW_MODE, true)
    }

    fun saveAdminViewMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ADMIN_VIEW_MODE, enabled)
            .apply()
    }

    fun isAutoSignInEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SIGN_IN, true)
    }

    fun setAutoSignInEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_SIGN_IN, enabled)
            .apply()
    }

    fun isNotificationSoundsEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIFICATION_SOUNDS, true)
    }

    fun setNotificationSoundsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIFICATION_SOUNDS, enabled)
            .apply()
    }

    fun hasPromptedNotificationPermission(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIF_PERM_PROMPTED, false)
    }

    fun markNotificationPermissionPrompted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIF_PERM_PROMPTED, true)
            .apply()
    }

    fun loadUserGeminiApiKey(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_GEMINI_API_KEY, "")
            .orEmpty()
            .trim()
    }

    fun saveUserGeminiApiKey(context: Context, apiKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_GEMINI_API_KEY, apiKey.trim())
            .apply()
    }

    fun saveCachedProfileJson(context: Context, userId: String, profileJson: String) {
        if (userId.isBlank() || profileJson.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("$KEY_CACHED_PROFILE_PREFIX$userId", profileJson)
            .apply()
    }

    fun loadCachedProfileJson(context: Context, userId: String): String? {
        if (userId.isBlank()) return null
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_CACHED_PROFILE_PREFIX$userId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun saveCachedFeedPostsJson(context: Context, postsJson: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CACHED_FEED_POSTS, postsJson)
            .apply()
    }

    fun loadCachedFeedPostsJson(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CACHED_FEED_POSTS, null)
            ?.takeIf { it.isNotBlank() }
    }

    fun saveSupabaseSession(
        context: Context,
        accessToken: String,
        refreshToken: String,
        userId: String,
        email: String?,
        displayName: String? = null,
        avatarUrl: String? = null,
        phone: String? = null
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUPA_ACCESS_TOKEN, accessToken)
            .putString(KEY_SUPA_REFRESH_TOKEN, refreshToken)
            .putString(KEY_SUPA_USER_ID, userId)
            .putString(KEY_SUPA_EMAIL, email)
            .putString(KEY_SUPA_PHONE, phone)
            .putString(KEY_SUPA_DISPLAY_NAME, displayName)
            .putString(KEY_SUPA_AVATAR_URL, avatarUrl)
            .apply()
    }

    fun loadSupabaseSessionRaw(context: Context): List<String?>? {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val access = prefs.getString(KEY_SUPA_ACCESS_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
            val userId = prefs.getString(KEY_SUPA_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
            val refresh = prefs.getString(KEY_SUPA_REFRESH_TOKEN, null).orEmpty()
            val email = prefs.getString(KEY_SUPA_EMAIL, null)
            val displayName = prefs.getString(KEY_SUPA_DISPLAY_NAME, null)
            val avatarUrl = prefs.getString(KEY_SUPA_AVATAR_URL, null)
            val phone = prefs.getString(KEY_SUPA_PHONE, null)
            listOf(access, refresh, userId, email, displayName, avatarUrl, phone)
        }.getOrNull()
    }

    fun loadSavedSupabaseSession(context: Context): com.example.data.supabase.SupabaseAuthSession? {
        val parts = loadSupabaseSessionRaw(context) ?: return null
        return com.example.data.supabase.SupabaseAuthSession(
            accessToken = parts[0].orEmpty(),
            refreshToken = parts[1].orEmpty(),
            userId = parts[2].orEmpty(),
            email = parts[3],
            displayName = parts.getOrNull(4),
            avatarUrl = parts.getOrNull(5),
            phone = parts.getOrNull(6)
        )
    }

    fun restoreSupabaseSession(context: Context): com.example.data.supabase.SupabaseAuthSession? {
        val session = loadSavedSupabaseSession(context) ?: return null
        com.example.data.supabase.MomiSupabaseClient.activeSession = session
        return session
    }

    fun clearSupabaseSession(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_SUPA_ACCESS_TOKEN)
            .remove(KEY_SUPA_REFRESH_TOKEN)
            .remove(KEY_SUPA_USER_ID)
            .remove(KEY_SUPA_EMAIL)
            .remove(KEY_SUPA_PHONE)
            .remove(KEY_SUPA_DISPLAY_NAME)
            .remove(KEY_SUPA_AVATAR_URL)
            .apply()
    }
}

private val WhiteGreyDarkColorScheme = darkColorScheme(
    primary = WhiteGreyPrimaryBright,
    onPrimary = Color(0xFF111827),
    primaryContainer = Color(0xFF374151),
    onPrimaryContainer = Color(0xFFF9FAFB),
    secondary = WhiteGreySecondaryBright,
    onSecondary = Color(0xFF111827),
    secondaryContainer = Color(0xFF21242B),
    onSecondaryContainer = Color(0xFFE5E7EB),
    tertiary = Color(0xFFD1D5DB),
    onTertiary = Color(0xFF111827),
    background = Color(0xFF101114),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF17191D),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF252830),
    onSurfaceVariant = Color(0xFFB3B8C4),
    outline = Color(0xFF3A3F4B),
    outlineVariant = Color(0xFF2D313B)
)

private val WhiteGreyLightColorScheme = lightColorScheme(
    primary = WhiteGreyPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E7EB),
    onPrimaryContainer = Color(0xFF111827),
    secondary = WhiteGreySecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3F4F6),
    onSecondaryContainer = Color(0xFF1F2937),
    tertiary = Color(0xFF374151),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF1F3F5),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Color(0xFFE5E7EB)
)

private val EmeraldMaroonDarkColorScheme = darkColorScheme(
    primary = EmeraldGreenBright,
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = MaroonAccentBright,
    onSecondary = Color(0xFF2B0410),
    secondaryContainer = Color(0xFF3B0D1D),
    onSecondaryContainer = Color(0xFFFFE4E6),
    tertiary = MaroonAccentBright,
    onTertiary = Color.White,
    background = Color(0xFF06110E),
    onBackground = Color(0xFFECFDF5),
    surface = Color(0xFF0C1A16),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF142822),
    onSurfaceVariant = Color(0xFFA7C4BA),
    outline = Color(0xFF223F36),
    outlineVariant = Color(0xFF1D352E)
)

private val EmeraldMaroonLightColorScheme = lightColorScheme(
    primary = EmeraldGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = MaroonAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4E6),
    onSecondaryContainer = Color(0xFF4C0519),
    tertiary = MaroonAccent,
    onTertiary = Color.White,
    background = Color(0xFFF8FBF9),
    onBackground = Color(0xFF0E211B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E211B),
    surfaceVariant = Color(0xFFECF3EF),
    onSurfaceVariant = Color(0xFF446158),
    outline = Color(0xFFCFE0D8),
    outlineVariant = Color(0xFFD9E6DF)
)

private val GoldEmeraldDarkColorScheme = darkColorScheme(
    primary = GoldBright,
    onPrimary = Color(0xFF261900),
    primaryContainer = Color(0xFF4B3200),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = EmeraldBright,
    onSecondary = Color(0xFF032623),
    secondaryContainer = Color(0xFF0F3F3A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = EmeraldBright,
    onTertiary = Color(0xFF032623),
    background = Color(0xFF081210),
    onBackground = Color(0xFFF4F7F2),
    surface = Color(0xFF0F1C19),
    onSurface = Color(0xFFF4F7F2),
    surfaceVariant = Color(0xFF182B27),
    onSurfaceVariant = Color(0xFFA8C2BA),
    outline = Color(0xFF2A423B),
    outlineVariant = Color(0xFF223832)
)

private val GoldEmeraldLightColorScheme = lightColorScheme(
    primary = GoldAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = EmeraldPrimary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF0B4641),
    tertiary = EmeraldPrimary,
    onTertiary = Color.White,
    background = Color(0xFFFAF9F4),
    onBackground = Color(0xFF14211D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14211D),
    surfaceVariant = Color(0xFFF2EFE5),
    onSurfaceVariant = Color(0xFF4F5E58),
    outline = Color(0xFFDCD8CA),
    outlineVariant = Color(0xFFE5E1D4)
)

private fun resolveColorScheme(
    appColorScheme: AppColorScheme,
    darkTheme: Boolean
): ColorScheme = when (appColorScheme) {
    AppColorScheme.WHITE_GREY -> if (darkTheme) WhiteGreyDarkColorScheme else WhiteGreyLightColorScheme
    AppColorScheme.EMERALD_MAROON -> if (darkTheme) EmeraldMaroonDarkColorScheme else EmeraldMaroonLightColorScheme
    AppColorScheme.GOLD_EMERALD -> if (darkTheme) GoldEmeraldDarkColorScheme else GoldEmeraldLightColorScheme
}

fun resolveThemeIsDark(
    themePreference: ThemePreference,
    systemInDarkTheme: Boolean
): Boolean = when (themePreference) {
    ThemePreference.SYSTEM -> systemInDarkTheme
    ThemePreference.LIGHT -> false
    ThemePreference.DARK -> true
}

fun nextQuickThemePreference(
    currentPreference: ThemePreference,
    systemInDarkTheme: Boolean
): ThemePreference {
    val currentlyDark = resolveThemeIsDark(currentPreference, systemInDarkTheme)
    return if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun rememberAnimatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 280, easing = FastOutSlowInEasing)
    val primary by animateColorAsState(target.primary, spec, label = "theme_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "theme_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "theme_primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "theme_onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "theme_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "theme_onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "theme_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "theme_onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "theme_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "theme_onTertiary")
    val background by animateColorAsState(target.background, spec, label = "theme_background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "theme_onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "theme_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "theme_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "theme_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "theme_onSurfaceVariant")
    val outline by animateColorAsState(target.outline, spec, label = "theme_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "theme_outlineVariant")
    val error by animateColorAsState(target.error, spec, label = "theme_error")
    val onError by animateColorAsState(target.onError, spec, label = "theme_onError")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError
    )
}

@Composable
fun LumaTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    appColorScheme: AppColorScheme = AppColorScheme.EMERALD_MAROON,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = resolveThemeIsDark(themePreference, systemDark)
    val animatedColorScheme = rememberAnimatedColorScheme(
        resolveColorScheme(appColorScheme, darkTheme)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalMomiBrandGradient provides appColorScheme.gradientColors
    ) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = LumaTypography,
            content = content
        )
    }
}
