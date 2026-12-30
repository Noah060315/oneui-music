package com.noah060315.oneuimusic.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import coil3.compose.AsyncImage
import com.noah060315.oneuimusic.R
import com.noah060315.oneuimusic.data.LocalLibraryState
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.ArtworkTier
import com.noah060315.oneuimusic.ui.components.OneUiDialog
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiIcon
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.OneUiLoadingIndicator
import com.noah060315.oneuimusic.ui.components.OneUiText
import com.noah060315.oneuimusic.ui.components.OneUiTextField
import com.noah060315.oneuimusic.ui.components.oneUiDirectionalPress
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.components.rememberOneUiBottomContentPadding
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme

private val OneUiDividerInset = 68.dp
private val ViewingAreaHeight = 196.dp
private val CollapsedHeaderHeight = 56.dp

/**
 * Menu screen designed around Samsung's One UI principles:
 * - Upper Viewing Area with centered large title & glanceable subtitle that smoothly collapses
 *   into a compact pinned app bar as the user scrolls.
 * - Lower Interaction Area organized into distinct rounded Focus Blocks (26dp cards)
 *   for Account and Library, with a right-aligned One UI settings gear opening [SettingsScreen].
 */
@Composable
fun MenuScreen(
    preferences: UserPreferences,
    accountState: AccountState,
    localLibraryState: LocalLibraryState = LocalLibraryState(),
    hasMiniPlayer: Boolean = false,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSwitchAccount: (AccountOption) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenOfflineLibrary: () -> Unit = {},
    onOpenLibraryCard: (MediaCardItem) -> Unit,
    onCardLongPress: (MediaCardItem) -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val bottomPadding = rememberOneUiBottomContentPadding(
        showBottomNav = true,
        hasMiniPlayer = hasMiniPlayer,
    )

    var showPlaylists by remember { mutableStateOf(false) }
    var showAlbums by remember { mutableStateOf(false) }
    var showArtists by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showAccountSwitcher by remember { mutableStateOf(false) }

    val collapseRangePx = with(density) { (ViewingAreaHeight - CollapsedHeaderHeight).toPx() }
    val collapseProgress by remember(collapseRangePx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                collapseRangePx <= 0f -> 0f
                else -> (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }

    if (showCreatePlaylistDialog) {
        OneUiDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = "New playlist",
            confirmText = "Create",
            confirmEnabled = newPlaylistName.trim().isNotEmpty(),
            onConfirm = {
                onCreatePlaylist(newPlaylistName.trim())
                newPlaylistName = ""
                showCreatePlaylistDialog = false
            },
            dismissText = "Cancel",
            onDismissAction = { showCreatePlaylistDialog = false },
        ) {
            OneUiTextField(
                value = newPlaylistName,
                onValueChange = { newPlaylistName = it },
                placeholder = "Playlist title",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showAccountSwitcher) {
        OneUiDialog(
            onDismissRequest = { showAccountSwitcher = false },
            title = "Switch account",
            confirmText = "Close",
            onConfirm = { showAccountSwitcher = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                accountState.availableAccounts.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(OneUiShapes.MiniThumb)
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = OneUiShapes.MiniThumb,
                                onClick = {
                                    showAccountSwitcher = false
                                    onSwitchAccount(option)
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccountAvatar(avatarUrl = option.avatarUrl, size = 38.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            OneUiText(
                                text = option.name,
                                color = colors.onSurfaceHighest,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = option.channelHandle ?: option.byline
                            if (!sub.isNullOrBlank()) {
                                OneUiText(
                                    text = sub,
                                    color = colors.onSurfaceLowest,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (option.isSelected) {
                            OneUiIcon(
                                resId = R.drawable.ic_oui_selected,
                                contentDescription = "Active account",
                                tint = colors.primaryHigh,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    val library = accountState.library
    val likedCount = if (accountState.isSignedIn) library.likedSongs.size else preferences.likedTracks.size
    val historyCount = if (accountState.isSignedIn) library.history.size else preferences.recentTracks.size
    val isPremium = accountState.isPremium

    Box(
        modifier = modifier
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
            // 1. One UI Viewing Area
            item(key = "menu_viewing_area") {
                val viewingAlpha = (1f - collapseProgress * 1.45f).coerceIn(0f, 1f)
                val viewingShift = collapseProgress * 28f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(ViewingAreaHeight)
                        .graphicsLayer {
                            alpha = viewingAlpha
                            translationY = viewingShift
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        OneUiText(
                            text = "Menu",
                            color = colors.onSurfaceHighest,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiText(
                            text = if (accountState.isSignedIn) {
                                accountState.profile?.name ?: "YouTube Music connected"
                            } else {
                                "Library, playback & appearance"
                            },
                            color = colors.onSurfaceLowest,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 2. Focus Block: Account (with right-corner One UI settings gear icon)
            item(key = "account_group") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OneUiText(
                        text = "Account",
                        color = colors.onSurfaceLowest,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("menu_settings_button")
                            .semantics { contentDescription = "Settings" }
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilButtonScale,
                                shape = CircleShape,
                                onClick = onOpenSettings,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_settings_outline,
                            contentDescription = "Settings",
                            tint = colors.onSurfaceHigh,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
                OneUiGroupedCard {
                    if (!accountState.isSignedIn) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OneUiIconBadge(
                                    iconRes = R.drawable.ic_oui_contact_outline,
                                    tint = colors.primaryHigh,
                                    size = 44.dp,
                                    iconSize = 26.dp,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    OneUiText(
                                        text = "YouTube Music",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    OneUiText(
                                        text = "Sync songs, playlists, and history",
                                        color = colors.onSurfaceLowest,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("menu_sign_in_button")
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilButtonScale,
                                        shape = OneUiShapes.Pill,
                                        onClick = onSignInClick,
                                    )
                                    .background(colors.primary, OneUiShapes.Pill),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiText(
                                    text = "Sign in",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    } else {
                        val profile = accountState.profile
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AccountAvatar(avatarUrl = profile?.avatarUrl, size = 48.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OneUiText(
                                    text = profile?.name ?: "YouTube Music",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = profile?.channelHandle
                                    ?: profile?.email
                                    ?: "Connected"
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OneUiText(
                                        text = subtitle,
                                        color = colors.primaryHigh,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isPremium) {
                                        Box(
                                            modifier = Modifier
                                                .background(colors.primary.copy(alpha = 0.18f), OneUiShapes.Pill)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            OneUiText(
                                                text = "Premium",
                                                color = colors.primaryHigh,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                softWrap = false,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                            if (library.isLoading || accountState.isAuthenticating) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiLoadingIndicator(
                                        color = colors.primaryHigh,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("menu_refresh_library_button")
                                        .oneUiRecoilClickable(
                                            scaleDown = OneUiMotion.RecoilButtonScale,
                                            shape = CircleShape,
                                            onClick = onRefreshLibrary,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OneUiIcon(
                                        resId = R.drawable.ic_oui_refresh,
                                        contentDescription = "Refresh library",
                                        tint = colors.onSurfaceLow,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        if (accountState.availableAccounts.size > 1) {
                            OneUiInsetDivider(startInset = OneUiDividerInset)
                            OneUiSettingsRow(
                                iconRes = R.drawable.ic_oui_accounts_backup,
                                iconTint = colors.primaryHigh,
                                title = "Switch account",
                                subtitle = "${accountState.availableAccounts.size} available",
                                valueHighlight = true,
                                onClick = { showAccountSwitcher = true },
                            )
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            iconRes = R.drawable.ic_oui_leave,
                            iconTint = colors.functionalRed,
                            title = "Sign out",
                            subtitle = "Remove session from this device",
                            showChevron = false,
                            onClick = onSignOutClick,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 3. Focus Block: Library
            item(key = "library_group") {
                OneUiFocusBlockHeader(
                    if (accountState.isSignedIn) "YouTube Music library" else "Library",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OneUiQuickLibraryTile(
                        iconRes = R.drawable.ic_oui_heart,
                        iconTint = colors.functionalRed,
                        title = "Liked songs",
                        countLabel = "$likedCount saved",
                        onClick = onOpenLikedSongs,
                        modifier = Modifier.weight(1f),
                    )
                    OneUiQuickLibraryTile(
                        iconRes = R.drawable.ic_oui_recent_outline,
                        iconTint = colors.primaryHigh,
                        title = if (accountState.isSignedIn) "History" else "Recent",
                        countLabel = "$historyCount tracks",
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                OneUiGroupedCard {
                    val localSubtitle = when {
                        !localLibraryState.hasPermission -> "Tap to allow access"
                        localLibraryState.isLoading -> "Scanning audio files..."
                        localLibraryState.tracks.isEmpty() -> "No audio files found"
                        else -> "${localLibraryState.tracks.size} songs"
                    }
                    OneUiSettingsRow(
                        iconRes = R.drawable.ic_oui_phone_outline,
                        iconTint = Color(0xFF28B59B),
                        title = "On this device",
                        subtitle = localSubtitle,
                        valueHighlight = localLibraryState.hasPermission && localLibraryState.tracks.isNotEmpty(),
                        onClick = onOpenOfflineLibrary,
                        modifier = Modifier.testTag("menu_on_this_device_row"),
                    )
                }

                if (accountState.isSignedIn) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OneUiGroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilListScale,
                                    shape = RoundedCornerShape(0.dp),
                                    onClick = { showPlaylists = !showPlaylists },
                                )
                                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OneUiIconBadge(
                                iconRes = R.drawable.ic_oui_list_audio,
                                tint = colors.primaryHigh,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OneUiText(
                                    text = "Playlists",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                OneUiText(
                                    text = "${library.playlists.size} playlists",
                                    color = colors.primaryHigh,
                                    fontSize = 12.5.sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("menu_create_playlist_button")
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilButtonScale,
                                        shape = CircleShape,
                                        onClick = { showCreatePlaylistDialog = true },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                OneUiIcon(
                                    resId = R.drawable.ic_oui_add,
                                    contentDescription = "Create playlist",
                                    tint = colors.primaryHigh,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            OneUiIcon(
                                resId = if (showPlaylists) R.drawable.ic_oui_arrow_up else R.drawable.ic_oui_arrow_down,
                                contentDescription = if (showPlaylists) "Collapse playlists" else "Expand playlists",
                                tint = colors.muted,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(20.dp),
                            )
                        }
                        AnimatedVisibility(
                            visible = showPlaylists && library.playlists.isNotEmpty(),
                            enter = fadeIn(tween(180, easing = OneUiMotion.AlphaEasing)) +
                                expandVertically(tween(220, easing = OneUiMotion.StandardEasing)),
                            exit = fadeOut(tween(140, easing = OneUiMotion.AlphaEasing)) +
                                shrinkVertically(tween(180, easing = OneUiMotion.StandardEasing)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.playlists.forEachIndexed { idx, item ->
                                    MiniCardListItem(
                                        item = item,
                                        onClick = { onOpenLibraryCard(item) },
                                        onLongClick = { onCardLongPress(item) },
                                    )
                                    if (idx < library.playlists.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
                                }
                            }
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            iconRes = R.drawable.ic_oui_audio_2_outline,
                            iconTint = colors.accentIndigo,
                            title = "Saved albums",
                            subtitle = "${library.albums.size} albums",
                            valueHighlight = true,
                            trailingIconRes = if (showAlbums) R.drawable.ic_oui_arrow_up else R.drawable.ic_oui_arrow_down,
                            onClick = { showAlbums = !showAlbums },
                        )
                        AnimatedVisibility(
                            visible = showAlbums && library.albums.isNotEmpty(),
                            enter = fadeIn(tween(180, easing = OneUiMotion.AlphaEasing)) +
                                expandVertically(tween(220, easing = OneUiMotion.StandardEasing)),
                            exit = fadeOut(tween(140, easing = OneUiMotion.AlphaEasing)) +
                                shrinkVertically(tween(180, easing = OneUiMotion.StandardEasing)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.albums.forEachIndexed { idx, item ->
                                    MiniCardListItem(
                                        item = item,
                                        onClick = { onOpenLibraryCard(item) },
                                        onLongClick = { onCardLongPress(item) },
                                    )
                                    if (idx < library.albums.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
                                }
                            }
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            iconRes = R.drawable.ic_oui_group_outline,
                            iconTint = Color(0xFF28B59B),
                            title = "Artists",
                            subtitle = "${library.artists.size} subscribed",
                            valueHighlight = true,
                            trailingIconRes = if (showArtists) R.drawable.ic_oui_arrow_up else R.drawable.ic_oui_arrow_down,
                            onClick = { showArtists = !showArtists },
                        )
                        AnimatedVisibility(
                            visible = showArtists && library.artists.isNotEmpty(),
                            enter = fadeIn(tween(180, easing = OneUiMotion.AlphaEasing)) +
                                expandVertically(tween(220, easing = OneUiMotion.StandardEasing)),
                            exit = fadeOut(tween(140, easing = OneUiMotion.AlphaEasing)) +
                                shrinkVertically(tween(180, easing = OneUiMotion.StandardEasing)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.artists.forEachIndexed { idx, item ->
                                    MiniCardListItem(
                                        item = item,
                                        onClick = { onOpenLibraryCard(item) },
                                        onLongClick = { onCardLongPress(item) },
                                    )
                                    if (idx < library.artists.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!library.errorMessage.isNullOrBlank()) {
                    OneUiText(
                        text = library.errorMessage,
                        color = colors.functionalRed,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }

        // Solid status bar backdrop so scrolling content never bleeds behind system icons
        Spacer(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(colors.background)
                .windowInsetsTopHeight(WindowInsets.statusBars),
        )

        // Pinned compact One UI App Bar fading in cleanly as the Viewing Area collapses
        val barAlpha = ((collapseProgress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (barAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = barAlpha * 0.96f))
                    .statusBarsPadding()
                    .height(CollapsedHeaderHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(start = OneUiSpacing.ScreenHorizontal + 4.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OneUiText(
                        text = "Menu",
                        color = colors.onSurfaceHighest.copy(alpha = barAlpha),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .semantics { contentDescription = "Settings" }
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilButtonScale,
                                shape = CircleShape,
                                onClick = onOpenSettings,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        OneUiIcon(
                            resId = R.drawable.ic_oui_settings_outline,
                            contentDescription = "Settings",
                            tint = colors.onSurfaceHigh.copy(alpha = barAlpha),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OneUiFocusBlockHeader(text: String) {
    OneUiText(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun OneUiIconBadge(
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
private fun OneUiQuickLibraryTile(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    title: String,
    countLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Column(
        modifier = modifier
            .clip(OneUiShapes.SectionCard)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilCardScale,
                shape = OneUiShapes.SectionCard,
                onClick = onClick,
            )
            .background(colors.surface, OneUiShapes.SectionCard)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneUiIconBadge(iconRes = iconRes, tint = iconTint, size = 38.dp, iconSize = 21.dp)
        Column {
            OneUiText(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            OneUiText(
                text = countLabel,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AccountAvatar(
    avatarUrl: String?,
    size: Dp,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    if (!avatarUrl.isNullOrBlank()) {
        val request = remember(context, avatarUrl) {
            ArtworkCache.buildRequest(context, avatarUrl)
        }
        AsyncImage(
            model = request,
            contentDescription = "Account avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceContainer),
        )
    } else {
        OneUiIconBadge(
            iconRes = R.drawable.ic_oui_contact_outline,
            tint = colors.primaryHigh,
            size = size,
            iconSize = size * 0.62f,
        )
    }
}

@Composable
private fun MiniCardListItem(
    item: MediaCardItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiDirectionalPress(
                scaleDown = 0.98f,
                maxTiltDegrees = 2f,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkCard(
            imageUrl = item.thumbnailUrl,
            title = item.title,
            size = 42.dp,
            shape = OneUiShapes.MiniThumb,
            tier = ArtworkTier.SMALL,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            OneUiText(
                text = item.title,
                color = colors.onSurfaceHighest,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OneUiText(
                text = item.subtitle,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OneUiSettingsRow(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    valueHighlight: Boolean = false,
    showChevron: Boolean = true,
    @DrawableRes trailingIconRes: Int = R.drawable.ic_oui_arrow_right,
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
        OneUiIconBadge(iconRes = iconRes, tint = iconTint)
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            OneUiIcon(
                resId = trailingIconRes,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
