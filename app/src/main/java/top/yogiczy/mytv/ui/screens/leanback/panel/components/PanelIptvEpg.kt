package top.yogiczy.mytv.ui.screens.leanback.panel.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyListState
import androidx.tv.foundation.lazy.list.items
import androidx.tv.material3.ListItemDefaults
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yogiczy.mytv.data.entities.Epg
import top.yogiczy.mytv.data.entities.EpgProgramme
import top.yogiczy.mytv.data.entities.EpgProgramme.Companion.isEnded
import top.yogiczy.mytv.data.entities.EpgProgramme.Companion.isLive
import top.yogiczy.mytv.data.entities.EpgProgrammeList
import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.ui.theme.LeanbackTheme
import top.yogiczy.mytv.ui.utils.handleLeanbackKeyEvents
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max

@Composable
fun LeanbackPanelIptvEpgDialog(
    modifier: Modifier = Modifier,
    showDialogProvider: () -> Boolean = { false },
    onDismissRequest: () -> Unit = {},
    iptvProvider: () -> Iptv = { Iptv() },
    epgProvider: () -> Epg = { Epg() },
    initialProgrammeProvider: () -> EpgProgramme? = { null },
    onProgrammePlayback: (Iptv, EpgProgramme) -> Unit = { _, _ -> },
    onUserAction: () -> Unit = {}
) {
    if (showDialogProvider()) {
        val iptv = iptvProvider()
        val epg = epgProvider()
        val playbackSupported = epg.catchupSource.ifBlank { iptv.catchupSource }.isNotEmpty()

        AlertDialog(
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            confirmButton = {},
            title = { Text("${iptv.channelName}节目单") },
            text = {
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                var hasFocused by remember(iptv) { mutableStateOf(false) }

                val initialProgramme = initialProgrammeProvider()
                    ?.takeIf { it in epg.programmes }
                val initialProgrammeIndex = if (initialProgramme != null) {
                    epg.programmes.indexOf(initialProgramme)
                } else {
                    epg.programmes.indexOfFirst { it.isLive() }
                }

                val listState = TvLazyListState(
                    max(0, initialProgrammeIndex - 2))

                LaunchedEffect(listState) {
                    snapshotFlow { listState.isScrollInProgress }
                        .distinctUntilChanged()
                        .collect { _ -> onUserAction() }
                }

                TvLazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    if (epg.programmes.isNotEmpty()) {
                        items(epg.programmes, key = { it.hashCode() }) { programme ->
                            var isFocused by remember { mutableStateOf(false) }
                            val focusRequester = remember { FocusRequester() }

                            val canPlayback = playbackSupported
                                && programme.args.isNotEmpty()
                                && programme.isEnded()
                            val isCurrentPlayback = programme == initialProgramme

                            LaunchedEffect(Unit) {
                                val shouldFocus = if (initialProgramme != null) {
                                    programme == initialProgramme
                                } else {
                                    programme.isLive()
                                }
                                if (shouldFocus && !hasFocused) {
                                    hasFocused = true
                                    focusRequester.requestFocus()
                                }
                            }

                            CompositionLocalProvider(
                                LocalContentColor provides if (isFocused) MaterialTheme.colorScheme.background
                                else MaterialTheme.colorScheme.onBackground
                            ) {
                                androidx.tv.material3.ListItem(
                                    modifier = Modifier
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
                                        .handleLeanbackKeyEvents(
                                            onSelect = {
                                                if (!isFocused) focusRequester.requestFocus()
                                                else if (canPlayback) {
                                                    onProgrammePlayback(iptv, programme)
                                                }
                                            },
                                        ),
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                        focusedContainerColor = MaterialTheme.colorScheme.onBackground,
                                        selectedContainerColor = Color.Transparent,
                                    ),
                                    selected = programme.isLive() || isCurrentPlayback,
                                    onClick = {
                                        if (canPlayback) onProgrammePlayback(iptv, programme)
                                    },
                                    headlineContent = {
                                        Text(
                                            text = programme.title,
                                            maxLines = if (isFocused) Int.MAX_VALUE else 1,
                                        )
                                    },
                                    overlineContent = {
                                        val start = timeFormat.format(programme.startAt)
                                        val end = timeFormat.format(programme.endAt)
                                        Text(
                                            text = "$start  ~ $end",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.alpha(0.8f),
                                        )
                                    },
                                    trailingContent = {
                                        if (programme.isLive()) {
                                            ProgrammeStatus(
                                                icon = Icons.Default.PlayArrow,
                                                text = "直播中",
                                            )
                                        } else if (canPlayback) {
                                            ProgrammeStatus(
                                                icon = Icons.Default.Replay,
                                                text = if (isCurrentPlayback) "回看中" else "回看",
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    } else {
                        item {
                            var isFocused by remember { mutableStateOf(false) }
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(Unit) {
                                focusRequester.requestFocus()
                            }

                            CompositionLocalProvider(
                                LocalContentColor provides if (isFocused) MaterialTheme.colorScheme.background
                                else MaterialTheme.colorScheme.onBackground
                            ) {
                                androidx.tv.material3.ListItem(
                                    modifier = Modifier
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { isFocused = it.isFocused || it.hasFocus },
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                        focusedContainerColor = MaterialTheme.colorScheme.onBackground,
                                        selectedContainerColor = Color.Transparent,
                                    ),
                                    selected = true,
                                    onClick = { },
                                    headlineContent = {
                                        Text(
                                            text = "当前频道暂无节目",
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun ProgrammeStatus(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text(text)
    }
}

@Preview(device = "id:Android TV (720p)")
@Composable
private fun LeanbackIptvEpgDialogPreview() {
    LeanbackTheme {
        LeanbackPanelIptvEpgDialog(
            showDialogProvider = { true },
            iptvProvider = { Iptv.EXAMPLE },
            epgProvider = {
                Epg(
                    "CCTV1",
                    EpgProgrammeList(
                        listOf(
                            EpgProgramme(
                                startAt = System.currentTimeMillis() - 2000000,
                                endAt = System.currentTimeMillis() - 1000000,
                                title = "新闻联播"
                            ),
                            EpgProgramme(
                                startAt = System.currentTimeMillis() - 1000000,
                                endAt = System.currentTimeMillis() + 1000000,
                                title = "新闻联播1"
                            ),
                            EpgProgramme(
                                startAt = System.currentTimeMillis() + 1000000,
                                endAt = System.currentTimeMillis() + 2000000,
                                title = "新闻联播2"
                            ),
                        )
                    ),
                )
            },
        )
    }
}
