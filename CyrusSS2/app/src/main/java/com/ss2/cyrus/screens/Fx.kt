package com.ss2.cyrus.screens
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import kotlin.random.Random

val Gold = Color(0xFFE0B85C)

fun Modifier.glass(r: Int = 24) = clip(RoundedCornerShape(r.dp))
    .background(Brush.verticalGradient(listOf(Color.White.copy(.15f), Color.White.copy(.04f))))
    .border(1.dp, Brush.linearGradient(listOf(Gold.copy(.8f), Color.White.copy(.06f))), RoundedCornerShape(r.dp))

@Composable
fun Bubble(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .9f else 1f, spring(dampingRatio = .35f), label = "bubble")
    Box(modifier.scale(scale).glass(50).clickable(source, LocalIndication.current, onClick = onClick)
        .padding(horizontal = 22.dp, vertical = 14.dp), Alignment.Center) { Text(text, color = Color(0xFFFFEBB8)) }
}

@Composable
fun GoldDust() {
    val t by rememberInfiniteTransition(label = "dust")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "t")
    val dots = remember { List(80) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), Random.nextInt(1, 4).toFloat(), Random.nextFloat()) } }
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF232326), Color(0xFF0F0F11))))) {
        dots.forEach { d ->
            val x = d[0]; val y = d[1]; val speed = d[2]; val z = d[3]
            val py = (y - t * speed + 3f) % 1f
            val px = x + .02f * kotlin.math.sin((t * speed + z) * 6.283f)
            val c = Offset(px * size.width, py * size.height)
            drawCircle(Gold.copy(.08f), 4f + z * 12f, c)
            drawCircle(Gold.copy(.3f + z * .5f), 1f + z * 3f, c)
        }
    }
}
