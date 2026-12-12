package com.example.videodownloader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TopRightDownloadButton(
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    val palette = rememberAppAccentPalette()
    val haptics = LocalHapticFeedback.current

    Box(
        modifier = Modifier.padding(end = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (badgeCount > 0) palette.accentContainer else palette.surface,
            border = BorderStroke(
                width = 1.dp,
                color = if (badgeCount > 0) palette.accentBorder else palette.border
            ),
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.download),
                    contentDescription = "Downloads Queue",
                    colorFilter = ColorFilter.tint(if (badgeCount > 0) palette.accent else palette.textPrimary),
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        if (badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = palette.accent,
                border = BorderStroke(1.5.dp, palette.canvas),
                modifier = Modifier
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                        color = palette.onAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 9.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
