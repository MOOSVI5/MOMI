package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Gravity
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.data.model.AdMonetizationConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MomiAdDiagnostics(
    val sdkInitialized: Boolean = false,
    val admobStatus: String = "Initializing...",
    val bannerStatus: String = "Standby",
    val mrecStatus: String = "Standby",
    val interstitialStatus: String = "Standby"
)

object MomiAdSession {
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _diagnostics = MutableStateFlow(MomiAdDiagnostics())
    val diagnostics: StateFlow<MomiAdDiagnostics> = _diagnostics.asStateFlow()

    fun markInitialized(source: String = "AdMob SDK ready") {
        _isInitialized.value = true
        _diagnostics.update { it.copy(sdkInitialized = true, admobStatus = source) }
    }

    fun updateAdMob(status: String) {
        _diagnostics.update { it.copy(admobStatus = status) }
    }

    fun updateMrec(status: String) {
        _diagnostics.update { it.copy(mrecStatus = status) }
    }

    fun updateBanner(status: String) {
        _diagnostics.update { it.copy(bannerStatus = status) }
    }

    fun updateInterstitial(status: String) {
        _diagnostics.update { it.copy(interstitialStatus = status) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveAdMobBannerUnitId(config: AdMonetizationConfig): String =
    config.admobBannerUnitId.trim().ifBlank { BuildConfig.ADMOB_BANNER_UNIT_ID }

private fun resolveAdMobMrecUnitId(config: AdMonetizationConfig): String =
    config.admobMrecUnitId.trim().ifBlank { BuildConfig.ADMOB_MREC_UNIT_ID }

private fun resolveAdMobInterstitialUnitId(config: AdMonetizationConfig): String =
    config.admobInterstitialUnitId.trim().ifBlank { BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID }

@Composable
private fun CollapsibleMeasuredAdWrapper(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier.alpha(if (isVisible) 1f else 0f)
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        val height = if (isVisible) (placeables.maxOfOrNull { it.height } ?: 0) else 0
        layout(width, height) {
            if (isVisible) {
                placeables.forEach { it.placeRelative(0, 0) }
            }
        }
    }
}

@Composable
private fun SponsoredHeaderRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Campaign,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "Sponsored",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

private fun disposeAdMobContainer(container: FrameLayout) {
    for (i in container.childCount - 1 downTo 0) {
        val child = container.getChildAt(i)
        if (child is AdView) {
            runCatching { child.destroy() }
        }
    }
    runCatching { container.removeAllViews() }
}

object MomiInterstitialController {
    private const val MIN_COOLDOWN_MS = 4 * 60_000L

    @Volatile private var lastShownAtMs = 0L
    @Volatile private var isAdMobLoading = false
    private var cachedAdMob: InterstitialAd? = null

    fun preload(
        context: Context,
        config: AdMonetizationConfig = AdMonetizationConfig()
    ) {
        val appContext = context.applicationContext
        if (!config.admobEnabled) return
        if (cachedAdMob != null || isAdMobLoading) return
        val unitId = resolveAdMobInterstitialUnitId(config)
        if (unitId.isBlank()) return

        isAdMobLoading = true
        MomiAdSession.updateInterstitial("Loading AdMob...")
        runCatching {
            InterstitialAd.load(
                appContext,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isAdMobLoading = false
                        cachedAdMob = ad
                        MomiAdSession.updateInterstitial("AdMob Ready")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isAdMobLoading = false
                        cachedAdMob = null
                        MomiAdSession.updateInterstitial("AdMob no fill (${error.code})")
                    }
                }
            )
        }.onFailure {
            isAdMobLoading = false
        }
    }

    fun maybeShowOnMilestone(
        context: Context,
        config: AdMonetizationConfig = AdMonetizationConfig()
    ): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastShownAtMs < MIN_COOLDOWN_MS) return false

        val activity = context.findActivity()
        val adMobAd = cachedAdMob
        if (config.admobEnabled && adMobAd != null && activity != null) {
            lastShownAtMs = now
            cachedAdMob = null
            runCatching { adMobAd.show(activity) }
            preload(context, config)
            return true
        }

        preload(context, config)
        return false
    }
}

@Composable
fun MomiInlineFeedAdCard(
    slotIndex: Int = 0,
    monetizationConfig: AdMonetizationConfig = AdMonetizationConfig(),
    modifier: Modifier = Modifier
) {
    val sdkReady by MomiAdSession.isInitialized.collectAsState()
    val admobUnitId = remember(monetizationConfig) { resolveAdMobMrecUnitId(monetizationConfig) }
    var failed by remember(monetizationConfig.admobEnabled, admobUnitId, slotIndex) {
        mutableStateOf(!monetizationConfig.admobEnabled || admobUnitId.isBlank())
    }

    if (!sdkReady || failed) return

    AdMobSponsoredCard(
        unitId = admobUnitId,
        adSize = AdSize.MEDIUM_RECTANGLE,
        widthDp = 300,
        heightDp = 250,
        onFailedToFill = { failed = true },
        modifier = modifier
    )
}

@Composable
private fun AdMobSponsoredCard(
    unitId: String,
    adSize: AdSize,
    widthDp: Int,
    heightDp: Int,
    onFailedToFill: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoaded by remember(unitId) { mutableStateOf(false) }

    CollapsibleMeasuredAdWrapper(
        isVisible = isLoaded,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .testTag("home_feed_ad_card")
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp)
                    ),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SponsoredHeaderRow(label = "Partner Showcase")
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(widthDp.dp)
                            .height(heightDp.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).apply {
                                    MomiAdSession.updateMrec("Requesting AdMob 300x250...")
                                    val adView = runCatching {
                                        AdView(ctx).apply {
                                            setAdSize(adSize)
                                            adUnitId = unitId
                                            adListener = object : AdListener() {
                                                override fun onAdLoaded() {
                                                    isLoaded = true
                                                    MomiAdSession.updateMrec("AdMob MREC loaded (300x250)")
                                                }

                                                override fun onAdFailedToLoad(error: LoadAdError) {
                                                    isLoaded = false
                                                    MomiAdSession.updateMrec("MREC no fill (${error.code})")
                                                    onFailedToFill()
                                                }
                                            }
                                        }
                                    }.getOrElse { err ->
                                        MomiAdSession.updateMrec("Init error: ${err.message ?: "webview"}")
                                        post { onFailedToFill() }
                                        return@apply
                                    }
                                    addView(
                                        adView,
                                        FrameLayout.LayoutParams(
                                            FrameLayout.LayoutParams.WRAP_CONTENT,
                                            FrameLayout.LayoutParams.WRAP_CONTENT,
                                            Gravity.CENTER
                                        )
                                    )
                                    post {
                                        runCatching { adView.loadAd(AdRequest.Builder().build()) }
                                            .onFailure {
                                                MomiAdSession.updateMrec("Error: ${it.message}")
                                                onFailedToFill()
                                            }
                                    }
                                }
                            },
                            onRelease = { container -> disposeAdMobContainer(container) },
                            modifier = Modifier
                                .width(widthDp.dp)
                                .height(heightDp.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun MomiAnchoredExploreBanner(
    monetizationConfig: AdMonetizationConfig = AdMonetizationConfig(),
    modifier: Modifier = Modifier
) {
    val sdkReady by MomiAdSession.isInitialized.collectAsState()
    val admobUnitId = remember(monetizationConfig) { resolveAdMobBannerUnitId(monetizationConfig) }
    var failed by remember(monetizationConfig.admobEnabled, admobUnitId) {
        mutableStateOf(!monetizationConfig.admobEnabled || admobUnitId.isBlank())
    }

    if (!sdkReady || failed) return

    AdMobAnchoredStrip(
        unitId = admobUnitId,
        tag = "explore_ad_banner",
        onFailedToFill = { failed = true },
        modifier = modifier
    )
}

@Composable
fun MomiMarketplaceBanner(
    monetizationConfig: AdMonetizationConfig = AdMonetizationConfig(),
    modifier: Modifier = Modifier
) {
    val sdkReady by MomiAdSession.isInitialized.collectAsState()
    val admobUnitId = remember(monetizationConfig) { resolveAdMobBannerUnitId(monetizationConfig) }
    var failed by remember(monetizationConfig.admobEnabled, admobUnitId) {
        mutableStateOf(!monetizationConfig.admobEnabled || admobUnitId.isBlank())
    }

    if (!sdkReady || failed) return

    AdMobAnchoredStrip(
        unitId = admobUnitId,
        tag = "marketplace_ad_banner",
        onFailedToFill = { failed = true },
        modifier = modifier
    )
}

@Composable
private fun AdMobAnchoredStrip(
    unitId: String,
    tag: String,
    onFailedToFill: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoaded by remember(unitId) { mutableStateOf(false) }

    CollapsibleMeasuredAdWrapper(
        isVisible = isLoaded,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .testTag(tag),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val adView = runCatching {
                                AdView(ctx).apply {
                                    setAdSize(AdSize.BANNER)
                                    adUnitId = unitId
                                    adListener = object : AdListener() {
                                        override fun onAdLoaded() {
                                            isLoaded = true
                                            MomiAdSession.updateBanner("Banner loaded (320x50)")
                                        }

                                        override fun onAdFailedToLoad(error: LoadAdError) {
                                            isLoaded = false
                                            MomiAdSession.updateBanner("Banner no fill (${error.code})")
                                            onFailedToFill()
                                        }
                                    }
                                }
                            }.getOrElse {
                                MomiAdSession.updateBanner("Banner skipped")
                                post { onFailedToFill() }
                                return@apply
                            }
                            addView(
                                adView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.WRAP_CONTENT,
                                    FrameLayout.LayoutParams.WRAP_CONTENT,
                                    Gravity.CENTER
                                )
                            )
                            post {
                                runCatching { adView.loadAd(AdRequest.Builder().build()) }
                                    .onFailure { onFailedToFill() }
                            }
                        }
                    },
                    onRelease = { container -> disposeAdMobContainer(container) },
                    modifier = Modifier
                        .width(320.dp)
                        .height(50.dp)
                )
            }
        }
    }
}
