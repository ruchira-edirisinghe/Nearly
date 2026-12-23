package app.nearly.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nearly.BuildConfig
import app.nearly.R
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.floating
import app.nearly.ui.motion.reveal
import app.nearly.ui.theme.Nearly
import java.time.Year

/** Who made Nearly, where to find them, the licence, and everyone whose work it stands on. */
object AboutInfo {
    const val AUTHOR = "Ruchira Edirisinghe"
    const val PORTFOLIO = "https://ruchiraedirisinghe.vercel.app"
    const val REPO = "https://github.com/ruchira-edirisinghe/Nearly"
    const val PRIVACY = "$REPO/blob/main/PRIVACY.md"
    const val TERMS = "$REPO/blob/main/TERMS.md"
    const val FIRST_YEAR = 2026

    /** "© 2026 Ruchira Edirisinghe", or "© 2026–2027 …" in later years. */
    fun copyright(year: Int = Year.now().value) =
        "© " + (if (year > FIRST_YEAR) "$FIRST_YEAR–$year" else "$FIRST_YEAR") + " $AUTHOR"

    data class Credit(val name: String, val what: String, val licence: String, val url: String)

    val credits = listOf(
        Credit("OpenStreetMap", "Map data and map tiles, © OpenStreetMap contributors", "ODbL", "https://www.openstreetmap.org/copyright"),
        Credit("OpenRailwayMap", "Railway lines and stations on train trips", "CC BY-SA 2.0", "https://www.openrailwaymap.org/"),
        Credit("Photon by komoot", "Place search and addresses", "Apache 2.0", "https://photon.komoot.io/"),
        Credit("OSRM on FOSSGIS servers", "Road, bike and walking routes", "BSD 2-Clause", "https://routing.openstreetmap.de/"),
        Credit("osmdroid", "The map view", "Apache 2.0", "https://github.com/osmdroid/osmdroid"),
        Credit("Plus Jakarta Sans", "The typeface, by Tokotype", "SIL OFL 1.1", "https://github.com/tokotype/PlusJakartaSans"),
        Credit("Jetpack Compose, Glance and AndroidX", "Screens, widget, animation and app plumbing", "Apache 2.0", "https://developer.android.com/jetpack"),
        Credit("Kotlin and kotlinx", "Language, coroutines and JSON", "Apache 2.0", "https://kotlinlang.org/"),
        Credit("Google Play services", "Fused location", "Android SDK terms", "https://developers.google.com/android/guides/overview"),
        Credit("Material Symbols", "Icons", "Apache 2.0", "https://fonts.google.com/icons"),
    )
}

fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val c = Nearly.colors
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        RoundIconButton(Icons.Rounded.ArrowBack, "Back", onClick = onBack)

        // App
        Column(Modifier.fillMaxWidth().reveal(0), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.widget_brand), null, Modifier.size(96.dp).floating(amplitude = 4))
            Spacer(Modifier.height(10.dp))
            Text("Nearly", style = MaterialTheme.typography.headlineMedium, color = c.text)
            Text("Sleep through the ride", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
            Spacer(Modifier.height(6.dp))
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium, color = c.primary,
                modifier = Modifier.clip(CircleShape).background(c.primary.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        // Maker
        Column(
            Modifier.fillMaxWidth().reveal(1).bouncyClick(pressed = 0.97f) { openUrl(context, AboutInfo.PORTFOLIO) }
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(c.primary, Color(0xFF4E7BFF), c.violet)))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) { Text("RE", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Designed and built by", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                    Text(AboutInfo.AUTHOR, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Language, null, tint = c.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Visit my portfolio", style = MaterialTheme.typography.labelLarge, color = c.primary)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = c.primary, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(AboutInfo.PORTFOLIO.removePrefix("https://"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        }

        // Project
        NearlyCard(Modifier.fillMaxWidth().reveal(2)) {
            LinkLine(Icons.Rounded.Code, c.green, "Source code", "github.com/ruchira-edirisinghe/Nearly") { openUrl(context, AboutInfo.REPO) }
            LinkLine(Icons.Rounded.BugReport, c.amber, "Report a problem", "Open an issue on GitHub") { openUrl(context, AboutInfo.REPO + "/issues") }
            LinkLine(Icons.Rounded.Gavel, c.violet, "MIT License", "Free to use, change and share with the notice") { openUrl(context, AboutInfo.REPO + "/blob/main/LICENSE") }
            LinkLine(Icons.Rounded.Lock, c.cyan, "Privacy policy", "No account, no ads, no analytics. Your trips stay on this phone.") { openUrl(context, AboutInfo.PRIVACY) }
            LinkLine(Icons.Rounded.Description, c.primary, "Terms of use", "Good to know before you rely on an alarm") { openUrl(context, AboutInfo.TERMS) }
        }

        // Credits
        Text("Made with", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.reveal(3).padding(top = 4.dp))
        NearlyCard(Modifier.fillMaxWidth().reveal(3), padding = 8.dp) {
            AboutInfo.credits.forEach { cr ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { openUrl(context, cr.url) }.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(cr.name, style = MaterialTheme.typography.titleSmall, color = c.text)
                        Text(cr.what, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        cr.licence, style = MaterialTheme.typography.labelSmall, color = c.primary,
                        modifier = Modifier.clip(CircleShape).background(c.primary.copy(alpha = 0.10f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Text(
            "App icon, illustrations and the commuter were made for Nearly.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted, modifier = Modifier.reveal(4).padding(horizontal = 4.dp),
        )

        Text(
            AboutInfo.copyright() + "\nNearly is open source under the MIT License.",
            style = MaterialTheme.typography.bodySmall, color = c.textMuted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().reveal(4).padding(vertical = 12.dp),
        )
    }
}

@Composable
private fun LinkLine(icon: ImageVector, tint: Color, title: String, body: String, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = Nearly.colors.textMuted, modifier = Modifier.size(18.dp))
    }
}
