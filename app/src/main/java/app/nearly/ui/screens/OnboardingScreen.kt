package app.nearly.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nearly.R
import app.nearly.data.Settings
import app.nearly.data.TravelMode
import app.nearly.data.TriggerKind
import app.nearly.ui.components.ChipRow
import app.nearly.ui.components.NightBackground
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.motion.Motion
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.floating
import app.nearly.ui.motion.reveal
import app.nearly.ui.theme.Nearly
import app.nearly.ui.theme.NearlyTheme

private const val WELCOME = 0
private const val NAME = 1
private const val TRAVEL = 2
private const val PERMISSIONS = 3

private val WAKE_CHOICES = listOf(500, 1000, 2000, 3000, 5000)

/**
 * First run: a full-screen welcome, your name, how you travel, then the permissions. Always at
 * night, whatever the theme, so it carries on from the opening animation. [started] turns true
 * once that animation is out of the way.
 */
@Composable
fun OnboardingScreen(
    settings: Settings,
    started: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onDone: () -> Unit,
    firstStep: Int = WELCOME,
) = NearlyTheme(forceDark = true) {
    var step by rememberSaveable { mutableIntStateOf(firstStep) }
    BackHandler(enabled = step > WELCOME) { step-- }
    AnimatedContent(
        targetState = step,
        modifier = Modifier.fillMaxSize().background(Nearly.colors.bg),
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(Motion.LONG, easing = Motion.Arrive)) { dir * it / 5 } + fadeIn(tween(Motion.MEDIUM, delayMillis = 60)))
                .togetherWith(slideOutHorizontally(tween(Motion.MEDIUM, easing = Motion.Leave)) { -dir * it / 8 } + fadeOut(tween(Motion.SHORT)))
        },
        label = "onboarding",
    ) { shown ->
        when (shown) {
            WELCOME -> Welcome(started, onStart = { step = NAME }, onRestored = { step = PERMISSIONS })
            NAME -> NameStep(settings.name, onBack = { step = WELCOME }) { name ->
                onChange { it.copy(name = name) }
                step = TRAVEL
            }
            TRAVEL -> TravelStep(settings, onChange, onBack = { step = NAME }, onNext = { step = PERMISSIONS })
            else -> PermissionsScreen(onDone, header = { StepHeader(PERMISSIONS) { step = TRAVEL } })
        }
    }
}

@Composable
private fun Welcome(started: Boolean, onStart: () -> Unit, onRestored: () -> Unit) {
    val context = LocalContext.current
    val restore = rememberRestore(onRestored)
    // The scene drifts closer very slowly, like a train ride.
    val t = rememberInfiniteTransition(label = "ride")
    val drift by t.animateFloat(1f, 1.06f, infiniteRepeatable(tween(14_000, easing = Motion.Move), RepeatMode.Reverse), label = "drift")
    val night = Nearly.colors.bg
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val short = maxHeight < 660.dp
        Image(
            painterResource(R.drawable.welcome_night),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            // On tall screens the sides are cut: keep the pin in view.
            alignment = BiasAlignment(0.3f, -1f),
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = drift; scaleY = drift },
        )
        Box(Modifier.fillMaxWidth().height(220.dp).background(Brush.verticalGradient(listOf(night.copy(alpha = 0.75f), Color.Transparent))))
        if (!started) return@BoxWithConstraints
        Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = if (short) 16.dp else 32.dp).reveal(0),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.widget_brand), null, Modifier.size(if (short) 48.dp else 60.dp))
            Spacer(Modifier.width(14.dp))
            Text("Nearly", style = if (short) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium, color = Color.White)
        }
        // The night rises behind the words, however tall they are, so they never sit on the picture itself.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to night.copy(alpha = 0.88f), 0.5f to night, 1f to night))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = if (short) 56.dp else 90.dp, bottom = if (short) 4.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (short) "Sleep through the ride" else "Sleep through\nthe ride",
                style = if (short) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.reveal(2),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Pick your stop and close your eyes. Nearly wakes you just before you get there.",
                style = if (short) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
                modifier = Modifier.reveal(3),
            )
            Spacer(Modifier.height(if (short) 16.dp else 24.dp))
            PrimaryButton("Get started", onStart, Modifier.reveal(4).fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.reveal(5).fillMaxWidth().height(52.dp).bouncyClick(onClick = restore)
                    .clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) { Text("Restore a backup", style = MaterialTheme.typography.labelLarge, color = Color.White) }
            Row(Modifier.reveal(6).padding(top = 6.dp)) {
                SmallLink("Privacy policy") { openUrl(context, AboutInfo.PRIVACY) }
                SmallLink("Terms of use") { openUrl(context, AboutInfo.TERMS) }
            }
        }
    }
}

@Composable
private fun SmallLink(text: String, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
    )
}

@Composable
private fun NameStep(saved: String, onBack: () -> Unit, onNext: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(saved) }
    val focus = LocalFocusManager.current
    fun next(value: String) { focus.clearFocus(); onNext(value.trim()) }
    Question(
        NAME, "What should we call you?", "Nearly greets you by name. It stays on this phone.", onBack,
        art = {
            Image(
                painterResource(R.drawable.char_waking), null,
                Modifier.reveal(1).height(230.dp).fillMaxWidth().floating(amplitude = 4),
            )
        },
        actions = {
            PrimaryButton("Continue", { next(name) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
            Text(
                "Skip", style = MaterialTheme.typography.labelLarge, color = Nearly.colors.textMuted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(CircleShape).clickable { next("") }.padding(vertical = 15.dp),
            )
        },
    ) {
        NearlyField(
            name, { name = it.take(Settings.MAX_NAME) }, "Your name", Modifier.reveal(3),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { if (name.isNotBlank()) next(name) }),
        )
    }
}

@Composable
private fun TravelStep(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    val hello = settings.name.trim().let { if (it.isEmpty()) "How do you usually travel?" else "Hi $it, how do you usually travel?" }
    Question(
        TRAVEL, hello, "New trips start with this. You can change it for any trip.", onBack,
        actions = { PrimaryButton("Continue", onNext, Modifier.fillMaxWidth()) },
    ) {
        TravelMode.entries.chunked(3).forEachIndexed { i, row ->
            Row(Modifier.reveal(2 + i), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { mode ->
                    ModeCard(mode, mode == settings.defaultMode, Modifier.weight(1f)) { onChange { it.copy(defaultMode = mode) } }
                }
            }
        }
        Column(Modifier.reveal(4).padding(top = 14.dp)) {
            Text("How far ahead should we wake you?", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            Spacer(Modifier.height(12.dp))
            ChipRow(
                items = WAKE_CHOICES,
                selected = settings.defaults.radiusMeters,
                label = { if (it < 1000) "$it m" else "${it / 1000} km" },
                onSelect = { m -> onChange { it.copy(defaults = it.defaults.copy(radiusMeters = m, trigger = TriggerKind.DISTANCE)) } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ModeCard(mode: TravelMode, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Nearly.colors
    val bg by animateColorAsState(if (on) c.primary else c.surfaceHigh, tween(Motion.MEDIUM), label = "modeBg")
    val edge by animateColorAsState(if (on) c.cyan else Color.Transparent, tween(Motion.MEDIUM), label = "modeEdge")
    Column(
        modifier
            .bouncyClick(pressed = 0.94f, onClick = onClick)
            .semantics { selected = on }
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .border(1.5.dp, edge, RoundedCornerShape(22.dp))
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(mode.icon(), null, tint = Color.White, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(8.dp))
        Text(mode.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
    }
}

/** One question on the night sky: progress on top, the answer in the middle, buttons at the bottom above the keyboard. */
@Composable
private fun Question(
    step: Int,
    title: String,
    body: String,
    onBack: () -> Unit,
    art: @Composable () -> Unit = {},
    actions: @Composable () -> Unit,
    answer: @Composable () -> Unit,
) {
    NightBackground {
        // Faint here, so they never compete with the words.
        Stars(Modifier.fillMaxSize().graphicsLayer { alpha = 0.4f })
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
            StepHeader(step, onBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 20.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                art()
                Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.reveal(1))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.reveal(2))
                Spacer(Modifier.height(8.dp))
                answer()
            }
            actions()
        }
    }
}

/** Back button and one bar per question, filled up to the current one. */
@Composable
private fun StepHeader(step: Int, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
        Spacer(Modifier.width(16.dp))
        Row(
            Modifier.weight(1f).clearAndSetSemantics { contentDescription = "Step $step of $PERMISSIONS" },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(PERMISSIONS) { i ->
                Box(
                    Modifier.weight(1f).height(5.dp).clip(CircleShape)
                        .background(if (i < step) Nearly.colors.cyan else Color.White.copy(alpha = 0.16f)),
                )
            }
        }
    }
}
