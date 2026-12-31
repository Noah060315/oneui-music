package com.noah060315.oneuimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.BuildConfig
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.LocalFormatTier
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.AudioEffectsConfig
import com.noah060315.oneuimusic.player.AudioEffectsHardwareStatus
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.FrostedTexturePreset
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiDialog
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiSlider
import com.noah060315.oneuimusic.ui.components.OneUiSlidingSegmentedControl
import com.noah060315.oneuimusic.ui.components.OneUiSwitch
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.ui.components.SamsungBlurPreset
import com.noah060315.oneuimusic.ui.components.SamsungBlurStatus
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.OneUiTokens
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import java.util.Locale
import kotlin.math.roundToInt

private val SettingsDividerInset = 68.dp
private val SettingsViewingAreaHeight = 164.dp
private val SettingsCollapsedBarHeight = 56.dp

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    accountState: AccountState,
    currentTrack: Track?,
    blurStatus: SamsungBlurStatus,
    audioEffectsStatus: AudioEffectsHardwareStatus,
    hasMiniPlayer: Boolean = false,
    localIndexedTrackCount: Int = 0,
    isRescanningLocalIndex: Boolean = false,
    onBackClick: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onToggleSongVersionsOnly: (Boolean) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit = {},
    onToggleLockScreenPlayer: (Boolean) -> Unit = {},
    onUpdateAudioEffects: (AudioEffectsConfig) -> Unit,
    onToggleLocalResolver: (Boolean) -> Unit = {},
    onSelectPreferredFormatTier: (LocalFormatTier) -> Unit = {},
    onSelectFallbackFormatTier: (LocalFormatTier) -> Unit = {},
    onToggleSyncLocalPlays: (Boolean) -> Unit = {},
    onRescanLocalLibrary: () -> Unit = {},
    onOpenHomeRowOrder: () -> Unit,
    onUpdateBlurConfig: (SamsungBlurConfig) -> Unit,
    onResetBlurConfig: () -> Unit,
    onPrewarmClick: () -> Unit,
    onStatusFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showBlurCustomizer by remember { mutableStateOf(false) }

    BackHandler(enabled = showBlurCustomizer) {
        showBlurCustomizer = false
    }

    AnimatedContent(
        targetState = showBlurCustomizer,
        transitionSpec = {
            val forward = targetState && !initialState
            val specInt = tween<androidx.compose.ui.unit.IntOffset>(
                durationMillis = OneUiMotion.StandardTransitionDurationMs,
                easing = OneUiMotion.StandardEasing,
            )
            val specFade = tween<Float>(
                durationMillis = 240,
                easing = OneUiMotion.StandardEasing,
            )
            if (forward) {
                (slideInHorizontally(specInt) { it / 3 } + fadeIn(specFade)) togetherWith
                    (slideOutHorizontally(specInt) { -it / 6 } + fadeOut(tween(200, easing = OneUiMotion.StandardEasing)))
            } else {
                (slideInHorizontally(specInt) { -it / 6 } + fadeIn(specFade)) togetherWith
                    (slideOutHorizontally(specInt) { it / 3 } + fadeOut(tween(200, easing = OneUiMotion.StandardEasing)))
            }
        },
        label = "settingsSubPage",
        modifier = modifier.fillMaxSize(),
    ) { inBlurPage ->
        if (inBlurPage) {
            BlurAndGlassSettingsPage(
                savedConfig = preferences.blurConfig,
                currentTrack = currentTrack,
                blurStatus = blurStatus,
                hasMiniPlayer = hasMiniPlayer,
                onBackClick = { showBlurCustomizer = false },
                onUpdateBlurConfig = onUpdateBlurConfig,
                onResetBlurConfig = onResetBlurConfig,
            )
        } else {
            MainSettingsPage(
                preferences = preferences,
                accountState = accountState,
                audioEffectsStatus = audioEffectsStatus,
                hasMiniPlayer = hasMiniPlayer,
                localIndexedTrackCount = localIndexedTrackCount,
                isRescanningLocalIndex = isRescanningLocalIndex,
                onBackClick = onBackClick,
                onSelectTheme = onSelectTheme,
                onSelectAudioQuality = onSelectAudioQuality,
                onToggleSongVersionsOnly = onToggleSongVersionsOnly,
                onToggleAutoplay = onToggleAutoplay,
                onToggleBackgroundPlayback = onToggleBackgroundPlayback,
                onToggleLockScreenPlayer = onToggleLockScreenPlayer,
                onUpdateAudioEffects = onUpdateAudioEffects,
                onToggleLocalResolver = onToggleLocalResolver,
                onSelectPreferredFormatTier = onSelectPreferredFormatTier,
                onSelectFallbackFormatTier = onSelectFallbackFormatTier,
                onToggleSyncLocalPlays = onToggleSyncLocalPlays,
                onRescanLocalLibrary = onRescanLocalLibrary,
                onOpenHomeRowOrder = onOpenHomeRowOrder,
                onOpenBlurCustomizer = { showBlurCustomizer = true },
                onPrewarmClick = onPrewarmClick,
                onStatusFeedback = onStatusFeedback,
            )
        }
    }
}

@Composable
private fun MainSettingsPage(
    preferences: UserPreferences,
    accountState: AccountState,
    audioEffectsStatus: AudioEffectsHardwareStatus,
    hasMiniPlayer: Boolean,
    localIndexedTrackCount: Int,
    isRescanningLocalIndex: Boolean,
    onBackClick: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onToggleSongVersionsOnly: (Boolean) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit = {},
    onToggleLockScreenPlayer: (Boolean) -> Unit = {},
    onUpdateAudioEffects: (AudioEffectsConfig) -> Unit,
    onToggleLocalResolver: (Boolean) -> Unit,
    onSelectPreferredFormatTier: (LocalFormatTier) -> Unit,
    onSelectFallbackFormatTier: (LocalFormatTier) -> Unit,
    onToggleSyncLocalPlays: (Boolean) -> Unit,
    onRescanLocalLibrary: () -> Unit,
    onOpenHomeRowOrder: () -> Unit,
    onOpenBlurCustomizer: () -> Unit,
    onPrewarmClick: () -> Unit,
    onStatusFeedback: (String) -> Unit,
) {
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var prewarmStatus by remember { mutableStateOf("Ready") }
    var showPreferredFormatDialog by remember { mutableStateOf(false) }
    var showFallbackFormatDialog by remember { mutableStateOf(false) }
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = false,
        hasMiniPlayer = hasMiniPlayer,
    )

    if (showPreferredFormatDialog) {
        OneUiDialog(
            onDismissRequest = { showPreferredFormatDialog = false },
            title = "Preferred local format",
            confirmText = "Close",
            onConfirm = { showPreferredFormatDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LocalFormatTier.entries.forEachIndexed { idx, tier ->
                    val selected = preferences.preferredFormatTier == tier
                    FormatRadioRow(
                        label = tier.displayLabel,
                        selected = selected,
                        onClick = {
                            onSelectPreferredFormatTier(tier)
                            showPreferredFormatDialog = false
                        },
                    )
                    if (idx < LocalFormatTier.entries.lastIndex) {
                        OneUiInsetDivider(startInset = 44.dp, endInset = 8.dp)
                    }
                }
            }
        }
    }

    if (showFallbackFormatDialog) {
        val fallbackOptions = LocalFormatTier.entries.filter { it != preferences.preferredFormatTier }
        OneUiDialog(
            onDismissRequest = { showFallbackFormatDialog = false },
            title = "Fallback format",
            confirmText = "Close",
            onConfirm = { showFallbackFormatDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                fallbackOptions.forEachIndexed { idx, tier ->
                    val selected = preferences.fallbackFormatTier == tier
                    FormatRadioRow(
                        label = tier.displayLabel,
                        selected = selected,
                        onClick = {
                            onSelectFallbackFormatTier(tier)
                            showFallbackFormatDialog = false
                        },
                    )
                    if (idx < fallbackOptions.lastIndex) {
                        OneUiInsetDivider(startInset = 44.dp, endInset = 8.dp)
                    }
                }
            }
        }
    }

    val collapseRangePx = with(density) { (SettingsViewingAreaHeight - SettingsCollapsedBarHeight).toPx() }
    val collapseProgress by remember(collapseRangePx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                collapseRangePx <= 0f -> 0f
                else -> (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }

    val isPremium = accountState.isPremium
    val qualityName = preferences.audioQuality.name.lowercase().replaceFirstChar { it.uppercase() }
    val qualityLabel = when {
        isPremium -> "$qualityName • YouTube Music Premium (up to 256 kbps)"
        accountState.isSignedIn -> "$qualityName • Standard (256 kbps requires Premium)"
        else -> "$qualityName • Sign in with Premium for 256 kbps"
    }
    val rowLayoutLabel = buildString {
        append(
            if (preferences.homeRowOrderMode == HomeRowOrderMode.AUTOMATIC) {
                "Automatic"
            } else {
                "Manual order"
            },
        )
        val hiddenCount = preferences.hiddenHomeRows.size
        if (hiddenCount > 0) {
            append(" • $hiddenCount hidden")
        }
    }
    val blurSummary = buildString {
        val cfg = preferences.blurConfig
        append(cfg.mode.label)
        append(" • ")
        if (cfg.mode == SamsungBlurMode.PRESET) {
            append("${cfg.preset.label} ${cfg.preset.code}")
        } else {
            append("${cfg.blurRadius} px")
        }
        if (cfg.frostedGrain > 0.01f) {
            append(" • ${cfg.frostedTexturePreset.label} frost")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUiSpacing.ScreenHorizontal,
                end = OneUiSpacing.ScreenHorizontal,
                bottom = bottomPadding,
            ),
        ) {
            item(key = "settings_viewing_area") {
                val viewingAlpha = (1f - collapseProgress * 1.45f).coerceIn(0f, 1f)
                val viewingShift = collapseProgress * 24f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(SettingsViewingAreaHeight)
                        .graphicsLayer {
                            alpha = viewingAlpha
                            translationY = viewingShift
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 40.dp),
                    ) {
                        OneUiText(
                            text = "Settings",
                            color = colors.onSurfaceHighest,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiText(
                            text = "Playback, local library & appearance",
                            color = colors.onSurfaceLowest,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Playback Focus Block
            item(key = "settings_playback") {
                SettingsSectionHeader("Playback")
                OneUiGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(iconRes = R.drawable.ic_oui_wave, tint = colors.primaryHigh)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OneUiText(
                                    text = "Audio quality",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                OneUiText(
                                    text = qualityLabel,
                                    color = if (isPremium) colors.primaryHigh else colors.onSurfaceLowest,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.5.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OneUiSlidingSegmentedControl(
                            options = PreferredAudioQuality.entries.map { quality ->
                                quality.name.lowercase().replaceFirstChar { it.uppercase() }
                            },
                            selectedIndex = PreferredAudioQuality.entries.indexOf(preferences.audioQuality).coerceAtLeast(0),
                            onSelectIndex = { idx ->
                                PreferredAudioQuality.entries.getOrNull(idx)?.let(onSelectAudioQuality)
                            },
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleSongVersionsOnly(!preferences.songVersionsOnly) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_audio_outline, tint = Color(0xFF28B59B))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Songs version only",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = "Prefer official audio counterpart when available",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.songVersionsOnly,
                            onCheckedChange = onToggleSongVersionsOnly,
                            modifier = Modifier.testTag("menu_song_versions_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleAutoplay(!preferences.autoplayEnabled) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_list_audio, tint = Color(0xFF47A7D6))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Autoplay similar songs",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = "Extend queue with YouTube Music autoplay",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.autoplayEnabled,
                            onCheckedChange = onToggleAutoplay,
                            modifier = Modifier.testTag("settings_autoplay_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleBackgroundPlayback(!preferences.backgroundPlaybackEnabled) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_audio, tint = Color(0xFF6B7CFF))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Background playback",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = "Keep playing when leaving the app or turning off the screen",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.backgroundPlaybackEnabled,
                            onCheckedChange = onToggleBackgroundPlayback,
                            modifier = Modifier.testTag("settings_background_playback_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleLockScreenPlayer(!preferences.lockScreenPlayerEnabled) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_lock_outline, tint = Color(0xFFE07A5F))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Lock screen player",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OneUiText(
                                text = "Show full-screen player controls when locked",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.lockScreenPlayerEnabled,
                            onCheckedChange = onToggleLockScreenPlayer,
                            modifier = Modifier.testTag("settings_lock_screen_player_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        iconRes = R.drawable.ic_oui_reorder,
                        iconTint = colors.accentIndigo,
                        title = "Home row layout",
                        subtitle = rowLayoutLabel,
                        valueHighlight = true,
                        onClick = onOpenHomeRowOrder,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Local Playback Focus Block (Metadata-Driven Local-First Audio Resolver)
            item(key = "settings_local_playback") {
                SettingsSectionHeader("Local playback")
                OneUiGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleLocalResolver(!preferences.enableLocalResolver) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_phone_outline, tint = OneUiTokens.ActivePlayingBlue)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Local-first playback",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            OneUiText(
                                text = "Play matching files stored on this device",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.enableLocalResolver,
                            onCheckedChange = onToggleLocalResolver,
                            modifier = Modifier.testTag("settings_local_resolver_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        iconRes = R.drawable.ic_oui_audio_2_outline,
                        iconTint = Color(0xFF47A7D6),
                        title = "Preferred local format",
                        subtitle = preferences.preferredFormatTier.displayLabel,
                        valueHighlight = true,
                        onClick = { showPreferredFormatDialog = true },
                        modifier = Modifier.testTag("settings_preferred_format_row"),
                    )

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        iconRes = R.drawable.ic_oui_audio_outline,
                        iconTint = Color(0xFF28B59B),
                        title = "Fallback format",
                        subtitle = preferences.fallbackFormatTier.displayLabel,
                        valueHighlight = true,
                        onClick = { showFallbackFormatDialog = true },
                        modifier = Modifier.testTag("settings_fallback_format_row"),
                    )

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { onToggleSyncLocalPlays(!preferences.syncLocalPlaysToYouTube) },
                            )
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsIconBadge(iconRes = R.drawable.ic_oui_refresh, tint = Color(0xFFF09D38))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = "Sync local plays to YouTube",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            OneUiText(
                                text = "Update watch history while playing local files",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                lineHeight = 16.5.sp,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OneUiSwitch(
                            checked = preferences.syncLocalPlaysToYouTube,
                            onCheckedChange = onToggleSyncLocalPlays,
                            modifier = Modifier.testTag("settings_sync_local_plays_toggle"),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        iconRes = R.drawable.ic_oui_restart,
                        iconTint = colors.accentIndigo,
                        title = "Rescan local library",
                        subtitle = if (isRescanningLocalIndex) {
                            "Scanning device audio..."
                        } else {
                            "$localIndexedTrackCount tracks indexed"
                        },
                        valueHighlight = isRescanningLocalIndex,
                        onClick = onRescanLocalLibrary,
                        modifier = Modifier.testTag("settings_rescan_local_row"),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Appearance Focus Block
            item(key = "settings_appearance") {
                SettingsSectionHeader("Appearance")
                OneUiGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(iconRes = R.drawable.ic_oui_palette, tint = colors.accentIndigo)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OneUiText(
                                    text = "Theme",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                OneUiText(
                                    text = when (preferences.themeMode) {
                                        ThemeMode.DARK -> "Dark"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.SYSTEM -> "Follow system"
                                    },
                                    color = colors.primaryHigh,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OneUiSlidingSegmentedControl(
                            options = ThemeMode.entries.map { mode ->
                                when (mode) {
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.SYSTEM -> "System"
                                }
                            },
                            selectedIndex = ThemeMode.entries.indexOf(preferences.themeMode).coerceAtLeast(0),
                            onSelectIndex = { idx ->
                                ThemeMode.entries.getOrNull(idx)?.let(onSelectTheme)
                            },
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        iconRes = R.drawable.ic_oui_bg_blur,
                        iconTint = Color(0xFF47A7D6),
                        title = "Now Playing blur & glass",
                        subtitle = blurSummary,
                        valueHighlight = true,
                        onClick = onOpenBlurCustomizer,
                        modifier = Modifier.testTag("settings_blur_glass_row"),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Engine Focus Block
            item(key = "settings_engine") {
                SettingsSectionHeader("Engine")
                OneUiGroupedCard {
                    SettingsRow(
                        iconRes = R.drawable.ic_oui_lightning_outline,
                        iconTint = Color(0xFFF09D38),
                        title = "Prewarm stream engine",
                        subtitle = prewarmStatus,
                        valueHighlight = prewarmStatus != "Ready",
                        onClick = {
                            prewarmStatus = "Prewarming..."
                            onPrewarmClick()
                        },
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // About Focus Block
            item(key = "settings_about") {
                SettingsSectionHeader("About")
                OneUiGroupedCard {
                    SettingsRow(
                        iconRes = R.drawable.ic_oui_info_outline,
                        iconTint = colors.onSurfaceLow,
                        title = "Samsung Music",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        showChevron = false,
                        onClick = {},
                    )
                }
            }
        }

        // Solid status bar backdrop preventing scrolling items from showing behind system icons
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background)
                .windowInsetsTopHeight(WindowInsets.statusBars),
        )

        // Top pinned bar with Back button + fading "Settings" title
        val barAlpha = ((collapseProgress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = barAlpha * 0.96f))
                .statusBarsPadding()
                .height(SettingsCollapsedBarHeight),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                        .semantics { contentDescription = "Back" }
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onBackClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_back,
                        contentDescription = "Back",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(22.dp),
                    )
                }
                OneUiText(
                    text = "Settings",
                    color = colors.onSurfaceHighest.copy(alpha = barAlpha),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BlurAndGlassSettingsPage(
    savedConfig: SamsungBlurConfig,
    currentTrack: Track?,
    blurStatus: SamsungBlurStatus,
    hasMiniPlayer: Boolean,
    onBackClick: () -> Unit,
    onUpdateBlurConfig: (SamsungBlurConfig) -> Unit,
    onResetBlurConfig: () -> Unit,
) {
    val colors = OneUiTheme.colors
    var draftConfig by remember { mutableStateOf(savedConfig) }
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = false,
        hasMiniPlayer = hasMiniPlayer,
    )

    LaunchedEffect(savedConfig) {
        if (savedConfig != draftConfig) {
            draftConfig = savedConfig
        }
    }

    val applyChange: (SamsungBlurConfig) -> Unit = { next ->
        draftConfig = next
        onUpdateBlurConfig(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUiSpacing.ScreenHorizontal,
                end = OneUiSpacing.ScreenHorizontal,
                top = 8.dp,
                bottom = bottomPadding,
            ),
        ) {
            item(key = "blur_bar_spacer") {
                Spacer(
                    modifier = Modifier
                        .statusBarsPadding()
                        .height(SettingsCollapsedBarHeight),
                )
            }

            // Live Preview Card showing exact Samsung Blur + Frosted Glass result
            item(key = "blur_live_preview") {
                val previewShape = RoundedCornerShape(26.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(224.dp)
                        .clip(previewShape),
                ) {
                    NativeBlurredCoverBackdrop(
                        imageUrl = currentTrack?.thumbnailUrl,
                        title = currentTrack?.title ?: "Now Playing",
                        blurRadius = 76.dp,
                        scrimAlpha = 0.48f,
                        bottomScrimExtra = -0.18f,
                        topScrimExtra = 0.36f,
                        fluidBottomProgress = 1f,
                        showFrostedTexture = true,
                        blurConfig = draftConfig,
                        cornerRadius = 26.dp,
                        useSamsungBlur = true,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Status pill top-right
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .background(Color(0x88101218), OneUiShapes.Pill)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (blurStatus.isApplied) Color(0xFF4ADE80) else Color(0xFF60A5FA),
                                    CircleShape,
                                ),
                        )
                        OneUiText(
                            text = blurStatus.label,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }

                    // Miniature Now Playing mockup inside preview
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ArtworkCard(
                            imageUrl = currentTrack?.thumbnailUrl,
                            title = currentTrack?.title ?: "Now Playing",
                            size = 86.dp,
                            shape = RoundedCornerShape(18.dp),
                            labelSize = 11.sp,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OneUiText(
                            text = currentTrack?.title ?: "Preview track",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        OneUiText(
                            text = currentTrack?.artist ?: "Play a song for live artwork colors",
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.28f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(3.dp)
                                    .background(Color.White, CircleShape),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Section 1: Samsung Blur Engine
            item(key = "blur_engine_section") {
                SettingsSectionHeader("Samsung Blur Engine")
                OneUiGroupedCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OneUiSlidingSegmentedControl(
                            options = SamsungBlurMode.entries.map { it.label },
                            selectedIndex = SamsungBlurMode.entries.indexOf(draftConfig.mode).coerceAtLeast(0),
                            onSelectIndex = { idx ->
                                SamsungBlurMode.entries.getOrNull(idx)?.let { mode ->
                                    applyChange(draftConfig.copy(mode = mode))
                                }
                            },
                            height = 42.dp,
                        )

                        if (draftConfig.mode == SamsungBlurMode.PRESET) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SamsungBlurPreset.entries.take(3).forEach { preset ->
                                        SettingsChoicePill(
                                            label = "${preset.label} ${preset.code}",
                                            selected = draftConfig.preset == preset,
                                            onClick = { applyChange(draftConfig.copy(preset = preset)) },
                                            height = 40.dp,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SamsungBlurPreset.entries.drop(3).forEach { preset ->
                                        SettingsChoicePill(
                                            label = "${preset.label} ${preset.code}",
                                            selected = draftConfig.preset == preset,
                                            onClick = { applyChange(draftConfig.copy(preset = preset)) },
                                            height = 40.dp,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        } else {
                            OneUiSliderRow(
                                label = "Blur radius",
                                valueText = "${draftConfig.blurRadius} px",
                                value = draftConfig.blurRadius.toFloat(),
                                valueRange = 0f..400f,
                                onValueChange = { applyChange(draftConfig.copy(blurRadius = it.roundToInt())) },
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilListScale,
                                        shape = OneUiShapes.MiniThumb,
                                        onClick = {
                                            applyChange(draftConfig.copy(useCustomCurve = !draftConfig.useCustomCurve))
                                        },
                                    )
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    OneUiText(
                                        text = "Custom color curve (One UI 7+)",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    OneUiText(
                                        text = if (blurStatus.customCurveSupported) {
                                            "Supported on this device"
                                        } else {
                                            "Requires One UI 7+ / Android 15+"
                                        },
                                        color = colors.onSurfaceLowest,
                                        fontSize = 12.sp,
                                    )
                                }
                                OneUiSwitch(
                                    checked = draftConfig.useCustomCurve,
                                    onCheckedChange = {
                                        applyChange(draftConfig.copy(useCustomCurve = it))
                                    },
                                )
                            }

                            if (draftConfig.useCustomCurve) {
                                OneUiSliderRow(
                                    label = "Curve saturation",
                                    valueText = String.format(Locale.US, "%.2f", draftConfig.curveSaturation),
                                    value = draftConfig.curveSaturation,
                                    valueRange = -1f..1f,
                                    onValueChange = { applyChange(draftConfig.copy(curveSaturation = it)) },
                                )
                                OneUiSliderRow(
                                    label = "Curve level",
                                    valueText = String.format(Locale.US, "%.0f", draftConfig.curveLevel),
                                    value = draftConfig.curveLevel,
                                    valueRange = -50f..50f,
                                    onValueChange = { applyChange(draftConfig.copy(curveLevel = it)) },
                                )
                                OneUiSliderRow(
                                    label = "Curve min Y",
                                    valueText = String.format(Locale.US, "%.0f", draftConfig.curveMinY),
                                    value = draftConfig.curveMinY,
                                    valueRange = 0f..255f,
                                    onValueChange = { applyChange(draftConfig.copy(curveMinY = it)) },
                                )
                                OneUiSliderRow(
                                    label = "Curve max Y",
                                    valueText = String.format(Locale.US, "%.0f", draftConfig.curveMaxY),
                                    value = draftConfig.curveMaxY,
                                    valueRange = 0f..255f,
                                    onValueChange = { applyChange(draftConfig.copy(curveMaxY = it)) },
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Section 2: Surface & Fluid
            item(key = "blur_surface_section") {
                SettingsSectionHeader("Surface & Fluid")
                OneUiGroupedCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OneUiSliderRow(
                            label = "Blur tint alpha",
                            valueText = "${(draftConfig.tintAlpha * 100f).roundToInt()}%",
                            value = draftConfig.tintAlpha,
                            valueRange = 0f..0.90f,
                            onValueChange = { applyChange(draftConfig.copy(tintAlpha = it)) },
                        )
                        OneUiSliderRow(
                            label = "Cover art opacity",
                            valueText = "${(draftConfig.coverArtAlpha * 100f).roundToInt()}%",
                            value = draftConfig.coverArtAlpha,
                            valueRange = 0f..1f,
                            onValueChange = { applyChange(draftConfig.copy(coverArtAlpha = it)) },
                        )
                        OneUiSliderRow(
                            label = "Fluid glow intensity",
                            valueText = "${(draftConfig.fluidIntensity * 100f).roundToInt()}%",
                            value = draftConfig.fluidIntensity,
                            valueRange = 0f..1f,
                            onValueChange = { applyChange(draftConfig.copy(fluidIntensity = it)) },
                        )
                        OneUiSliderRow(
                            label = "Fluid height reach",
                            valueText = "${(draftConfig.fluidReach * 100f).roundToInt()}%",
                            value = draftConfig.fluidReach,
                            valueRange = 0.20f..1f,
                            onValueChange = { applyChange(draftConfig.copy(fluidReach = it)) },
                        )
                        OneUiSliderRow(
                            label = "Fluid drift speed",
                            valueText = String.format(Locale.US, "%.1fx", draftConfig.fluidSpeed),
                            value = draftConfig.fluidSpeed,
                            valueRange = 0f..3f,
                            onValueChange = { applyChange(draftConfig.copy(fluidSpeed = it)) },
                        )
                        OneUiSliderRow(
                            label = "Fluid color blend",
                            valueText = "${(draftConfig.fluidBlend * 100f).roundToInt()}%",
                            value = draftConfig.fluidBlend,
                            valueRange = 0f..1f,
                            onValueChange = { applyChange(draftConfig.copy(fluidBlend = it)) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Section 3: Scrim & Frosted Glass
            item(key = "blur_frost_section") {
                SettingsSectionHeader("Scrim & Frosted Glass")
                OneUiGroupedCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OneUiSliderRow(
                            label = "Top dark scrim",
                            valueText = "${(draftConfig.topScrimAlpha * 100f).roundToInt()}%",
                            value = draftConfig.topScrimAlpha,
                            valueRange = 0f..0.95f,
                            onValueChange = { applyChange(draftConfig.copy(topScrimAlpha = it)) },
                        )
                        OneUiSliderRow(
                            label = "Bottom dark scrim",
                            valueText = "${(draftConfig.bottomScrimAlpha * 100f).roundToInt()}%",
                            value = draftConfig.bottomScrimAlpha,
                            valueRange = 0f..0.90f,
                            onValueChange = { applyChange(draftConfig.copy(bottomScrimAlpha = it)) },
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OneUiText(
                                text = "Frosted texture quality",
                                color = colors.onSurfaceHighest,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            OneUiSlidingSegmentedControl(
                                options = FrostedTexturePreset.entries.map { it.label },
                                selectedIndex = FrostedTexturePreset.entries.indexOf(draftConfig.frostedTexturePreset)
                                    .coerceAtLeast(0),
                                onSelectIndex = { idx ->
                                    FrostedTexturePreset.entries.getOrNull(idx)?.let { texturePreset ->
                                        applyChange(draftConfig.copy(frostedTexturePreset = texturePreset))
                                    }
                                },
                                height = 48.dp,
                                modifier = Modifier.testTag("frosted_texture_preset_selector"),
                            )
                            OneUiText(
                                text = draftConfig.frostedTexturePreset.description,
                                color = colors.onSurfaceLowest,
                                fontSize = 12.sp,
                            )
                        }
                        AnimatedVisibility(
                            visible = draftConfig.frostedTexturePreset == FrostedTexturePreset.HIGH,
                            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                OneUiSliderRow(
                                    label = "Grain shadows",
                                    valueText = "${(draftConfig.crystalGrainShadow * 100f).roundToInt()}%",
                                    value = draftConfig.crystalGrainShadow,
                                    valueRange = 0f..1.50f,
                                    onValueChange = { applyChange(draftConfig.copy(crystalGrainShadow = it)) },
                                    modifier = Modifier.testTag("crystal_grain_shadow_slider"),
                                )
                                OneUiText(
                                    text = "Directional shadow cast away from the active light position",
                                    color = colors.onSurfaceLowest,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        OneUiSliderRow(
                            label = "Frosted grain",
                            valueText = "${(draftConfig.frostedGrain * 100f).roundToInt()}%",
                            value = draftConfig.frostedGrain,
                            valueRange = 0f..1.50f,
                            onValueChange = { applyChange(draftConfig.copy(frostedGrain = it)) },
                        )
                        OneUiSliderRow(
                            label = "Grain size",
                            valueText = "${(draftConfig.frostedGrainSize * 100f).roundToInt()}%",
                            value = draftConfig.frostedGrainSize,
                            valueRange = 0.50f..3.00f,
                            onValueChange = { applyChange(draftConfig.copy(frostedGrainSize = it)) },
                            modifier = Modifier.testTag("frosted_grain_size_slider"),
                        )
                        OneUiSliderRow(
                            label = "Glass reflection glint",
                            valueText = "${(draftConfig.glassGlint * 100f).roundToInt()}%",
                            value = draftConfig.glassGlint,
                            valueRange = 0f..1f,
                            onValueChange = { applyChange(draftConfig.copy(glassGlint = it)) },
                        )
                    }
                }
            }
        }

        // Solid status bar backdrop
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background)
                .windowInsetsTopHeight(WindowInsets.statusBars),
        )

        // Pinned top bar: Back arrow | Title | Reset
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = 0.96f))
                .statusBarsPadding()
                .height(SettingsCollapsedBarHeight),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Back to settings" }
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = CircleShape,
                            onClick = onBackClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_back,
                        contentDescription = "Back",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(22.dp),
                    )
                }
                OneUiText(
                    text = "Now Playing blur & glass",
                    color = colors.onSurfaceHighest,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilButtonScale,
                            shape = OneUiShapes.Pill,
                            onClick = {
                                draftConfig = SamsungBlurConfig()
                                onResetBlurConfig()
                            },
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = "Reset",
                        color = colors.primaryHigh,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    OneUiText(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsIconBadge(
    @DrawableRes iconRes: Int,
    tint: Color,
    size: Dp = 36.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        OneUiIcon(
            resId = iconRes,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun SettingsRow(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    valueHighlight: Boolean = false,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(iconRes = iconRes, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            OneUiText(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            OneUiText(
                text = subtitle,
                color = if (valueHighlight) colors.primaryHigh else colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                lineHeight = 16.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            OneUiIcon(
                resId = R.drawable.ic_oui_arrow_right,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SettingsChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    fontSize: TextUnit = 13.5.sp,
) {
    val colors = OneUiTheme.colors
    Box(
        modifier = modifier
            .height(height)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(
                color = if (selected) colors.primary else colors.surfacePill,
                shape = OneUiShapes.Pill,
            ),
        contentAlignment = Alignment.Center,
    ) {
        OneUiText(
            text = label,
            color = if (selected) Color.White else colors.onSurfaceLow,
            fontSize = fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OneUiSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OneUiText(
                text = label,
                color = colors.onSurfaceHighest,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            OneUiText(
                text = valueText,
                color = colors.primaryHigh,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        OneUiSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            activeTrackColor = colors.primaryHigh,
            inactiveTrackColor = colors.outlineLow,
            thumbColor = colors.onSurfaceHighest,
            trackHeight = 3.5.dp,
            thumbRadius = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        )
    }
}

@Composable
private fun FormatRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val rowShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = rowShape,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) OneUiTokens.ActivePlayingBlue else colors.outlineLow,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(OneUiTokens.ActivePlayingBlue, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        OneUiText(
            text = label,
            color = if (selected) colors.onSurfaceHighest else colors.onSurfaceHigh,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
