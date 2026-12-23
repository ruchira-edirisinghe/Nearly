package app.nearly.ui.screens

import app.nearly.ui.components.Art
import app.nearly.ui.components.Illustration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import app.nearly.ui.motion.reveal
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.nearly.BuildConfig
import app.nearly.tracking.Notifications
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.theme.Nearly

object Perms {
    fun location(c: Context) = granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
    fun notifications(c: Context) = Build.VERSION.SDK_INT < 33 || granted(c, Manifest.permission.POST_NOTIFICATIONS)
    fun fullScreen(c: Context) = Notifications.canUseFullScreen(c)
    fun battery(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    fun essentials(c: Context) = location(c) && notifications(c) && fullScreen(c)
    private fun granted(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

    /** Brands known to kill background apps unless autostart / "no restrictions" is set by hand. */
    val aggressiveOem: Boolean
        get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "vivo", "realme", "oneplus", "samsung", "tecno", "infinix")
}

@SuppressLint("BatteryLife")
@Composable
fun PermissionsScreen(onDone: () -> Unit, header: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    // Re-check after every grant and whenever we come back from a settings page.
    val loc = remember(refresh) { Perms.location(context) }
    val notif = remember(refresh) { Perms.notifications(context) }
    val fsi = remember(refresh) { Perms.fullScreen(context) }
    val bat = remember(refresh) { Perms.battery(context) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Nearly.colors.bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        header()
        Illustration(Art.SETUP, Modifier.reveal(0), height = 200.dp)
        Text("Before your first trip", style = MaterialTheme.typography.headlineMedium, color = Nearly.colors.text)
        Text(
            "Nearly has to keep working with the screen off in your pocket. These make sure the alarm actually rings.",
            style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.textMuted,
        )
        Spacer(Modifier.height(4.dp))

        PermRow(
            Modifier.reveal(1),
            Icons.Rounded.MyLocation, Nearly.colors.primary, "Location", "Finds you while you plan, and follows you to your stop during a trip, even with Nearly closed or the screen off.",
            done = loc, required = true,
        ) {
            locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        PermRow(
            Modifier.reveal(2),
            Icons.Rounded.NotificationsActive, Nearly.colors.violet, "Notifications", "Shows distance left and rings the alarm.",
            done = notif, required = true,
        ) {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PermRow(
            Modifier.reveal(3),
            Icons.Rounded.AlarmOn, Nearly.colors.coral, "Full-screen alarm", "Lets the alarm light up the lock screen.",
            done = fsi, required = true,
        ) {
            if (Build.VERSION.SDK_INT >= 34) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")),
                )
            }
        }
        PermRow(
            Modifier.reveal(4),
            Icons.Rounded.BatteryChargingFull, Nearly.colors.green, "No battery limits", "Stops Android pausing Nearly mid-trip.",
            done = bat, required = false,
        ) {
            openBatterySettings(context)
        }
        if (Perms.aggressiveOem) {
            NearlyCard(color = Nearly.colors.amber.copy(alpha = 0.14f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.RocketLaunch, Nearly.colors.amber)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${Build.MANUFACTURER} phones need one more step", style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
                        Text(
                            "In App info › Battery, choose \"No restrictions\" / \"Unrestricted\", and turn on Autostart if your phone has it.",
                            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Open App info",
                    style = MaterialTheme.typography.labelLarge, color = Nearly.colors.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                            )
                        }
                        .padding(vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            if (loc && notif && fsi) "Let's go" else "Continue anyway",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            enabled = loc,
        )
        if (!loc) {
            Text("Location is required: without it Nearly can't tell when you're close.", style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }
    }
}

/** One tap in the GitHub edition; on Play, which restricts that dialog, the system's list of apps. */
private fun openBatterySettings(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    val first = if (BuildConfig.SELF_UPDATE) direct else list
    runCatching { context.startActivity(first) }.onFailure { runCatching { context.startActivity(list) } }
}

@Composable
private fun PermRow(modifier: Modifier, icon: ImageVector, tint: Color, title: String, body: String, done: Boolean, required: Boolean, onClick: () -> Unit) {
    NearlyCard(modifier, onClick = if (done) null else onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title + if (required) "" else " · recommended", style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
                Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
            }
            Spacer(Modifier.width(8.dp))
            // "Allow" pops into a green tick once the permission is granted.
            AnimatedContent(
                targetState = done,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.45f), initialScale = 0.4f) + fadeIn())
                        .togetherWith(scaleOut(targetScale = 0.6f) + fadeOut())
                },
                label = "granted",
            ) { granted ->
                if (granted) {
                    Icon(
                        Icons.Rounded.Check, "Done", tint = Color.White,
                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Nearly.colors.green).padding(5.dp),
                    )
                } else {
                    Text("Allow", style = MaterialTheme.typography.labelLarge, color = Nearly.colors.primary)
                }
            }
        }
    }
}
