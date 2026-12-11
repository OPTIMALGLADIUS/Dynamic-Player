package com.dynamic.musicplayer.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dynamic.musicplayer.online.OnlineMusicUiState
import com.dynamic.musicplayer.online.OnlineTrack

private data class BrowseCategory(
    val title: String,
    val query: String,
    val colors: List<Color>,
)

private val browseCategories = listOf(
    BrowseCategory(
        "Trending",
        "trending music",
        listOf(Color(0xFFF4A184), Color(0xFFE75B4A)),
    ),
    BrowseCategory(
        "Pop",
        "pop hits",
        listOf(Color(0xFFF3B6D2), Color(0xFFD96C9E)),
    ),
    BrowseCategory(
        "Hip-Hop",
        "hip hop",
        listOf(Color(0xFF9FB0CC), Color(0xFF48597A)),
    ),
    BrowseCategory(
        "Chill",
        "chill songs",
        listOf(Color(0xFF9BD5C3), Color(0xFF4A9B87)),
    ),
    BrowseCategory(
        "Rock",
        "rock classics",
        listOf(Color(0xFFD98F7E), Color(0xFF743A31)),
    ),
    BrowseCategory(
        "Dance",
        "dance party",
        listOf(Color(0xFFB8A7E8), Color(0xFF6A51B5)),
    ),
    BrowseCategory(
        "Romance",
        "romantic songs",
        listOf(Color(0xFFF4C1AE), Color(0xFFD97878)),
    ),
    BrowseCategory(
        "Focus",
        "focus instrumental",
        listOf(Color(0xFFA6C9E8), Color(0xFF4D76A5)),
    ),
)

@Composable
fun SearchScreen(
    online: OnlineMusicUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onPlayOnline: (List<OnlineTrack>, Int) -> Unit,
) {
    val browsing = online.query.isBlank()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = "Find a song, an artist, or a mood",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                EchoSearchField(
                    value = online.query,
                    onValueChange = onQueryChange,
                    onSubmit = onSubmit,
                )
            }
        }

        if (browsing) {
            item {
                SectionHeader(title = "Browse all")
            }
            items(browseCategories.chunked(2)) { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    rowItems.forEach { category ->
                        GradientCategoryCard(
                            title = category.title,
                            colors = category.colors,
                            modifier = Modifier
                                .weight(1f)
                                .height(98.dp),
                            onClick = {
                                onQueryChange(category.query)
                                onSubmit()
                            },
                        )
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (browsing) "Trending now" else online.heading,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                if (!browsing) {
                    TextButton(onClick = onRetry) {
                        Text("Refresh")
                    }
                }
            }
        }

        when {
            online.loading -> item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Searching YouTube Music…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            online.error != null && online.results.isEmpty() -> item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = online.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = onRetry) {
                        Text("Try again")
                    }
                }
            }

            else -> itemsIndexed(
                items = online.results,
                key = { _, track -> track.videoId },
            ) { index, track ->
                OnlineTrackRow(
                    track = track,
                    onClick = { onPlayOnline(online.results, index) },
                )
            }
        }
    }
}
