package app.nearly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nearly.data.Favorite
import app.nearly.engine.Fmt
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.theme.Nearly
import kotlin.math.roundToInt

/** Emoji you can pin on a saved place. The first is the default and means "use the travel mode icon". */
val PlaceEmoji = listOf("📍", "🏠", "🏢", "🚉", "🎓", "🏥", "🛒", "❤️", "🏖️", "⛰️", "🛕", "☕")

/** A saved place's badge: its emoji if one was picked, otherwise the travel mode icon. */
@Composable
fun PlaceBadge(fav: Favorite, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 42.dp) {
    if (fav.emoji == PlaceEmoji.first()) {
        IconTile(fav.defaultMode.icon(), Nearly.colors.primary, modifier, size)
    } else {
        Box(
            modifier.size(size).clip(RoundedCornerShape(size * 0.32f))
                .background(Nearly.colors.primary.copy(alpha = if (Nearly.colors.isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) { Text(fav.emoji, fontSize = (size.value * 0.48f).sp) }
    }
}

/** Bottom sheet to rename a saved place, give it an emoji, and set how you usually get there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceEditorSheet(
    fav: Favorite,
    onDismiss: () -> Unit,
    onSave: (Favorite) -> Unit,
    onDelete: (Favorite) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Nearly.colors.bg,
    ) { PlaceEditor(fav, onSave, onDelete) }
}

/** The editor itself, separate from the sheet so it can be previewed and rendered on its own. */
@Composable
fun PlaceEditor(fav: Favorite, onSave: (Favorite) -> Unit, onDelete: (Favorite) -> Unit) {
    val c = Nearly.colors
    var name by remember { mutableStateOf(fav.place.name) }
    var emoji by remember { mutableStateOf(fav.emoji) }
    var mode by remember { mutableStateOf(fav.defaultMode) }
    var radius by remember { mutableIntStateOf(fav.radiusMeters) }
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlaceBadge(fav.copy(emoji = emoji, defaultMode = mode), size = 52.dp)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text("Saved place", style = MaterialTheme.typography.labelLarge, color = c.textMuted)
                Text(
                    name.ifBlank { fav.place.name }, style = MaterialTheme.typography.titleLarge, color = c.text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }

        NearlyField(name, { name = it.take(40) }, "Name", isError = name.isBlank())

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlaceEmoji.forEach { e ->
                val on = e == emoji
                Box(
                    Modifier.size(46.dp)
                        .bouncyClick(pressed = 0.88f) { emoji = e }
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (on) c.primary.copy(alpha = 0.16f) else c.surface)
                        .border(2.dp, if (on) c.primary else Color.Transparent, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(e, fontSize = 22.sp) }
            }
        }

        ModePicker(mode, { mode = it })

        app.nearly.ui.components.NearlyCard(Modifier.fillMaxWidth()) {
            Text("Wake me", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            BigValue(Fmt.distance(radius.toDouble()), "before I arrive")
            NearlySlider(radius.toFloat(), 300f..10_000f) { radius = (it / 100).roundToInt() * 100 }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                "Delete", onClick = { onDelete(fav) }, icon = Icons.Rounded.DeleteOutline,
                color = c.coral, modifier = Modifier.weight(1f),
            )
            PrimaryButton(
                "Save", enabled = name.isNotBlank(), icon = Icons.Rounded.Check, modifier = Modifier.weight(1.4f),
                onClick = {
                    onSave(fav.copy(place = fav.place.copy(name = name.trim()), emoji = emoji, defaultMode = mode, radiusMeters = radius))
                },
            )
        }
    }
}
