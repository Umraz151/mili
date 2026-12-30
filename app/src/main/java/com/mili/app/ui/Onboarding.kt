package com.mili.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mili.app.Graph
import com.mili.app.core.Perms
import kotlinx.coroutines.delay

@Composable
fun SetupScreen(onSaved: () -> Unit, onBack: () -> Unit) {
    val p = LocalMiliPalette.current
    var key by remember { mutableStateOf(Graph.prefs.apiKey) }
    var visible by remember { mutableStateOf(false) }
    val valid = key.trim().length >= 20

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiliMark(34.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                "MILI",
                color = p.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp
            )
        }
        Spacer(Modifier.height(30.dp))
        SectionLabel("Step 1 of 3")
        Spacer(Modifier.height(10.dp))
        Text(
            "Your phone,\non autopilot.",
            color = p.text,
            fontSize = 33.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 38.sp,
            letterSpacing = (-1).sp
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Talk to Mili like a person. It hears you, sees your screen and does the taps, scrolls and typing for you.",
            color = p.dim,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )

        Spacer(Modifier.height(24.dp))
        GlassCard {
            SectionLabel("Google AI Studio key")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("AIza…", color = p.faint, fontSize = 15.sp) },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                trailingIcon = {
                    Text(
                        if (visible) "Hide" else "Show",
                        color = p.accent,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .clickable { visible = !visible }
                            .padding(8.dp)
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.accent,
                    unfocusedBorderColor = p.border,
                    focusedTextColor = p.text,
                    unfocusedTextColor = p.text,
                    cursorColor = p.accent,
                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Free key from aistudio.google.com/apikey. Takes about a minute.",
                color = p.faint,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        Spacer(Modifier.height(18.dp))
        GradientButton("Save key and continue", enabled = valid) {
            Graph.prefs.apiKey = key.trim()
            onSaved()
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔒", fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "Stored encrypted on this device. It never leaves the phone except to call Google. No key is built into the app.",
                color = p.faint,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        Spacer(Modifier.height(20.dp))
        if (Graph.prefs.apiKey.isNotBlank()) {
            Text(
                "Cancel",
                color = p.dim,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBack() },
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
        }
        Text(
            "Open source · MIT licence",
            modifier = Modifier.fillMaxWidth(),
            color = p.faint,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun PermissionsScreen(onDone: () -> Unit, onChanged: () -> Unit) {
    val p = LocalMiliPalette.current
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(700)
            tick++
        }
    }

    val micOn = remember(tick) { Perms.mic(context) }
    val accessOn = remember(tick) { Perms.accessibility(context) }
    val overlayOn = remember(tick) { Perms.overlay(context) }
    val notifOn = remember(tick) { Perms.notifications(context) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onChanged() }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onChanged() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiliMark(30.dp)
            Spacer(Modifier.width(10.dp))
            Text("MILI", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 4.sp)
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Step 2 of 3")
        Spacer(Modifier.height(10.dp))
        ScreenTitle(
            "Allow a few things and Mili can act for you",
            "Each one has a reason. Nothing is on until you turn it on."
        )

        Spacer(Modifier.height(22.dp))
        PermissionRow(
            title = "Microphone",
            subtitle = "So Mili can hear what you say.",
            granted = micOn,
            actionLabel = "Allow"
        ) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Screen control",
            subtitle = "Reads the screen you are on and taps, scrolls and types for you. Mili is listed as \"Mili screen control\".",
            granted = accessOn,
            actionLabel = "Open"
        ) {
            Perms.openAccessibilitySettings(context)
        }
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Floating bubble",
            subtitle = "Keeps Mili one tap away while you are in another app.",
            granted = overlayOn,
            actionLabel = "Allow"
        ) {
            Perms.openOverlaySettings(context)
        }
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            title = "Notifications",
            subtitle = "Shows the Stop button while Mili is listening.",
            granted = notifOn,
            actionLabel = "Allow"
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        Spacer(Modifier.height(22.dp))
        GradientButton("Continue", enabled = micOn) { onDone() }
        Spacer(Modifier.height(12.dp))
        CenterNotice(
            "Screen control is the one that matters. Without it Mili can talk but cannot touch your phone."
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val p = LocalMiliPalette.current
    GlassCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (granted) p.good.copy(alpha = 0.18f) else p.cardAlt),
                contentAlignment = Alignment.Center
            ) {
                Text(if (granted) "✓" else "•", color = if (granted) p.good else p.faint, fontSize = 13.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = p.dim, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(10.dp))
            if (granted) {
                Pill("On", dot = p.good)
            } else {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.cardAlt)
                        .clickable { onAction() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(actionLabel, color = p.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
