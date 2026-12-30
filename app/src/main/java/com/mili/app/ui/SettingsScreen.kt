package com.mili.app.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mili.app.Graph
import com.mili.app.core.Perms

@Composable
fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalMiliPalette.current
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) p.accent2.copy(alpha = if (p.dark) 0.22f else 0.12f) else p.cardAlt)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            color = if (selected) (if (p.dark) p.accent else p.accent2) else p.dim,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun SettingSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalMiliPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = p.accent2,
            uncheckedThumbColor = if (p.dark) p.faint else Color.White,
            uncheckedTrackColor = p.cardAlt,
            uncheckedBorderColor = p.border
        )
    )
}

@Composable
fun SettingsScreen(
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    onPermissions: () -> Unit,
    onChangeKey: () -> Unit,
    onBack: () -> Unit
) {
    val p = LocalMiliPalette.current
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(Graph.prefs.confirmSends) }
    var bubble by remember { mutableStateOf(Graph.prefs.bubbleEnabled) }
    var speak by remember { mutableStateOf(Graph.prefs.spokenReplies) }
    var voice by remember { mutableStateOf(Graph.prefs.voice) }
    var language by remember { mutableStateOf(Graph.prefs.language) }
    val accessOn = remember { Perms.accessibility(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                color = p.text,
                fontSize = 26.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onBack() }
                    .padding(horizontal = 10.dp)
            )
            Spacer(Modifier.width(6.dp))
            MiliMark(26.dp)
            Spacer(Modifier.width(10.dp))
            Text("MILI", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.5.sp)
        }

        Spacer(Modifier.height(22.dp))
        ScreenTitle("Settings", "Everything Mili does, and how it sounds.")

        Spacer(Modifier.height(22.dp))
        SectionLabel("Theme")
        Spacer(Modifier.height(10.dp))
        GlassCard(padding = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("System", themeMode == 0) { onThemeChange(0) }
                ChoiceChip("Light", themeMode == 1) { onThemeChange(1) }
                ChoiceChip("Dark", themeMode == 2) { onThemeChange(2) }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "System follows your phone. You can change it any time.",
                color = p.faint,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Voice")
        Spacer(Modifier.height(10.dp))
        GlassCard(padding = 12.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    listOf("Kore", "Puck", "Aoede"),
                    listOf("Fenrir", "Charon", "Leda")
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { name ->
                            ChoiceChip(name, voice == name) {
                                voice = name
                                Graph.prefs.voice = name
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Language")
        Spacer(Modifier.height(10.dp))
        GlassCard(padding = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hindi + English", "English", "Hindi").forEach { name ->
                    ChoiceChip(name, language == name) {
                        language = name
                        Graph.prefs.language = name
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Safety")
        Spacer(Modifier.height(10.dp))
        GlassCard(padding = 8.dp) {
            RowItem(
                title = "Ask before sending",
                subtitle = "Sending, posting, paying and deleting always wait for your yes.",
                trailing = {
                    SettingSwitch(confirm) {
                        confirm = it
                        Graph.prefs.confirmSends = it
                    }
                }
            )
            RowItem(
                title = "Floating bubble",
                subtitle = "Keeps Mili one tap away inside other apps.",
                trailing = {
                    SettingSwitch(bubble) {
                        bubble = it
                        Graph.prefs.bubbleEnabled = it
                    }
                }
            )
            RowItem(
                title = "Speak replies",
                subtitle = "Mili talks back out loud. Turn off to read only.",
                trailing = {
                    SettingSwitch(speak) {
                        speak = it
                        Graph.prefs.spokenReplies = it
                    }
                }
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("Phone access")
        Spacer(Modifier.height(10.dp))
        GlassCard(padding = 8.dp) {
            RowItem(
                title = "Screen control",
                subtitle = if (accessOn) "On. Mili can read the screen and act." else "Off. Mili can talk but cannot act.",
                trailing = { Pill(if (accessOn) "On" else "Off", dot = if (accessOn) p.good else p.warn) },
                onClick = onPermissions
            )
            RowItem(
                title = "Google AI Studio key",
                subtitle = if (Graph.prefs.apiKey.isBlank()) "Not set" else "Saved and encrypted on this phone",
                trailing = {
                    Text("Change", color = p.accent, fontSize = 12.5.sp)
                },
                onClick = onChangeKey
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("About")
        Spacer(Modifier.height(10.dp))
        GlassCard {
            Text("Mili 1.0", color = p.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Open source under the MIT licence. Built on Gemini Live from Google AI Studio and Android's accessibility layer. Your key stays on your phone.",
                color = p.dim,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Made for Mohammed",
            modifier = Modifier.fillMaxWidth(),
            color = p.faint,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
    }
}
