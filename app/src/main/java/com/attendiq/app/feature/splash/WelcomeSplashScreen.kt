package com.attendiq.app.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendiq.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class FlowerPetal(
    val xFraction: Float,
    val startYOffset: Float,
    val speed: Float,
    val size: Float,
    val swayAmplitude: Float,
    val swayPhase: Float,
    val rotationSpeed: Float,
    val color: Color
)

@Composable
fun WelcomeSplashScreen(
    darkThemeMode: String = "SYSTEM",
    onFinished: () -> Unit
) {
    val isDark = when (darkThemeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    val welcomeMessage = "DTU me aapka swagat hai \uD83D\uDE4F"
    val logoScale = remember { Animatable(0.35f) }
    val logoAlpha = remember { Animatable(0f) }
    val photoScale = remember { Animatable(0.72f) }
    val photoAlpha = remember { Animatable(0f) }
    val photoInnerZoom = remember { Animatable(1.14f) }
    val nameAlpha = remember { Animatable(0f) }
    var visibleChars by remember { mutableIntStateOf(0) }

    val infinite = rememberInfiniteTransition(label = "ceremonyFX")
    val petalProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "petals"
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val cursorAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
        label = "cursor"
    )

    val petals = remember {
        val palette = listOf(
            Color(0xFFF59E0B), // Marigold gold
            Color(0xFFFB923C), // Marigold saffron
            Color(0xFFFDE047), // Bright yellow marigold
            Color(0xFFE11D48), // Ceremonial rose red
            Color(0xFFFDA4AF)  // Soft rose pink
        )
        val rng = Random(2027)
        List(28) { idx ->
            FlowerPetal(
                xFraction = rng.nextFloat(),
                startYOffset = rng.nextFloat(),
                speed = 0.7f + rng.nextFloat() * 0.7f,
                size = 10f + rng.nextFloat() * 14f,
                swayAmplitude = 18f + rng.nextFloat() * 34f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeed = (if (idx % 2 == 0) 1f else -1f) * (180f + rng.nextFloat() * 240f),
                color = palette[idx % palette.size]
            )
        }
    }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(450)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        delay(280)
        launch { photoAlpha.animateTo(1f, tween(550)) }
        launch { photoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow)) }
        launch { photoInnerZoom.animateTo(1f, tween(2600, easing = FastOutSlowInEasing)) }
        delay(300)
        launch { nameAlpha.animateTo(1f, tween(480)) }

        // Typewriter effect for exact Hinglish welcome message (~1.3s)
        for (i in 1..welcomeMessage.length) {
            visibleChars = i
            delay(42)
        }

        // Hold complete ceremonial frame before smooth fade to app (~3.2s total)
        delay(1050)
        onFinished()
    }

    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF0E132E),
                Color(0xFF1F1230),
                Color(0xFF311022),
                Color(0xFF0B1024)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFFFF8EB),
                Color(0xFFFFECC7),
                Color(0xFFFDE6D8),
                Color(0xFFF8F4FF)
            )
        )
    }

    val primaryText = if (isDark) Color(0xFFFFF8E1) else Color(0xFF4A0E1B)
    val subText = if (isDark) Color(0xFFE2E8F0) else Color(0xFF475569)
    val accentGold = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val silhouetteColor = if (isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF7F1D1D).copy(alpha = 0.08f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
    ) {
        // Layer 1: Golden ceremonial lighting rays & stylized DTU campus silhouette
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Top warm golden spotlight halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFBBF24).copy(alpha = if (isDark) 0.24f else 0.30f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.42f),
                    radius = size.width * 0.65f * glowPulse
                ),
                center = Offset(size.width / 2f, size.height * 0.42f),
                radius = size.width * 0.65f * glowPulse
            )

            // Diagonal ceremonial golden light beams
            val beamColor = Color(0xFFFDE68A).copy(alpha = if (isDark) 0.06f else 0.14f)
            val beamLeft = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width * 0.25f, 0f)
                lineTo(size.width * 0.62f, size.height)
                lineTo(size.width * 0.28f, size.height)
                close()
            }
            val beamRight = Path().apply {
                moveTo(size.width, 0f)
                lineTo(size.width * 0.75f, 0f)
                lineTo(size.width * 0.38f, size.height)
                lineTo(size.width * 0.72f, size.height)
                close()
            }
            drawPath(beamLeft, beamColor)
            drawPath(beamRight, beamColor)

            // Stylized DTU academic campus skyline & dome silhouette at bottom
            val baseY = size.height
            val h = size.height * 0.16f
            // Main campus block
            drawRect(silhouetteColor, Offset(size.width * 0.04f, baseY - h * 0.55f), Size(size.width * 0.92f, h * 0.55f))
            // Central DTU clocktower / academic spire
            drawRect(silhouetteColor, Offset(size.width * 0.41f, baseY - h * 0.98f), Size(size.width * 0.18f, h * 0.98f))
            val dome = Path().apply {
                moveTo(size.width * 0.39f, baseY - h * 0.98f)
                quadraticTo(size.width * 0.50f, baseY - h * 1.40f, size.width * 0.61f, baseY - h * 0.98f)
                close()
            }
            drawPath(dome, silhouetteColor)
            // Flanking wing blocks
            drawRect(silhouetteColor, Offset(size.width * 0.12f, baseY - h * 0.78f), Size(size.width * 0.18f, h * 0.78f))
            drawRect(silhouetteColor, Offset(size.width * 0.70f, baseY - h * 0.78f), Size(size.width * 0.18f, h * 0.78f))
        }

        // Layer 2: Main ceremonial content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Official DTU Seal
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            ) {
                Image(
                    painter = painterResource(R.drawable.dtu_logo),
                    contentDescription = "DTU Logo",
                    modifier = Modifier.size(92.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "DELHI TECHNOLOGICAL UNIVERSITY",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                    color = accentGold
                )
            }

            // Center VC Photo Reveal + Name/Designation + Typewriter Welcome
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(234.dp)
                        .scale(photoScale.value)
                        .alpha(photoAlpha.value)
                ) {
                    // Pulsing golden outer aura ring
                    Box(
                        modifier = Modifier
                            .size((218 * glowPulse).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0xFFFBBF24).copy(alpha = if (isDark) 0.35f else 0.40f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    // Portrait inside crisp double ceremonial gold border
                    Box(
                        modifier = Modifier
                            .size(204.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color(0xFFFBBF24), CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color(0xFF5EEAD4).copy(alpha = 0.8f), CircleShape)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.dtu_vc_prateek_sharma),
                            contentDescription = "Prof. Prateek Sharma, Vice-Chancellor, DTU",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(photoInnerZoom.value)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(nameAlpha.value)
                ) {
                    Surface(
                        color = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF7F1D1D).copy(alpha = 0.10f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Prof. Prateek Sharma",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Vice-Chancellor, Delhi Technological University (DTU)",
                        style = MaterialTheme.typography.labelMedium,
                        color = subText,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Exact Hinglish Welcome Message with Typewriter Animation
                val shown = welcomeMessage.take(visibleChars)
                Text(
                    text = if (visibleChars < welcomeMessage.length) "$shown|" else shown,
                    fontSize = 29.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().alpha(if (visibleChars > 0) 1f else cursorAlpha * 0.4f)
                )
            }

            // Bottom subtle branding & non-endorsement disclaimer
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 8.dp)) {
                Text(
                    text = "Bunkify  •  Bunk Smart. Stay on Track.  •  Tap to continue",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentGold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Student project — not an official DTU or VC endorsement",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = subText.copy(alpha = 0.72f)
                )
            }
        }

        // Layer 3: Animated Falling Marigold & Rose Flower Petals
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (petal in petals) {
                val progress = (petal.startYOffset + petalProgress * petal.speed) % 1f
                val baseY = -40f + progress * (size.height + 80f)
                val sway = sin(progress * 2f * PI.toFloat() + petal.swayPhase) * petal.swayAmplitude
                val x = (petal.xFraction * size.width) + sway
                val angle = petalProgress * petal.rotationSpeed
                rotate(degrees = angle, pivot = Offset(x, baseY)) {
                    drawOval(
                        color = petal.color.copy(alpha = 0.88f),
                        topLeft = Offset(x - petal.size / 2f, baseY - petal.size * 0.34f),
                        size = Size(petal.size, petal.size * 0.68f)
                    )
                }
            }
        }
    }
}
