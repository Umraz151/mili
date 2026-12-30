package com.mili.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mili.app.core.PendingAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmSheet(action: PendingAction, onAnswer: (Boolean) -> Unit) {
    val p = LocalMiliPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { onAnswer(false) },
        sheetState = sheetState,
        containerColor = p.sheet,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f),
        dragHandle = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .padding(top = 10.dp, bottom = 4.dp)
                        .size(width = 38.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(p.border)
                )
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.good.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = p.good, fontSize = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        action.title,
                        color = p.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(action.subtitle, color = p.faint, fontSize = 12.5.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(p.cardAlt)
                    .border(1.dp, p.border, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                SectionLabel("Action")
                Spacer(Modifier.height(7.dp))
                Text(action.body, color = p.text, fontSize = 14.5.sp, lineHeight = 21.sp)
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "🔒  Sending, posting, paying and deleting always ask you first.",
                color = p.faint,
                fontSize = 11.5.sp
            )

            Spacer(Modifier.height(16.dp))
            GradientButton(action.primaryLabel) { onAnswer(true) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Cancel", Modifier.weight(1f)) { onAnswer(false) }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}
