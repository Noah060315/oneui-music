package com.noah060315.oneuimusic.ui

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noah060315.oneuimusic.MainActivity
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.SamsungMusicApplication
import com.noah060315.oneuimusic.data.model.RepeatMode
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.player.PlaybackEngineBridge
import com.noah060315.oneuimusic.player.PlayerUiState
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.NativeBlurredCoverBackdrop
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.SamsungBlurConfig
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.screens.NowPlayingMetrics
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiMusicTheme
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode

/**
 * Full-screen lock screen player matching the clean One UI lock-screen layout while reusing
 * the app's live frosted fluid backdrop and exact Now Playing cover sizing and animations.
 */
class LockScreenPlayerActivity : ComponentActivity() {

    private var isUserPresentRegistered = false

    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        configureLockScreenWindow()

        val app = application as? SamsungMusicApplication
        if (app == null || !app.isContainerReady) {
            finish()
            return
        }
        val container = app.container

        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(userPresentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(userPresentReceiver, filter)
        }
        isUserPresentRegistered = true

        setContent {
            val playerState by container.playerController.state.collectAsStateWithLifecycle()
            val prefs by container.preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = container.playerController.latestPreferencesSnapshot(),
            )
            val accountState by container.musicRepository.accountState.collectAsStateWithLifecycle()

            LaunchedEffect(playerState.currentTrack, prefs.lockScreenPlayerEnabled) {
                if (!prefs.lockScreenPlayerEnabled || playerState.currentTrack == null) {
                    finish()
                }
            }

            val currentTrack = playerState.currentTrack
            val isLiked = currentTrack != null && if (accountState.isSignedIn) {
                currentTrack.id in accountState.library.likedSongIds
            } else {
                prefs.likedTracks.any { it.id == currentTrack.id }
            }

            OneUiMusicTheme(themeMode = ThemeMode.DARK) {
                LockScreenPlayerScreen(
                    playerState = playerState,
                    blurConfig = prefs.blurConfig,
                    isLiked = isLiked,
                    onAppPillClick = ::openMainPlayer,
                    onTogglePlayPause = container.playerController::togglePlayPause,
                    onSkipPrevious = container.playerController::skipPrevious,
                    onSkipNext = container.playerController::skipNext,
                    onToggleShuffle = container.playerController::toggleShuffle,
                    onCycleRepeat = container.playerController::cycleRepeatMode,
                    onToggleLike = { container.playerController.toggleLikeCurrentTrack() },
                    onSelectQueueTrack = { track ->
                        container.playerController.playTrack(track, playerState.queue)
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        PlaybackEngineBridge.isLockScreenActivityActive = true
    }

    override fun onStop() {
        PlaybackEngineBridge.isLockScreenActivityActive = false
        super.onStop()
    }

    override fun onDestroy() {
        PlaybackEngineBridge.isLockScreenActivityActive = false
        if (isUserPresentRegistered) {
            runCatching { unregisterReceiver(userPresentReceiver) }
            isUserPresentRegistered = false
        }
        super.onDestroy()
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
    }

    private fun openMainPlayer() {
        val launchMain = {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(MainActivity.EXTRA_OPEN_NOW_PLAYING, true)
            }
            startActivity(intent)
            finish()
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (km != null && km.isKeyguardLocked) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        launchMain()
                    }
                },
            )
        } else {
            launchMain()
        }
    }
}

@Composable
private fun LockScreenPlayerScreen(
    playerState: PlayerUiState,
    blurConfig: SamsungBlurConfig,
    isLiked: Boolean,
    onAppPillClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onSelectQueueTrack: (Track) -> Unit,
) {
    val activeTrack = playerState.currentTrack ?: return
    val colors = OneUiTheme.colors
    var showQueueSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = showQueueSheet) {
        showQueueSheet = false
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (playerState.isPlaying) 1f else NowPlayingMetrics.PausedArtworkScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "lockScreenArtworkScale",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Exact live frosted fluid background matching the expanded in-app Now Playing player
        NativeBlurredCoverBackdrop(
            imageUrl = activeTrack.thumbnailUrl,
            title = activeTrack.title,
            blurRadius = 76.dp,
            scrimAlpha = 0.48f,
            bottomScrimExtra = -0.18f,
            topScrimExtra = 0.36f,
            fluidBottomProgress = 1f,
            fluidGlowProgress = 1f,
            fluidExpandProgress = 1f,
            showFrostedTexture = true,
            blurConfig = blurConfig,
            cornerRadius = 0.dp,
            useSamsungBlur = true,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Top centered app pill matching the reference lock-screen header
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("lock_screen_app_pill")
                    .oneUiRecoilClickable(
                        scaleDown = OneUiMotion.RecoilButtonScale,
                        shape = OneUiShapes.Pill,
                        onClick = onAppPillClick,
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(OneUiShapes.Pill)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 0.85.dp,
                            color = Color.White.copy(alpha = 0.34f),
                            shape = OneUiShapes.Pill,
                        )
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiText(
                        text = stringResource(R.string.app_name),
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1.05f))

            // Cover art slot matching NowPlayingMetrics size, radius, and play/pause scale exactly
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(326.dp)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = NowPlayingMetrics.ArtworkSize)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = artworkScale
                            scaleY = artworkScale
                        }
                        .testTag("lock_screen_artwork"),
                ) {
                    ArtworkCard(
                        imageUrl = activeTrack.thumbnailUrl,
                        title = activeTrack.title,
                        shape = NowPlayingMetrics.ArtworkShape,
                        tier = ArtworkTier.LARGE,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Centered title and artist matching the reference hierarchy and app marquee polish
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OneUiText(
                    text = activeTrack.title,
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.08f to Color.Black,
                                    0.92f to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1500,
                            repeatDelayMillis = 1800,
                            velocity = 28.dp,
                        ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                OneUiText(
                    text = activeTrack.artist,
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.08f to Color.Black,
                                    0.92f to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1500,
                            repeatDelayMillis = 1800,
                            velocity = 28.dp,
                        ),
                )
            }

            Spacer(modifier = Modifier.weight(1.9f))

            // Primary transport controls row positioned like the screenshot (Previous | Play/Pause | Next)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("lock_screen_previous_button")
                        .semantics { contentDescription = "Previous track" }
                        .oneUiDirectionalPress(
                            scaleDown = 0.90f,
                            shape = CircleShape,
                            onClick = onSkipPrevious,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_skip_previous,
                        contentDescription = "Previous track",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("lock_screen_play_pause_button")
                        .semantics {
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play"
                        }
                        .oneUiDirectionalPress(
                            scaleDown = 0.90f,
                            shape = CircleShape,
                            onClick = onTogglePlayPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = if (playerState.isPlaying) {
                            R.drawable.ic_oui_control_pause
                        } else {
                            R.drawable.ic_oui_control_play
                        },
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("lock_screen_next_button")
                        .semantics { contentDescription = "Next track" }
                        .oneUiDirectionalPress(
                            scaleDown = 0.90f,
                            shape = CircleShape,
                            onClick = onSkipNext,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    OneUiIcon(
                        resId = R.drawable.ic_oui_skip_next,
                        contentDescription = "Next track",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Bottom 4-icon bar keeping exact screenshot positions: Shuffle | Queue | Like | Repeat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LockScreenModeButton(
                    iconRes = R.drawable.ic_oui_shuffle,
                    contentDescription = if (playerState.shuffleEnabled) "Shuffle on" else "Shuffle off",
                    isActive = playerState.shuffleEnabled,
                    activeTint = Color.White,
                    inactiveTint = Color.White.copy(alpha = 0.65f),
                    testTag = "lock_screen_shuffle_button",
                    onClick = onToggleShuffle,
                )

                LockScreenModeButton(
                    iconRes = R.drawable.ic_oui_list_audio,
                    contentDescription = "Up Next queue",
                    isActive = showQueueSheet,
                    activeTint = Color.White,
                    inactiveTint = Color.White.copy(alpha = 0.88f),
                    testTag = "lock_screen_queue_button",
                    onClick = { showQueueSheet = !showQueueSheet },
                )

                LockScreenModeButton(
                    iconRes = if (isLiked) R.drawable.ic_oui_heart else R.drawable.ic_oui_heart_outline,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    isActive = false,
                    activeTint = colors.functionalRed,
                    inactiveTint = if (isLiked) colors.functionalRed else Color.White.copy(alpha = 0.88f),
                    testTag = "lock_screen_like_button",
                    onClick = onToggleLike,
                )

                val repeatActive = playerState.repeatMode != RepeatMode.OFF
                val repeatIcon = if (playerState.repeatMode == RepeatMode.ONE) {
                    R.drawable.ic_oui_repeat_1
                } else {
                    R.drawable.ic_oui_repeat
                }
                val repeatLabel = when (playerState.repeatMode) {
                    RepeatMode.OFF -> "Repeat off"
                    RepeatMode.ALL -> "Repeat all"
                    RepeatMode.ONE -> "Repeat one"
                }
                LockScreenModeButton(
                    iconRes = repeatIcon,
                    contentDescription = repeatLabel,
                    isActive = repeatActive,
                    activeTint = Color.White,
                    inactiveTint = Color.White.copy(alpha = 0.65f),
                    testTag = "lock_screen_repeat_button",
                    onClick = onCycleRepeat,
                )
            }
        }

        // Inline frosted Up Next queue sheet on the lock screen
        AnimatedVisibility(
            visible = showQueueSheet,
            enter = fadeIn(tween(200, easing = OneUiMotion.StandardEasing)),
            exit = fadeOut(tween(180, easing = OneUiMotion.StandardEasing)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showQueueSheet = false },
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(
                    visible = showQueueSheet,
                    enter = slideInVertically(
                        tween(280, easing = OneUiMotion.StandardEasing),
                    ) { it } + fadeIn(tween(200, easing = OneUiMotion.StandardEasing)),
                    exit = slideOutVertically(
                        tween(210, easing = OneUiMotion.StandardEasing),
                    ) { it } + fadeOut(tween(180, easing = OneUiMotion.StandardEasing)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .clip(OneUiShapes.Dialog)
                            .background(colors.surface.copy(alpha = 0.94f))
                            .border(
                                width = 0.75.dp,
                                color = colors.floatingBorderTop,
                                shape = OneUiShapes.Dialog,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {},
                            )
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 12.dp)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.onSurfaceLowest.copy(alpha = 0.35f)),
                        )
                        OneUiText(
                            text = "Up Next",
                            color = colors.onSurfaceHighest,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val queueItems = playerState.queue.ifEmpty { listOf(activeTrack) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(
                                items = queueItems,
                                key = { idx, item -> "${idx}_${item.id}" },
                            ) { idx, track ->
                                val isCurrent = idx == playerState.currentIndex || track.id == activeTrack.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(OneUiShapes.RowThumb)
                                        .background(
                                            if (isCurrent) colors.surfacePill else Color.Transparent,
                                        )
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilListScale,
                                            shape = OneUiShapes.RowThumb,
                                            onClick = {
                                                onSelectQueueTrack(track)
                                                showQueueSheet = false
                                            },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ArtworkCard(
                                        imageUrl = track.thumbnailUrl,
                                        title = track.title,
                                        size = 44.dp,
                                        shape = OneUiShapes.MiniThumb,
                                        tier = ArtworkTier.SMALL,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OneUiText(
                                            text = track.title,
                                            color = if (isCurrent) colors.primaryHigh else colors.onSurfaceHighest,
                                            fontSize = 14.5.sp,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        OneUiText(
                                            text = track.artist,
                                            color = colors.onSurfaceLowest,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockScreenModeButton(
    iconRes: Int,
    contentDescription: String,
    isActive: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .size(width = 52.dp, height = 48.dp)
            .testTag(testTag)
            .semantics { this.contentDescription = contentDescription }
            .oneUiDirectionalPress(
                scaleDown = 0.90f,
                shape = CircleShape,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        OneUiIcon(
            resId = iconRes,
            contentDescription = contentDescription,
            tint = if (isActive) activeTint else inactiveTint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (isActive) activeTint else Color.Transparent),
        )
    }
}
