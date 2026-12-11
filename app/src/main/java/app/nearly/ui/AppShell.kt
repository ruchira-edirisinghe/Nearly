package app.nearly.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.nearly.ui.motion.Motion
import app.nearly.ui.motion.pressScale
import app.nearly.ui.theme.Nearly

enum class Tab(val icon: ImageVector, val label: String) {
    HOME(Icons.Rounded.Home, "Home"),
    TRIPS(Icons.Rounded.Route, "Trips"),
    STATS(Icons.Rounded.BarChart, "Stats"),
    SETTINGS(Icons.Rounded.Tune, "Settings"),
}

/** Bottom bar from the kit: four icons and a raised blue "+" square in the middle. */
@Composable
fun BottomBar(current: Tab, onTab: (Tab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nearly.colors
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.BottomCenter) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.2f))
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabButton(Tab.HOME, current, onTab)
            TabButton(Tab.TRIPS, current, onTab)
            Spacer(Modifier.size(64.dp))
            TabButton(Tab.STATS, current, onTab)
            TabButton(Tab.SETTINGS, current, onTab)
        }
        val addInteraction = remember { MutableInteractionSource() }
        val addDown by addInteraction.collectIsPressedAsState()
        val turn by animateFloatAsState(if (addDown) 90f else 0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow), label = "addTurn")
        Box(
            Modifier
                .offset(y = (-26).dp)
                .pressScale(addInteraction, pressed = 0.88f)
                .size(62.dp)
                .shadow(14.dp, RoundedCornerShape(20.dp), spotColor = c.primary)
                .clip(RoundedCornerShape(20.dp))
                .background(c.primary)
                .clickable(interactionSource = addInteraction, indication = null, onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, "Plan a trip", tint = Color.White, modifier = Modifier.size(30.dp).rotate(turn))
        }
    }
}

@Composable
private fun TabButton(tab: Tab, current: Tab, onTab: (Tab) -> Unit) {
    val on = tab == current
    val c = Nearly.colors
    val interaction = remember { MutableInteractionSource() }
    val pill by animateColorAsState(
        if (on) c.primary.copy(alpha = if (c.isDark) 0.25f else 0.12f) else Color.Transparent,
        tween(Motion.MEDIUM), label = "tabPill",
    )
    val tint by animateColorAsState(if (on) c.primary else c.textMuted, tween(Motion.MEDIUM), label = "tabTint")
    // The chosen icon pops up a touch; the dot grows in under it.
    val pop by animateFloatAsState(if (on) 1.12f else 1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow), label = "tabPop")
    val dot by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.5f), label = "tabDot")
    Column(
        Modifier
            .pressScale(interaction, pressed = 0.9f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null) { onTab(tab) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon, tab.label, tint = tint, modifier = Modifier.scale(pop))
        }
        Box(Modifier.padding(top = 3.dp).size(4.dp).scale(dot).clip(CircleShape).background(c.primary))
    }
}
