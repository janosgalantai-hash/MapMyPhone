package com.mapmyphone.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onComplete: () -> Unit) {
    var step by remember { mutableStateOf(0) }

    val dur = 250

    val phoneAlpha  by animateFloatAsState(if (step >= 1) 1f else 0f, tween(dur), label = "ph")
    val arc1Alpha   by animateFloatAsState(if (step >= 2) 1f else 0f, tween(dur), label = "a1")
    val arc2Alpha   by animateFloatAsState(if (step >= 3) 1f else 0f, tween(dur), label = "a2")
    val arc3Alpha   by animateFloatAsState(if (step >= 4) 1f else 0f, tween(dur), label = "a3")
    val dotAlpha    by animateFloatAsState(if (step >= 5) 1f else 0f, tween(dur), label = "dot")
    val textAlpha   by animateFloatAsState(if (step >= 6) 1f else 0f, tween(400), label = "txt")

    LaunchedEffect(Unit) {
        delay(300);  step = 1
        delay(200);  step = 2
        delay(150);  step = 3
        delay(150);  step = 4
        delay(150);  step = 5
        delay(250);  step = 6
        delay(1200); onComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Canvas(modifier = Modifier.size(200.dp)) {
                val cx = size.width / 2
                val cy = size.height / 2
                val sw = 3.dp.toPx()

                // Phone outline
                val pw = 84.dp.toPx()
                val ph = 126.dp.toPx()
                val pr = 12.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = phoneAlpha),
                    topLeft = Offset(cx - pw / 2, cy - ph / 2),
                    size = Size(pw, ph),
                    cornerRadius = CornerRadius(pr),
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )

                // Home bar
                val barW = 26.dp.toPx()
                val barH = 4.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = phoneAlpha),
                    topLeft = Offset(cx - barW / 2, cy + ph / 2 - 16.dp.toPx()),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barH / 2)
                )

                // WiFi arcs — center slightly above phone center
                val wcy = cy - 6.dp.toPx()

                // Small arc (innermost, draws first)
                val r1 = 11.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = arc1Alpha),
                    topLeft = Offset(cx - r1, wcy - r1),
                    size = Size(r1 * 2, r1 * 2),
                    startAngle = 180f, sweepAngle = 180f,
                    useCenter = false,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )

                // Medium arc
                val r2 = 21.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = arc2Alpha),
                    topLeft = Offset(cx - r2, wcy - r2),
                    size = Size(r2 * 2, r2 * 2),
                    startAngle = 180f, sweepAngle = 180f,
                    useCenter = false,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )

                // Large arc
                val r3 = 31.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = arc3Alpha),
                    topLeft = Offset(cx - r3, wcy - r3),
                    size = Size(r3 * 2, r3 * 2),
                    startAngle = 180f, sweepAngle = 180f,
                    useCenter = false,
                    style = Stroke(width = sw, cap = StrokeCap.Round)
                )

                // Dot
                drawCircle(
                    color = Color.White.copy(alpha = dotAlpha),
                    center = Offset(cx, wcy + 10.dp.toPx()),
                    radius = 5.dp.toPx()
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.alpha(textAlpha)
            ) {
                Text(
                    text = "Map My Phone",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Wireless File Sharing",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }
        }
    }
}
