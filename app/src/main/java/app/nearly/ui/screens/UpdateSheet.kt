package app.nearly.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.nearly.BuildConfig
import app.nearly.R
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.theme.Nearly
import app.nearly.update.Release
import app.nearly.update.UpdateState

/** Bottom sheet offering a new version: what's new, then download and install in place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(
    state: UpdateState,
    tripRunning: Boolean,
    onUpdate: (Release) -> Unit,
    onLater: () -> Unit,
    onSkip: (Release) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onLater,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Nearly.colors.bg,
    ) { UpdateCard(state, tripRunning, onUpdate, onLater, onSkip) }
}

@Composable
fun UpdateCard(
    state: UpdateState,
    tripRunning: Boolean,
    onUpdate: (Release) -> Unit,
    onLater: () -> Unit,
    onSkip: (Release) -> Unit,
) {
    val c = Nearly.colors
    val context = LocalContext.current
    val release = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Installing -> state.release
        is UpdateState.Failed -> state.release
        else -> null
    } ?: return
    var needsPermission by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.widget_brand), null, Modifier.size(56.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("UPDATE AVAILABLE", style = MaterialTheme.typography.labelSmall, color = c.primary)
                Text("Nearly ${release.version}", style = MaterialTheme.typography.headlineSmall, color = c.text)
                Text(
                    "You have ${BuildConfig.VERSION_NAME}" + (if (release.sizeBytes > 0) " · ${release.sizeBytes / 1_000_000} MB download" else ""),
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                )
            }
        }

        if (release.notes.isNotBlank()) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) { ReleaseNotes(release.notes) }
        }

        AnimatedContent(state::class, label = "update-status") { kind ->
            when (kind) {
                UpdateState.Downloading::class -> {
                    val p = (state as? UpdateState.Downloading)?.progress ?: 0f
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { p }, color = c.primary, trackColor = c.surfaceHigh,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        )
                        Text("Downloading… ${(p * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                }
                UpdateState.Installing::class ->
                    Text("Opening the installer…", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                UpdateState.Failed::class ->
                    Text((state as? UpdateState.Failed)?.message.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = c.coral)
                else -> when {
                    tripRunning -> Text(
                        "Finish your trip first: installing restarts Nearly, which would stop the alarm.",
                        style = MaterialTheme.typography.bodyMedium, color = c.amber,
                    )
                    needsPermission -> Text(
                        "Allow Nearly to install updates in the screen that opened, then come back and tap Update.",
                        style = MaterialTheme.typography.bodyMedium, color = c.amber,
                    )
                    else -> Spacer(Modifier.height(0.dp))
                }
            }
        }

        val busy = state is UpdateState.Downloading || state is UpdateState.Installing
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onSkip(release) }, enabled = !busy) {
                Text("Skip this version", color = if (busy) c.textMuted.copy(alpha = 0.5f) else c.textMuted)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onLater, enabled = !busy) { Text("Later", color = if (busy) c.textMuted.copy(alpha = 0.5f) else c.primary) }
            PrimaryButton(
                if (state is UpdateState.Failed) "Try again" else "Update",
                icon = Icons.Rounded.SystemUpdate,
                enabled = !busy && !tripRunning,
                onClick = {
                    if (!canInstall(context)) {
                        needsPermission = true
                        openInstallPermission(context)
                    } else {
                        needsPermission = false
                        onUpdate(release)
                    }
                },
            )
        }
    }
}

/** Just enough Markdown for release notes: headings, bullets and **bold**. */
@Composable
private fun ReleaseNotes(markdown: String) {
    val c = Nearly.colors
    markdown.lines().map { it.trimEnd() }.filter { it.isNotBlank() && !it.startsWith("![") }.take(40).forEach { line ->
        when {
            line.startsWith("#") -> Text(
                line.trimStart('#', ' '), style = MaterialTheme.typography.titleSmall, color = c.text,
                modifier = Modifier.padding(top = 4.dp),
            )
            line.trimStart().startsWith("- ") || line.trimStart().startsWith("* ") -> Row {
                Text("•", style = MaterialTheme.typography.bodyMedium, color = c.primary, modifier = Modifier.width(16.dp))
                Text(inline(line.trimStart().drop(2)), style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
            }
            else -> Text(inline(line), style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
        }
    }
}

private fun inline(text: String) = buildAnnotatedString {
    // Links become their text; **bold** stays bold.
    val clean = text.replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1").replace("`", "")
    val parts = clean.split("**")
    parts.forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part) } else append(part)
    }
}

private fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

private fun openInstallPermission(context: Context) {
    runCatching {
        context.startActivity(
            Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** One line for Settings describing where the update check is. */
fun updateStatusLine(state: UpdateState): String = when (state) {
    UpdateState.Checking -> "Checking…"
    UpdateState.UpToDate -> "You're on the latest version (${BuildConfig.VERSION_NAME})"
    is UpdateState.Available -> "Nearly ${state.release.version} is ready to install"
    is UpdateState.Downloading -> "Downloading Nearly ${state.release.version}… ${(state.progress * 100).toInt()}%"
    is UpdateState.Installing -> "Installing Nearly ${state.release.version}…"
    is UpdateState.Failed -> state.message
    UpdateState.Idle -> "Nearly ${BuildConfig.VERSION_NAME} · tap to check"
}
