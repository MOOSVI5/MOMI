package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalMomiBrandGradient
import com.example.ui.theme.ThemePreference
import com.example.ui.theme.nextQuickThemePreference
import com.example.ui.theme.resolveThemeIsDark

private data class ThemeSegmentOption(
    val preference: ThemePreference,
    val labelRes: Int,
    val icon: ImageVector
)

private val ThemeSegments = listOf(
    ThemeSegmentOption(ThemePreference.LIGHT, R.string.theme_mode_light, Icons.Outlined.LightMode),
    ThemeSegmentOption(ThemePreference.DARK, R.string.theme_mode_dark, Icons.Outlined.DarkMode),
    ThemeSegmentOption(ThemePreference.SYSTEM, R.string.theme_mode_system, Icons.Outlined.BrightnessAuto)
)

/**
 * Prominent segmented pill switcher (Light / Dark / Auto) with a spring-animated sliding thumb.
 * Minimum 48dp interactive height for accessibility on phones, foldables, and tablets.
 */
@Composable
fun ProminentThemeModeSelector(
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val switchCd = stringResource(R.string.theme_switch_cd)
    val selectedIndex = ThemeSegments.indexOfFirst { it.preference == themePreference }.coerceAtLeast(0)
    val containerHeight = 48.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight)
            .semantics { contentDescription = switchCd },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / ThemeSegments.size
            val thumbOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "theme_thumb_offset"
            )

            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ThemeSegments.forEach { option ->
                    val isSelected = option.preference == themePreference
                    val label = stringResource(option.labelRes)
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        label = "theme_segment_tint_${option.preference.name}"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (option.preference != themePreference) {
                                    onThemeChange(option.preference)
                                }
                            }
                            .semantics { selected = isSelected }
                            .testTag("theme_mode_${option.preference.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                        )
                        Spacer(modifier = Modifier.width(if (compact) 5.dp else 6.dp))
                        Text(
                            text = label,
                            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Prominent dual-state Sun/Moon pill toggle for headers and auth surfaces.
 * Displays active Light/Dark state with an animated rotating icon and brand accent ring.
 */
@Composable
fun ProminentThemeTogglePill(
    themePreference: ThemePreference,
    onThemeChange: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier,
    showModeName: Boolean = true,
    testTagName: String = "prominent_theme_toggle_pill"
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = resolveThemeIsDark(themePreference, systemDark)
    val rotation by animateFloatAsState(
        targetValue = if (isDark) 0f else 180f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "theme_pill_icon_rotation"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isDark) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "theme_pill_container"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isDark) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "theme_pill_content"
    )
    val labelText = if (isDark) {
        stringResource(R.string.theme_mode_dark)
    } else {
        stringResource(R.string.theme_mode_light)
    }
    val toggleCd = stringResource(R.string.theme_quick_toggle_cd)
    val gradientColors = LocalMomiBrandGradient.current

    Surface(
        onClick = {
            onThemeChange(nextQuickThemePreference(themePreference, systemDark))
        },
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.25.dp, Brush.linearGradient(gradientColors)),
        tonalElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .semantics { contentDescription = "$toggleCd ($labelText)" }
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showModeName) 14.dp else 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AnimatedContent(
                targetState = isDark,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.82f, animationSpec = tween(220)))
                        .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.82f, animationSpec = tween(160)))
                },
                label = "theme_pill_icon"
            ) { darkModeActive ->
                Icon(
                    imageVector = if (darkModeActive) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = rotation }
                )
            }
            if (showModeName) {
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}
