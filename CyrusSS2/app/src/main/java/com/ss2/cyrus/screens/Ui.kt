package com.ss2.cyrus.screens
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

private val UiGold = Color(0xFFD1A954)
private val Lapis = Color(0xFF2C2A28)

/** Twelve-petal Achaemenid lotus, slowly turning. */
@Composable
fun Lotus(modifier: Modifier) {
    val angle by rememberInfiniteTransition(label = "lotus")
        .animateFloat(0f, 360f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "angle")
    Canvas(modifier) {
        val r = size.minDimension / 2
        repeat(12) { i ->
            rotate(angle + i * 30f) {
                drawOval(UiGold, center.copy(x = center.x - r * .11f, y = center.y - r), androidx.compose.ui.geometry.Size(r * .22f, r * .7f))
            }
        }
        drawCircle(UiGold, r * .2f)
    }
}

@Composable
fun Splash(onDone: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true; delay(1800); onDone() }
    Box(Modifier.fillMaxSize().background(Color(0xFF17171A)), Alignment.Center) {
        AnimatedVisibility(show, enter = fadeIn(tween(900)) + scaleIn(tween(900), initialScale = .6f)) {
            Lotus(Modifier.size(180.dp))
        }
    }
}

/** A stop on the life timeline: enters in sequence and shrinks when pressed. */
@Composable
fun TimelineCard(index: Int, title: String, year: Int, onClick: () -> Unit) {
    val visible = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { delay(index * 110L); visible.targetState = true }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .95f else 1f, label = "press")
    AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { it / 2 }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(UiGold, CircleShape), Alignment.Center) { Text("${index + 1}", color = Lapis) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).scale(scale).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Lapis, Color(0xFF1D1C1E))))
                .clickable(source, LocalIndication.current, onClick = onClick).padding(18.dp)) {
                Text(title, color = Color(0xFFF5EBD0), fontSize = 20.sp)
                Text("$year", color = UiGold)
            }
        }
    }
}
