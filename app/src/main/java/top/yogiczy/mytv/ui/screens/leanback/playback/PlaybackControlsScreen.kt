package top.yogiczy.mytv.ui.screens.leanback.playback

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ButtonDefaults
import kotlinx.coroutines.delay
import top.yogiczy.mytv.data.entities.EpgProgramme
import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.ui.rememberLeanbackChildPadding
import top.yogiczy.mytv.ui.screens.leanback.video.LeanbackVideoPlayerState
import top.yogiczy.mytv.ui.utils.handleLeanbackKeyEvents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SEEK_STEP_MS = 10_000L
private const val LONG_SEEK_STEP_MS = 60_000L
private const val CONTROLS_HIDE_DELAY_MS = 5_000L

@Composable
fun LeanbackPlaybackControlsScreen(
    modifier: Modifier = Modifier,
    visible: Boolean,
    onVisibleChange: (Boolean) -> Unit,
    iptv: Iptv,
    programme: EpgProgramme,
    playerState: LeanbackVideoPlayerState,
    onOpenProgrammeGuide: () -> Unit,
    onBackToLive: () -> Unit,
) {
    val childPadding = rememberLeanbackChildPadding()
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    var interactionVersion by remember { mutableIntStateOf(0) }
    var focusControlsWhenShown by remember { mutableStateOf(false) }

    fun showControls(focusControls: Boolean = false) {
        focusControlsWhenShown = focusControls
        interactionVersion++
        onVisibleChange(true)
    }

    fun seekBy(offsetMs: Long) {
        playerState.seekBy(offsetMs)
        showControls()
    }

    LaunchedEffect(programme) {
        onVisibleChange(true)
        rootFocusRequester.requestFocus()
    }

    LaunchedEffect(visible, focusControlsWhenShown) {
        if (visible && focusControlsWhenShown) {
            focusControlsWhenShown = false
            playPauseFocusRequester.requestFocus()
        } else if (!visible) {
            focusControlsWhenShown = false
            rootFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(visible, playerState.isPlaying, rootFocused, interactionVersion) {
        if (visible && playerState.isPlaying && rootFocused) {
            delay(CONTROLS_HIDE_DELAY_MS)
            onVisibleChange(false)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(rootFocusRequester)
            .onFocusChanged { rootFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val isMediaKey = code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                    || code == KeyEvent.KEYCODE_MEDIA_PLAY
                    || code == KeyEvent.KEYCODE_MEDIA_PAUSE
                    || code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
                    || code == KeyEvent.KEYCODE_MEDIA_REWIND

                if (!isMediaKey) return@onPreviewKeyEvent false
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
                    when (code) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> playerState.togglePlayPause()
                        KeyEvent.KEYCODE_MEDIA_PLAY -> playerState.play()
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> playerState.pause()
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> seekBy(SEEK_STEP_MS)
                        KeyEvent.KEYCODE_MEDIA_REWIND -> seekBy(-SEEK_STEP_MS)
                    }
                    showControls()
                }
                true
            }
            .handleLeanbackKeyEvents(
                key = programme,
                onLeft = { if (rootFocused) seekBy(-SEEK_STEP_MS) },
                onLongLeft = { if (rootFocused) seekBy(-LONG_SEEK_STEP_MS) },
                onRight = { if (rootFocused) seekBy(SEEK_STEP_MS) },
                onLongRight = { if (rootFocused) seekBy(LONG_SEEK_STEP_MS) },
                onUp = { if (rootFocused) showControls() },
                onDown = { if (rootFocused) showControls(focusControls = true) },
                onSelect = {
                    if (rootFocused) {
                        if (visible) playerState.togglePlayPause() else showControls()
                        interactionVersion++
                    }
                },
                onSettings = {
                    onVisibleChange(true)
                    onOpenProgrammeGuide()
                },
                onGuide = {
                    onVisibleChange(true)
                    onOpenProgrammeGuide()
                },
            ),
    ) {
        if (visible) {
            val effectiveDuration = playerState.durationMs.takeIf { it > 0 }
                ?: (programme.endAt - programme.startAt).coerceAtLeast(0)
            val progress = if (effectiveDuration > 0) {
                (playerState.positionMs.toFloat() / effectiveDuration).coerceIn(0f, 1f)
            } else {
                0f
            }
            val dateFormat = remember { SimpleDateFormat("MM月dd日 HH:mm", Locale.getDefault()) }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.84f))
                    .padding(
                        start = childPadding.start,
                        end = childPadding.end,
                        top = 24.dp,
                        bottom = childPadding.bottom,
                    ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "回看 · ${iptv.channelName}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = programme.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    text = "${dateFormat.format(Date(programme.startAt))} - ${dateFormat.format(Date(programme.endAt))}",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 2.dp),
                )

                Box(
                    modifier = Modifier
                        .padding(top = 18.dp)
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(8.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(playerState.positionMs),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = formatDuration(effectiveDuration),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlaybackActionButton(
                        icon = Icons.Default.FastRewind,
                        label = "10秒",
                        rootFocusRequester = rootFocusRequester,
                        onSelect = { seekBy(-SEEK_STEP_MS) },
                    )
                    PlaybackActionButton(
                        icon = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        label = if (playerState.isPlaying) "暂停" else "继续",
                        focusRequester = playPauseFocusRequester,
                        rootFocusRequester = rootFocusRequester,
                        onSelect = {
                            playerState.togglePlayPause()
                            interactionVersion++
                        },
                    )
                    PlaybackActionButton(
                        icon = Icons.Default.FastForward,
                        label = "10秒",
                        rootFocusRequester = rootFocusRequester,
                        onSelect = { seekBy(SEEK_STEP_MS) },
                    )
                    PlaybackActionButton(
                        icon = Icons.Default.List,
                        label = "节目单",
                        rootFocusRequester = rootFocusRequester,
                        onSelect = onOpenProgrammeGuide,
                    )
                    PlaybackActionButton(
                        icon = Icons.Default.LiveTv,
                        label = "返回直播",
                        rootFocusRequester = rootFocusRequester,
                        onSelect = onBackToLive,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackActionButton(
    icon: ImageVector,
    label: String,
    rootFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSelect: () -> Unit,
) {
    val actionFocusRequester = focusRequester ?: remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    androidx.tv.material3.Button(
        onClick = {},
        shape = ButtonDefaults.shape(shape = MaterialTheme.shapes.small),
        modifier = modifier
            .focusRequester(actionFocusRequester)
            .focusProperties { up = rootFocusRequester }
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .handleLeanbackKeyEvents(
                onSelect = {
                    if (isFocused) onSelect() else actionFocusRequester.requestFocus()
                },
            ),
    ) {
        androidx.tv.material3.Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        androidx.tv.material3.Text(text = label, maxLines = 1)
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}
