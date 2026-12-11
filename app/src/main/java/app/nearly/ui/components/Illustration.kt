package app.nearly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nearly.R
import app.nearly.ui.motion.floating
import app.nearly.ui.theme.Nearly

/** Night-time illustrations, all on the same navy so they sit as little windows in either theme. */
enum class Art(@DrawableRes val res: Int) {
    TRIPS(R.drawable.illus_trips_empty),
    PLACES(R.drawable.illus_places_empty),
    SETUP(R.drawable.illus_setup),
    STATS(R.drawable.illus_stats_empty),
}

private val ArtNight = Color(0xFF0D1222)

/** An illustration in a rounded night "window" that drifts gently up and down. */
@Composable
fun Illustration(art: Art, modifier: Modifier = Modifier, height: Dp = 180.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(ArtNight),
    ) {
        Image(
            painterResource(art.res),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                // A touch of zoom so the drift never shows an edge.
                .graphicsLayer { scaleX = 1.06f; scaleY = 1.06f }
                .floating(amplitude = 4),
        )
    }
}

/** Friendly empty state: an illustration with a short title and a line of help under it. */
@Composable
fun EmptyState(art: Art, title: String, body: String, modifier: Modifier = Modifier, height: Dp = 170.dp) {
    NearlyCard(modifier.fillMaxWidth(), padding = 10.dp) {
        Illustration(art, height = height)
        Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }
    }
}
