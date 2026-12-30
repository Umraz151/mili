package com.mili.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mili.app.Graph
import com.mili.app.core.Perms
import com.mili.app.core.Phase
import com.mili.app.core.SessionState
import com.mili.app.service.MiliService

enum class Screen { SETUP, PERMISSIONS, HOME, SESSION, SETTINGS }

@Composable
fun MiliRoot(themeMode: Int, onThemeChange: (Int) -> Unit, startAt: String? = null) {
    val p = LocalMiliPalette.current
    val context = LocalContext.current
    var screen by remember {
        mutableStateOf(
            when (startAt) {
                "settings" -> Screen.SETTINGS
                "permissions" -> Screen.PERMISSIONS
                "session" -> Screen.SESSION
                "setup" -> Screen.SETUP
                else -> if (Graph.prefs.apiKey.isBlank()) Screen.SETUP else Screen.HOME
            }
        )
    }
    var tick by remember { mutableStateOf(0) }
    val phase by SessionState.phase.collectAsState()
    val pending by SessionState.pending.collectAsState()
    val notice by SessionState.notice.collectAsState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        tick++
        if (granted) {
            MiliService.start(context)
            SessionState.resetSession()
            screen = Screen.SESSION
        } else {
            SessionState.notice.value = "Mili needs the microphone to hear you."
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }

    fun beginSession() {
        if (!Perms.mic(context)) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Perms.notifications(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        MiliService.start(context)
        SessionState.resetSession()
        screen = Screen.SESSION
    }

    LaunchedEffect(phase) {
        if (phase == Phase.IDLE && screen == Screen.SESSION) {
            screen = Screen.HOME
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                if (p.dark) {
                    Brush.verticalGradient(
                        listOf(Color(0xFF070A11), Color(0xFF05060A), Color(0xFF080A14))
                    )
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFF7F9FD), Color(0xFFF1F4FA)))
                }
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            when (screen) {
                Screen.SETUP -> SetupScreen(
                    onSaved = { screen = Screen.PERMISSIONS },
                    onBack = { if (Graph.prefs.apiKey.isNotBlank()) screen = Screen.SETTINGS }
                )
                Screen.PERMISSIONS -> PermissionsScreen(
                    onDone = { screen = Screen.HOME },
                    onChanged = { tick++ }
                )
                Screen.HOME -> HomeScreen(
                    tick = tick,
                    phase = phase,
                    notice = notice,
                    onTalk = { beginSession() },
                    onSettings = { screen = Screen.SETTINGS },
                    onFixPermissions = { screen = Screen.PERMISSIONS }
                )
                Screen.SESSION -> SessionScreen(
                    phase = phase,
                    onStop = {
                        MiliService.stop(context)
                        SessionState.resetSession()
                        screen = Screen.HOME
                    }
                )
                Screen.SETTINGS -> SettingsScreen(
                    themeMode = themeMode,
                    onThemeChange = onThemeChange,
                    onPermissions = { screen = Screen.PERMISSIONS },
                    onChangeKey = { screen = Screen.SETUP },
                    onBack = { screen = Screen.HOME }
                )
            }
        }

        if (pending != null) {
            ConfirmSheet(
                action = pending!!,
                onAnswer = { ok ->
                    com.mili.app.core.ConfirmGate.answer(ok)
                }
            )
        }
    }
}

@Composable
fun BottomBar(selected: Screen, onSelect: (Screen) -> Unit) {
    val p = LocalMiliPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(p.card)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(Screen.HOME to "Home", Screen.SETTINGS to "Settings").forEach { (target, label) ->
            val active = selected == target
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (active) p.cardAlt else Color.Transparent)
                    .clickable { onSelect(target) },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (active) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(p.accent)
                        )
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        label,
                        color = if (active) p.text else p.faint,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    tick: Int,
    phase: Phase,
    notice: String?,
    onTalk: () -> Unit,
    onSettings: () -> Unit,
    onFixPermissions: () -> Unit
) {
    val p = LocalMiliPalette.current
    val context = LocalContext.current
    val accessOn = remember(tick) { Perms.accessibility(context) }
    val micOn = remember(tick) { Perms.mic(context) }

    Column(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiliMark(30.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "MILI",
                color = p.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.weight(1f))
            Pill(
                text = if (accessOn) "Screen reading on" else "Screen reading off",
                dot = if (accessOn) p.good else p.warn
            )
        }

        Spacer(Modifier.height(28.dp))
        Text("Hey Mohammed", color = p.dim, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "What should Mili do?",
            color = p.text,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            lineHeight = 36.sp
        )

        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .clickable { onTalk() }
            ) {
                Orb(214.dp, phase = Phase.IDLE)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Tap and just say it",
            modifier = Modifier.fillMaxWidth(),
            color = p.dim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )

        if (!accessOn || !micOn) {
            Spacer(Modifier.height(18.dp))
            GlassCard {
                Text(
                    if (!micOn) "Microphone is off" else "Mili cannot see your screen yet",
                    color = p.text,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    if (!micOn) "Turn on the microphone and Mili can hear you."
                    else "Turn on Mili screen control and Mili can tap and type for you.",
                    color = p.dim,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                GhostButton("Fix it", Modifier.fillMaxWidth()) { onFixPermissions() }
            }
        }

        if (notice != null) {
            Spacer(Modifier.height(14.dp))
            GlassCard {
                Text(notice, color = p.warn, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Try saying")
        Spacer(Modifier.height(10.dp))
        val ideas = listOf(
            "Open WhatsApp and message Ammi",
            "What is on my screen?",
            "Scroll Instagram for me",
            "Read my last email"
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ideas.forEach { idea ->
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.card)
                        .border(1.dp, p.border, RoundedCornerShape(14.dp))
                        .clickable { onTalk() }
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Text(idea, color = p.dim, fontSize = 12.5.sp)
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Every action asks first", color = p.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Sending, posting, paying and deleting always stop for your yes.",
                        color = p.dim,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            "Open source · MIT licence",
            modifier = Modifier.fillMaxWidth(),
            color = p.faint,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
    }
    Box(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        BottomBar(Screen.HOME) { target ->
            if (target == Screen.SETTINGS) onSettings()
        }
    }
    }
}

@Composable
fun SessionScreen(phase: Phase, onStop: () -> Unit) {
    val p = LocalMiliPalette.current
    val youSaid by SessionState.youSaid.collectAsState()
    val miliSays by SessionState.miliSays.collectAsState()
    val steps by SessionState.steps.collectAsState()
    val reading by SessionState.screenReading.collectAsState()
    val notice by SessionState.notice.collectAsState()

    val label = when (phase) {
        Phase.CONNECTING -> "CONNECTING"
        Phase.LISTENING -> "LISTENING"
        Phase.THINKING -> "THINKING"
        Phase.SPEAKING -> "SPEAKING"
        Phase.ACTING -> "WORKING ON YOUR PHONE"
        Phase.ERROR -> "SOMETHING WENT WRONG"
        Phase.IDLE -> "ENDED"
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Live session")
            Spacer(Modifier.weight(1f))
            Pill(
                text = if (reading) "Screen reading on" else "Screen reading off",
                dot = if (reading) p.good else p.warn
            )
        }

        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Orb(232.dp, phase = phase)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            label,
            modifier = Modifier.fillMaxWidth(),
            color = p.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.4.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(18.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (youSaid.isNotBlank()) {
                GlassCard {
                    SectionLabel("You said")
                    Spacer(Modifier.height(8.dp))
                    Text(youSaid, color = p.text, fontSize = 17.sp, lineHeight = 24.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(Graph.prefs.language)
                        Pill("Voice: ${Graph.prefs.voice}")
                    }
                }
            }
            if (miliSays.isNotBlank()) {
                GlassCard {
                    SectionLabel("Mili")
                    Spacer(Modifier.height(8.dp))
                    Text(miliSays, color = p.text, fontSize = 15.5.sp, lineHeight = 22.sp)
                }
            }
            if (steps.isNotEmpty()) {
                GlassCard {
                    SectionLabel("What Mili is doing")
                    Spacer(Modifier.height(10.dp))
                    steps.takeLast(6).forEach { step ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (step.ok) p.accent else p.warn)
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(step.text, color = p.dim, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(7.dp))
                    }
                }
            }
            notice?.let { text ->
                GlassCard {
                    Text(text, color = p.warn, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(p.card)
                    .clickable { onStop() },
                contentAlignment = Alignment.Center
            ) {
                Text("✕", color = p.text, fontSize = 22.sp)
            }
            Spacer(Modifier.width(22.dp))
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(p.accent, p.accent2, p.accent3)))
                    .clickable { onStop() },
                contentAlignment = Alignment.Center
            ) {
                Text("■", color = Color.White, fontSize = 20.sp)
            }
            Spacer(Modifier.width(22.dp))
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(p.card)
                    .clickable { },
                contentAlignment = Alignment.Center
            ) {
                Text("···", color = p.text, fontSize = 20.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        CenterNotice("Stop always works. The bubble stays on screen while you use other apps.")
        Spacer(Modifier.height(18.dp))
    }
}
