package com.noah060315.oneuimusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noah060315.oneuimusic.BuildConfig
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.SamsungBlurMode
import com.noah060315.oneuimusic.ui.components.SamsungBlurPreset
import com.noah060315.oneuimusic.ui.components.SamsungBlurStatus
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val SettingsDividerInset = 68.dp
private val SettingsViewingAreaHeight = 164.dp
private val SettingsCollapsedBarHeight = 56.dp

/**
 * Samsung One UI-style rounded outline settings gear icon (`ic_oui_settings_outline` aesthetic):
 * 6 rounded cog lobes evenly spaced around a circular ring with a concentric inner hole.
 */
@Composable
fun OneUiSettingsGearIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rMin = size.minDimension
        val stroke = (rMin * 0.082f).coerceAtLeast(1.6.dp.toPx())
        val outerR = rMin * 0.43f
        val innerR = rMin * 0.31f
        val toothCount = 6
        val samples = 72

        val gearPath = Path()
        for (i in 0..samples) {
            val angle = (i.toDouble() / samples) * (2.0 * PI) - (PI / 2.0)
            // Soft rounded cosine-shaped lobes mimicking Samsung One UI's organic gear silhouette
            val wave = cos(angle * toothCount).toFloat()
            val shaped = ((wave * 0.5f + 0.5f)).let { t -> t * t * (3f - 2f * t) }
            val r = innerR + (outerR - innerR) * shaped
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) {
                gearPath.moveTo(x, y)
            } else {
                gearPath.lineTo(x, y)
            }
        }
        gearPath.close()

        drawPath(
            path = gearPath,
            color = color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = color,
            radius = rMin * 0.145f,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
    }
}

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    accountState: AccountState,
    currentTrack: Track?,
    blurStatus: SamsungBlurStatus,
    onBackClick: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onToggleSongVersionsOnly: (Boolean) -> Unit,
    onOpenHomeRowOrder: () -> Unit,
    onUpdateBlurConfig: (SamsungBlurConfig) -> Unit,
    onResetBlurConfig: () -> Unit,
    onPrewarmClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showBlurCustomizer by remember { mutableStateOf(false) }

    BackHandler(enabled = showBlurCustomizer) {
        showBlurCustomizer = false
    }

    AnimatedContent(
        targetState = showBlurCustomizer,
        transitionSpec = {
            fadeIn(tween(220, easing = OneUiMotion.SineInOut80)) togetherWith
                fadeOut(tween(160, easing = OneUiMotion.SineInOut80))
        },
        label = "settingsSubPage",
        modifier = modifier.fillMaxSize(),
    ) { inBlurPage ->
        if (inBlurPage) {
            BlurAndGlassSettingsPage(
                savedConfig = preferences.blurConfig,
                currentTrack = currentTrack,
                blurStatus = blurStatus,
                onBackClick = { showBlurCustomizer = false },
                onUpdateBlurConfig = onUpdateBlurConfig,
                onResetBlurConfig = onResetBlurConfig,
            )
        } else {
            MainSettingsPage(
                preferences = preferences,
                accountState = accountState,
                onBackClick = onBackClick,
                onSelectTheme = onSelectTheme,
                onSelectAudioQuality = onSelectAudioQuality,
                onToggleSongVersionsOnly = onToggleSongVersionsOnly,
                onOpenHomeRowOrder = onOpenHomeRowOrder,
                onOpenBlurCustomizer = { showBlurCustomizer = true },
                onPrewarmClick = onPrewarmClick,
            )
        }
    }
}

@Composable
private fun MainSettingsPage(
    preferences: UserPreferences,
    accountState: AccountState,
    onBackClick: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onToggleSongVersionsOnly: (Boolean) -> Unit,
    onOpenHomeRowOrder: () -> Unit,
    onOpenBlurCustomizer: () -> Unit,
    onPrewarmClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var prewarmStatus by remember { mutableStateOf("Ready") }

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
    val rowLayoutLabel = if (preferences.homeRowOrderMode == HomeRowOrderMode.AUTOMATIC) {
        "Automatic"
    } else {
        "Manual order"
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
            append(" • Frosted glass")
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
                bottom = OneUiSpacing.BottomListClearance,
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
                        Text(
                            text = "Settings",
                            color = colors.onSurfaceHighest,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Playback, appearance & blur tuning",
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
                            SettingsIconBadge(icon = Icons.Rounded.GraphicEq, tint = colors.primaryHigh)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Audio quality",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = qualityLabel,
                                    color = if (isPremium) colors.primaryHigh else colors.onSurfaceLowest,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PreferredAudioQuality.entries.forEach { quality ->
                                val selected = preferences.audioQuality == quality
                                val label = quality.name.lowercase().replaceFirstChar { it.uppercase() }
                                SettingsChoicePill(
                                    label = label,
                                    selected = selected,
                                    onClick = { onSelectAudioQuality(quality) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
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
                        SettingsIconBadge(icon = Icons.Rounded.MusicNote, tint = Color(0xFF28B59B))
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Song versions only",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Prefer official audio tracks",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = preferences.songVersionsOnly,
                            onCheckedChange = onToggleSongVersionsOnly,
                            modifier = Modifier.testTag("menu_song_versions_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.primary,
                            ),
                        )
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        icon = Icons.Rounded.Reorder,
                        iconTint = colors.accentIndigo,
                        title = "Home row layout",
                        subtitle = rowLayoutLabel,
                        valueHighlight = true,
                        onClick = onOpenHomeRowOrder,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Appearance Focus Block (with new Now Playing blur & glass sub-page)
            item(key = "settings_appearance") {
                SettingsSectionHeader("Appearance")
                OneUiGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(icon = Icons.Rounded.Palette, tint = colors.accentIndigo)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Theme",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = preferences.themeMode == mode
                                val label = when (mode) {
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.SYSTEM -> "System"
                                }
                                SettingsChoicePill(
                                    label = label,
                                    selected = selected,
                                    onClick = { onSelectTheme(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    OneUiInsetDivider(startInset = SettingsDividerInset)

                    SettingsRow(
                        icon = Icons.Rounded.AutoAwesome,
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
                        icon = Icons.Rounded.Bolt,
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
                        icon = Icons.Rounded.Info,
                        iconTint = colors.onSurfaceLow,
                        title = "Samsung Music",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        showChevron = false,
                        onClick = {},
                    )
                }
            }
        }

        // Top pinned bar with Back button + fading "Settings" title
        val barAlpha = ((collapseProgress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = barAlpha * 0.94f))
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
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Text(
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
    onBackClick: () -> Unit,
    onUpdateBlurConfig: (SamsungBlurConfig) -> Unit,
    onResetBlurConfig: () -> Unit,
) {
    val colors = OneUiTheme.colors
    var draftConfig by remember { mutableStateOf(savedConfig) }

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
                bottom = OneUiSpacing.BottomListClearance,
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
                        .clip(previewShape)
                        .border(
                            width = 0.85.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0x55FFFFFF), Color(0x18FFFFFF)),
                            ),
                            shape = previewShape,
                        ),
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
                            .border(0.6.dp, Color(0x33FFFFFF), OneUiShapes.Pill)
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
                        Text(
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
                        Text(
                            text = currentTrack?.title ?: "Preview track",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SamsungBlurMode.entries.forEach { mode ->
                                SettingsChoicePill(
                                    label = mode.label,
                                    selected = draftConfig.mode == mode,
                                    onClick = { applyChange(draftConfig.copy(mode = mode)) },
                                    height = 42.dp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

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
                                    Text(
                                        text = "Custom color curve (One UI 7+)",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (blurStatus.customCurveSupported) {
                                            "Supported on this device"
                                        } else {
                                            "Requires One UI 7+ / Android 15+"
                                        },
                                        color = colors.onSurfaceLowest,
                                        fontSize = 12.sp,
                                    )
                                }
                                Switch(
                                    checked = draftConfig.useCustomCurve,
                                    onCheckedChange = {
                                        applyChange(draftConfig.copy(useCustomCurve = it))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = colors.primary,
                                    ),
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
                        OneUiSliderRow(
                            label = "Frosted grain",
                            valueText = "${(draftConfig.frostedGrain * 100f).roundToInt()}%",
                            value = draftConfig.frostedGrain,
                            valueRange = 0f..1.50f,
                            onValueChange = { applyChange(draftConfig.copy(frostedGrain = it)) },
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

        // Pinned top bar: Back arrow | Title | Reset
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = 0.94f))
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
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onSurfaceHighest,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Text(
                    text = "Now Playing blur & glass",
                    color = colors.onSurfaceHighest,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        draftConfig = SamsungBlurConfig()
                        onResetBlurConfig()
                    },
                ) {
                    Text(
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
    Text(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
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
        SettingsIconBadge(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = if (valueHighlight) colors.primaryHigh else colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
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
    fontSize: androidx.compose.ui.unit.TextUnit = 13.5.sp,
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
        Text(
            text = label,
            color = if (selected) Color.White else colors.onSurfaceLow,
            fontSize = fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OneUiSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = OneUiTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.onSurfaceHighest,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = valueText,
                color = colors.primaryHigh,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
        val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
        val sliderState = remember { SliderState(value = fraction) }
        LaunchedEffect(fraction) {
            if (abs(sliderState.value - fraction) > 1e-4f) {
                sliderState.value = fraction
            }
        }
        val interactionSource = remember { MutableInteractionSource() }
        Slider(
            state = sliderState,
            onValueChange = { nextFraction ->
                val clamped = nextFraction.coerceIn(0f, 1f)
                sliderState.value = clamped
                onValueChange(valueRange.start + clamped * span)
            },
            interactionSource = interactionSource,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(colors.onSurfaceHighest, CircleShape)
                        .border(1.dp, colors.primary.copy(alpha = 0.35f), CircleShape),
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(3.5.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = colors.primaryHigh,
                        inactiveTrackColor = colors.outlineLow,
                    ),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        )
    }
}
