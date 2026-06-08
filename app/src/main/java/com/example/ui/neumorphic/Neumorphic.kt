package com.example.ui.neumorphic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment

// Tactile Premium Neumorphism Color Definitions (beautiful bright off-white theme)
private val _neuBackgroundState = mutableStateOf(Color(0xFFF3F5F8))

var NeuBackground: Color
    get() = _neuBackgroundState.value
    set(value) {
        _neuBackgroundState.value = value
    }

val NeuLightShadow = Color(0xFFFFFFFF)
val NeuDarkShadow: Color
    get() = NeuBackground.darken(0.14f)

fun Color.darken(fraction: Float = 0.05f): Color {
    return Color(
        red = (red * (1f - fraction)).coerceIn(0f, 1f),
        green = (green * (1f - fraction)).coerceIn(0f, 1f),
        blue = (blue * (1f - fraction)).coerceIn(0f, 1f),
        alpha = alpha
    )
}

fun Color.lighten(fraction: Float = 0.05f): Color {
    return Color(
        red = (red + (1f - red) * fraction).coerceIn(0f, 1f),
        green = (green + (1f - green) * fraction).coerceIn(0f, 1f),
        blue = (blue + (1f - blue) * fraction).coerceIn(0f, 1f),
        alpha = alpha
    )
}

/**
 * Custom high-fidelity Neumorphic dual shadow modifier.
 * Renders both bottom-right dark shadow and top-left light highlights using native shadow layers.
 */
fun Modifier.neuShadow(
    cornerRadius: Dp,
    offset: Dp = 6.dp,
    lightShadowColor: Color = NeuLightShadow,
    darkShadowColor: Color = NeuDarkShadow,
    isPressed: Boolean = false,
    backgroundColor: Color = NeuBackground
) = this.drawBehind {
    val cornerRadiusPx = cornerRadius.toPx()
    val offsetPx = offset.toPx()
    // A realistic deep neumorphic shadow uses a blur radius larger than the offset
    val blurRadiusPx = offsetPx * 1.5f

    drawIntoCanvas { canvas ->
        if (!isPressed) {
            // 1. Bottom-Right Dark Shadow (deeper cast shadow)
            val darkPaint = Paint().apply {
                color = backgroundColor
                asFrameworkPaint().style = android.graphics.Paint.Style.FILL
                asFrameworkPaint().setShadowLayer(
                    blurRadiusPx,
                    offsetPx,
                    offsetPx,
                    darkShadowColor.toArgb()
                )
            }
            canvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornerRadiusPx,
                cornerRadiusPx,
                darkPaint
            )

            // 2. Top-Left Light Accent Shadow (glowing bezel)
            val lightPaint = Paint().apply {
                color = backgroundColor
                asFrameworkPaint().style = android.graphics.Paint.Style.FILL
                asFrameworkPaint().setShadowLayer(
                    blurRadiusPx,
                    -offsetPx,
                    -offsetPx,
                    lightShadowColor.toArgb()
                )
            }
            canvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornerRadiusPx,
                cornerRadiusPx,
                lightPaint
            )
        } else {
            // 1. Draw flat base pressed color (slightly deeper for a deep carved basin look)
            val basePaint = Paint().apply {
                color = NeuBackground.darken(0.06f)
                asFrameworkPaint().style = android.graphics.Paint.Style.FILL
            }
            canvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                cornerRadiusPx,
                cornerRadiusPx,
                basePaint
            )

            // Get native framework canvas
            val nativeCanvas = canvas.nativeCanvas

            // Save canvas state for clipping
            nativeCanvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(
                    android.graphics.RectF(0f, 0f, size.width, size.height),
                    cornerRadiusPx,
                    cornerRadiusPx,
                    android.graphics.Path.Direction.CW
                )
            }
            nativeCanvas.clipPath(clipPath)

            // 2. Top-Left Dark Inner Shadow (creates realistic inset shadow throwing bottom-right)
            val darkInnerPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().style = android.graphics.Paint.Style.STROKE
                asFrameworkPaint().strokeWidth = offsetPx
                asFrameworkPaint().setShadowLayer(
                    blurRadiusPx,
                    offsetPx / 2f,
                    offsetPx / 2f,
                    darkShadowColor.copy(alpha = 0.85f).toArgb()
                )
            }
            nativeCanvas.drawRoundRect(
                android.graphics.RectF(-offsetPx, -offsetPx, size.width + offsetPx, size.height + offsetPx),
                cornerRadiusPx + offsetPx,
                cornerRadiusPx + offsetPx,
                darkInnerPaint.asFrameworkPaint()
            )

            // 3. Bottom-Right Light Inner Shadow (shining up-left bezel light inside)
            val lightInnerPaint = Paint().apply {
                color = Color.Transparent
                asFrameworkPaint().style = android.graphics.Paint.Style.STROKE
                asFrameworkPaint().strokeWidth = offsetPx
                asFrameworkPaint().setShadowLayer(
                    blurRadiusPx,
                    -offsetPx / 2f,
                    -offsetPx / 2f,
                    lightShadowColor.copy(alpha = 0.9f).toArgb()
                )
            }
            nativeCanvas.drawRoundRect(
                android.graphics.RectF(-offsetPx, -offsetPx, size.width + offsetPx, size.height + offsetPx),
                cornerRadiusPx + offsetPx,
                cornerRadiusPx + offsetPx,
                lightInnerPaint.asFrameworkPaint()
            )

            nativeCanvas.restore()
        }
    }
}

@Composable
fun NeuCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = NeuBackground,
    cornerRadius: Dp = 20.dp,
    offset: Dp = 6.dp,
    isPressed: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .neuShadow(
                cornerRadius = cornerRadius,
                offset = offset,
                isPressed = isPressed,
                backgroundColor = if (isPressed) NeuBackground.darken(0.06f) else NeuBackground
            )
            // Surface Background Color matching back-cloth with smooth linear gradients
            .background(
                brush = Brush.linearGradient(
                    colors = if (isPressed) {
                        listOf(NeuBackground.darken(0.06f), NeuBackground.lighten(0.35f)) // Sunken soft blend
                    } else {
                        listOf(NeuBackground.lighten(0.35f), NeuBackground.darken(0.06f)) // Raised smooth extrusion
                    }
                ),
                shape = RoundedCornerShape(cornerRadius)
            )
    ) {
        content()
    }
}

@Composable
fun NeuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color = NeuBackground,
    isActive: Boolean = false,
    accentColor: Color = Color(0xFF4D77FF),
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var isPressedTransient by remember { mutableStateOf(false) }
    val isCurrentlyPressed = isPressedTransient || isActive

    Box(
        modifier = modifier
            .neuShadow(
                cornerRadius = cornerRadius,
                offset = if (isCurrentlyPressed) 0.dp else 4.dp,
                isPressed = isCurrentlyPressed,
                backgroundColor = if (isCurrentlyPressed) NeuBackground.darken(0.06f) else NeuBackground
            )
            .background(
                brush = Brush.linearGradient(
                    colors = if (isCurrentlyPressed) {
                        // Debossed (inset/pressed) highlight with accent dynamic color when active
                        if (isActive) {
                            listOf(accentColor.copy(alpha = 0.15f), accentColor.copy(alpha = 0.05f))
                        } else {
                            listOf(NeuBackground.darken(0.06f), NeuBackground.lighten(0.35f))
                        }
                    } else {
                        // Embossed (extruded/raised/idle)
                        listOf(NeuBackground.lighten(0.35f), NeuBackground.darken(0.06f))
                    }
                ),
                shape = RoundedCornerShape(cornerRadius)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null // Draw soft reactive custom state changes instead of sharp default ripples
            ) {
                isPressedTransient = true
                onClick()
                scope.launch {
                    delay(120)
                    isPressedTransient = false
                }
            }
            .padding(2.dp), // Soft margin spacer
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun NeuSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val width = 58.dp
    val height = 30.dp
    val cornerRadius = 15.dp
    
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 28f else 4f,
        animationSpec = tween(durationMillis = 200),
        label = "SwitchThumbOffset"
    )

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .neuShadow(
                cornerRadius = cornerRadius,
                offset = 2.dp,
                isPressed = true, // Sunken track
                backgroundColor = NeuBackground
            )
            .background(
                color = if (checked) accentColor.copy(alpha = 0.15f) else NeuBackground.darken(0.04f),
                shape = RoundedCornerShape(cornerRadius)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset.dp)
                .size(22.dp)
                .neuShadow(
                    cornerRadius = 11.dp,
                    offset = 2.dp,
                    isPressed = false // Raised thumb
                )
                .background(Color.White, shape = CircleShape)
        )
    }
}

