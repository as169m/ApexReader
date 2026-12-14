package com.example.engine.pagecurl

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import com.example.core.model.PageTurnAnimationStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class TurnDirection { NONE, NEXT, PREVIOUS }

/**
 * Isolated interactive page-turn engine supporting:
 * - Realistic 3D Page Curl (finger-following fold geometry, curled paper backside, dynamic fold & drop shadows)
 * - Classic 3D Book Flip (hinged Y-rotation)
 * - Horizontal Slide, Vertical Slide, Soft Crossfade, Paper Fold, and Instant Page Change
 *
 * Pre-renders adjacent page composables beneath the active page so turning never stalls
 * or re-parses the publication mid-frame.
 */
@Composable
fun InteractivePageTurnHost(
    currentPageIndex: Int,
    totalPages: Int,
    animationStyle: PageTurnAnimationStyle,
    animationDurationMs: Int,
    foldShadowIntensity: Float,
    reducedMotion: Boolean,
    paperColor: Color,
    isDarkTheme: Boolean,
    gesturesEnabled: Boolean = true,
    onNavigateToPage: (Int) -> Unit,
    onCenterTap: () -> Unit,
    onTopRightCornerTap: () -> Unit,
    modifier: Modifier = Modifier,
    pageContent: @Composable (pageIndex: Int) -> Unit
) {
    val effectiveStyle = if (reducedMotion) PageTurnAnimationStyle.INSTANT else animationStyle
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var dragDirection by remember { mutableStateOf(TurnDirection.NONE) }
    var isDragging by remember { mutableStateOf(false) }
    var isAnimating by remember { mutableStateOf(false) }
    val progressAnim = remember { Animatable(0f) } // 0f = resting, 1f = fully turned
    var touchYFraction by remember { mutableFloatStateOf(0.82f) }
    var dragVelocityTracker by remember { mutableFloatStateOf(0f) }
    var activeAnchorPage by remember(currentPageIndex) { mutableIntStateOf(currentPageIndex) }

    val canGoNext = currentPageIndex < totalPages - 1
    val canGoPrev = currentPageIndex > 0

    fun triggerAnimatedTurn(direction: TurnDirection) {
        if (isAnimating) return
        if (direction == TurnDirection.NEXT && !canGoNext) return
        if (direction == TurnDirection.PREVIOUS && !canGoPrev) return

        val targetPage = if (direction == TurnDirection.NEXT) currentPageIndex + 1 else currentPageIndex - 1

        if (effectiveStyle == PageTurnAnimationStyle.INSTANT) {
            onNavigateToPage(targetPage)
            return
        }

        scope.launch {
            isAnimating = true
            dragDirection = direction
            touchYFraction = if (direction == TurnDirection.NEXT) 0.80f else 0.78f
            progressAnim.snapTo(0f)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = animationDurationMs.coerceIn(180, 900),
                    easing = FastOutSlowInEasing
                )
            )
            onNavigateToPage(targetPage)
            progressAnim.snapTo(0f)
            dragDirection = TurnDirection.NONE
            isAnimating = false
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val gestureModifier = if (gesturesEnabled) {
            Modifier
                .pointerInput(currentPageIndex, totalPages, effectiveStyle, animationDurationMs) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (isAnimating) return@detectTapGestures
                            val xFrac = offset.x / widthPx
                            val yFrac = offset.y / heightPx
                            when {
                                // Upper-right corner tap toggles silk ribbon bookmark!
                                xFrac > 0.80f && yFrac < 0.16f -> onTopRightCornerTap()
                                xFrac < 0.27f -> triggerAnimatedTurn(TurnDirection.PREVIOUS)
                                xFrac > 0.73f -> triggerAnimatedTurn(TurnDirection.NEXT)
                                else -> onCenterTap()
                            }
                        }
                    )
                }
                .pointerInput(currentPageIndex, totalPages, effectiveStyle, animationDurationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            if (isAnimating) return@detectHorizontalDragGestures
                            isDragging = true
                            dragVelocityTracker = 0f
                            touchYFraction = (startOffset.y / heightPx).coerceIn(0.12f, 0.90f)
                            dragDirection = TurnDirection.NONE
                            activeAnchorPage = currentPageIndex
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!isDragging || isAnimating) return@detectHorizontalDragGestures
                            change.consume()
                            dragVelocityTracker = dragAmount
                            touchYFraction = (change.position.y / heightPx).coerceIn(0.10f, 0.92f)

                            if (dragDirection == TurnDirection.NONE) {
                                dragDirection = when {
                                    dragAmount < -1.5f && canGoNext -> TurnDirection.NEXT
                                    dragAmount > 1.5f && canGoPrev -> TurnDirection.PREVIOUS
                                    else -> TurnDirection.NONE
                                }
                            }

                            if (dragDirection != TurnDirection.NONE) {
                                val deltaProgress = when (dragDirection) {
                                    TurnDirection.NEXT -> -dragAmount / (widthPx * 0.85f)
                                    TurnDirection.PREVIOUS -> dragAmount / (widthPx * 0.85f)
                                    TurnDirection.NONE -> 0f
                                }
                                val nextVal = (progressAnim.value + deltaProgress).coerceIn(0f, 1f)
                                scope.launch { progressAnim.snapTo(nextVal) }
                            }
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            isDragging = false
                            val dir = dragDirection
                            if (dir == TurnDirection.NONE) return@detectHorizontalDragGestures

                            val currentP = progressAnim.value
                            val fastFlick = when (dir) {
                                TurnDirection.NEXT -> dragVelocityTracker < -14f
                                TurnDirection.PREVIOUS -> dragVelocityTracker > 14f
                                TurnDirection.NONE -> false
                            }
                            val shouldComplete = currentP > 0.30f || (fastFlick && currentP > 0.08f)

                            scope.launch {
                                isAnimating = true
                                if (shouldComplete) {
                                    val remainingMs = ((1f - currentP) * animationDurationMs).toInt().coerceIn(120, 450)
                                    progressAnim.animateTo(
                                        1f,
                                        tween(durationMillis = remainingMs, easing = FastOutSlowInEasing)
                                    )
                                    val target = if (dir == TurnDirection.NEXT) currentPageIndex + 1 else currentPageIndex - 1
                                    onNavigateToPage(target.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
                                    progressAnim.snapTo(0f)
                                } else {
                                    // Smooth spring snap-back when cancelled midway!
                                    progressAnim.animateTo(
                                        0f,
                                        spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f)
                                    )
                                }
                                dragDirection = TurnDirection.NONE
                                isAnimating = false
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch {
                                isAnimating = true
                                progressAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                dragDirection = TurnDirection.NONE
                                isAnimating = false
                            }
                        }
                    )
                }
        } else {
            Modifier
        }

        val p = progressAnim.value
        val showTransition = dragDirection != TurnDirection.NONE && p > 0.001f

        val underneathPageIndex = when (dragDirection) {
            TurnDirection.NEXT -> (currentPageIndex + 1).coerceAtMost(totalPages - 1)
            TurnDirection.PREVIOUS -> (currentPageIndex - 1).coerceAtLeast(0)
            TurnDirection.NONE -> currentPageIndex
        }

        Box(modifier = Modifier.fillMaxSize().then(gestureModifier)) {
            if (!showTransition) {
                pageContent(currentPageIndex)
            } else {
                when (effectiveStyle) {
                    PageTurnAnimationStyle.REALISTIC_CURL -> {
                        RealisticPageCurlLayer(
                            direction = dragDirection,
                            progress = p,
                            touchYFraction = touchYFraction,
                            widthPx = widthPx,
                            heightPx = heightPx,
                            paperColor = paperColor,
                            isDarkTheme = isDarkTheme,
                            shadowIntensity = foldShadowIntensity,
                            topPage = {
                                pageContent(if (dragDirection == TurnDirection.NEXT) currentPageIndex else underneathPageIndex)
                            },
                            bottomPage = {
                                pageContent(if (dragDirection == TurnDirection.NEXT) underneathPageIndex else currentPageIndex)
                            }
                        )
                    }

                    PageTurnAnimationStyle.BOOK_FLIP -> {
                        BookFlipLayer(
                            direction = dragDirection,
                            progress = p,
                            shadowIntensity = foldShadowIntensity,
                            currentPage = { pageContent(currentPageIndex) },
                            targetPage = { pageContent(underneathPageIndex) }
                        )
                    }

                    PageTurnAnimationStyle.HORIZONTAL_SLIDE -> {
                        val sign = if (dragDirection == TurnDirection.NEXT) -1f else 1f
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = sign * (-widthPx + widthPx * p)
                                    }
                            ) {
                                pageContent(underneathPageIndex)
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationX = sign * widthPx * p
                                        shadowElevation = 18f * foldShadowIntensity
                                    }
                            ) {
                                pageContent(currentPageIndex)
                            }
                        }
                    }

                    PageTurnAnimationStyle.VERTICAL_SLIDE -> {
                        val sign = if (dragDirection == TurnDirection.NEXT) -1f else 1f
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = sign * (-heightPx + heightPx * p)
                                    }
                            ) {
                                pageContent(underneathPageIndex)
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = sign * heightPx * p
                                    }
                            ) {
                                pageContent(currentPageIndex)
                            }
                        }
                    }

                    PageTurnAnimationStyle.FADE -> {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = p }) {
                                pageContent(underneathPageIndex)
                            }
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - p }) {
                                pageContent(currentPageIndex)
                            }
                        }
                    }

                    PageTurnAnimationStyle.PAPER_FOLD -> {
                        Box(Modifier.fillMaxSize()) {
                            pageContent(underneathPageIndex)
                            val scaleXVal = (1f - p).coerceAtLeast(0.02f)
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        transformOrigin = if (dragDirection == TurnDirection.NEXT) {
                                            TransformOrigin(0f, 0.5f)
                                        } else {
                                            TransformOrigin(1f, 0.5f)
                                        }
                                        scaleX = scaleXVal
                                        alpha = (1f - p * 0.25f)
                                    }
                            ) {
                                pageContent(currentPageIndex)
                            }
                        }
                    }

                    PageTurnAnimationStyle.INSTANT, PageTurnAnimationStyle.CONTINUOUS_SCROLL -> {
                        pageContent(currentPageIndex)
                    }
                }
            }
        }
    }
}

/**
 * True geometric interactive page-curl renderer:
 * - Computes the perpendicular bisector fold axis between the corner and finger tip.
 * - Clips the top page strictly along the fold axis so the underlying page is revealed in real time.
 * - Renders the folded translucent paper backside polygon with curved cylinder specular lighting
 *   and realistic cast drop shadow onto the revealed page.
 */
@Composable
private fun RealisticPageCurlLayer(
    direction: TurnDirection,
    progress: Float,
    touchYFraction: Float,
    widthPx: Float,
    heightPx: Float,
    paperColor: Color,
    isDarkTheme: Boolean,
    shadowIntensity: Float,
    topPage: @Composable () -> Unit,
    bottomPage: @Composable () -> Unit
) {
    // Effective curl ratio: for NEXT goes 0 -> 1 (right edge curling left);
    // for PREVIOUS goes 1 -> 0 (left page uncurling back into place from left to right).
    val curlT = if (direction == TurnDirection.NEXT) progress else (1f - progress)

    // Corner anchor is lower-right or upper-right depending on where user grabbed
    val isUpperCorner = touchYFraction < 0.42f
    val cornerX = widthPx
    val cornerY = if (isUpperCorner) 0f else heightPx

    // Tip of the curled page corner follows user's finger sweep across the page
    val tipX = (widthPx * (1f - curlT * 1.18f)).coerceIn(-widthPx * 0.22f, widthPx - 2f)
    val verticalLift = (1f - abs(curlT - 0.5f) * 2f) * heightPx * 0.14f
    val tipY = if (isUpperCorner) {
        (heightPx * (touchYFraction * 0.6f) + verticalLift * 0.45f).coerceIn(4f, heightPx * 0.55f)
    } else {
        (heightPx * (0.65f + touchYFraction * 0.35f) - verticalLift).coerceIn(heightPx * 0.38f, heightPx - 4f)
    }

    // Perpendicular bisector between corner C=(cornerX, cornerY) and curled tip T=(tipX, tipY)
    val midX = (cornerX + tipX) * 0.5f
    val midY = (cornerY + tipY) * 0.5f
    val dx = cornerX - tipX
    val dy = cornerY - tipY
    val safeDx = if (abs(dx) < 0.5f) 0.5f else dx

    // Fold line equation: (x - midX)*dx + (y - midY)*dy = 0
    // Intersections with horizontal edges y = 0 and y = heightPx:
    val foldTopX = (midX - ((0f - midY) * dy) / safeDx).coerceIn(-widthPx * 0.6f, widthPx * 1.4f)
    val foldBottomX = (midX - ((heightPx - midY) * dy) / safeDx).coerceIn(-widthPx * 0.6f, widthPx * 1.4f)

    // Intersection with vertical right edge x = widthPx:
    val foldRightY = if (abs(dy) > 0.5f) {
        (midY - ((widthPx - midX) * dx) / dy).coerceIn(0f, heightPx)
    } else {
        if (isUpperCorner) heightPx else 0f
    }

    // Clip path for the remaining uncurled portion of the top page (everything to the LEFT of the fold line)
    val uncurledClipPath = remember(foldTopX, foldBottomX, widthPx, heightPx) {
        Path().apply {
            moveTo(0f, 0f)
            lineTo(foldTopX.coerceIn(0f, widthPx), 0f)
            lineTo(foldBottomX.coerceIn(0f, widthPx), heightPx)
            lineTo(0f, heightPx)
            close()
        }
    }

    // Backside polygon of the curled flap (reflected triangle/quadrilateral across the fold line)
    val backsidePath = remember(foldTopX, foldBottomX, foldRightY, tipX, tipY, isUpperCorner, widthPx, heightPx) {
        Path().apply {
            if (isUpperCorner) {
                val fxTop = foldTopX.coerceIn(0f, widthPx)
                moveTo(fxTop, 0f)
                lineTo(tipX, tipY)
                if (foldBottomX < widthPx) {
                    // Fold extends all the way to bottom edge — reflects bottom-right corner too!
                    val reflectedBottomRight = reflectPointAcrossLine(widthPx, heightPx, midX, midY, dx, dy)
                    lineTo(reflectedBottomRight.x, reflectedBottomRight.y)
                    lineTo(foldBottomX.coerceIn(0f, widthPx), heightPx)
                } else {
                    lineTo(widthPx, foldRightY)
                }
                close()
            } else {
                val fxBottom = foldBottomX.coerceIn(0f, widthPx)
                moveTo(fxBottom, heightPx)
                lineTo(tipX, tipY)
                if (foldTopX < widthPx) {
                    // Fold crosses top edge — reflects upper-right corner!
                    val reflectedTopRight = reflectPointAcrossLine(widthPx, 0f, midX, midY, dx, dy)
                    lineTo(reflectedTopRight.x, reflectedTopRight.y)
                    lineTo(foldTopX.coerceIn(0f, widthPx), 0f)
                } else {
                    lineTo(widthPx, foldRightY)
                }
                close()
            }
        }
    }

    val backsideBaseColor = remember(paperColor, isDarkTheme) {
        if (isDarkTheme) {
            Color(
                red = (paperColor.red + 0.08f).coerceAtMost(1f),
                green = (paperColor.green + 0.08f).coerceAtMost(1f),
                blue = (paperColor.blue + 0.08f).coerceAtMost(1f),
                alpha = 1f
            )
        } else {
            Color(
                red = (paperColor.red * 0.94f).coerceIn(0f, 1f),
                green = (paperColor.green * 0.93f).coerceIn(0f, 1f),
                blue = (paperColor.blue * 0.91f).coerceIn(0f, 1f),
                alpha = 1f
            )
        }
    }

    val backsideHighlightColor = remember(paperColor, isDarkTheme) {
        if (isDarkTheme) {
            Color(
                red = (paperColor.red + 0.18f).coerceAtMost(1f),
                green = (paperColor.green + 0.18f).coerceAtMost(1f),
                blue = (paperColor.blue + 0.19f).coerceAtMost(1f),
                alpha = 1f
            )
        } else {
            Color.White.copy(alpha = 0.96f)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Underlying revealed page
        bottomPage()

        // 2. Top page clipped cleanly along the live fold axis
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipPath(uncurledClipPath) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            topPage()
        }

        // 3. Cast drop shadow on revealed page + 3D curved paper backside + fold cylinder sheen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val foldXStart = foldTopX.coerceIn(0f, size.width)
            val foldXEnd = foldBottomX.coerceIn(0f, size.width)
            val shadowStrength = shadowIntensity.coerceIn(0.1f, 1f) * (1f - abs(curlT - 0.5f) * 0.65f)

            // A) Cast shadow falling from the curled fold onto the revealed underlying page
            val castWidth = (size.width * 0.12f * (0.4f + curlT * 0.8f)).coerceIn(24f, 120f)
            val castPath = Path().apply {
                moveTo(foldXStart, 0f)
                lineTo((foldXStart + castWidth).coerceAtMost(size.width), 0f)
                lineTo((foldXEnd + castWidth).coerceAtMost(size.width), size.height)
                lineTo(foldXEnd, size.height)
                close()
            }
            val avgFoldX = (foldXStart + foldXEnd) * 0.5f
            drawPath(
                path = castPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.36f * shadowStrength),
                        Color.Black.copy(alpha = 0.14f * shadowStrength),
                        Color.Transparent
                    ),
                    startX = avgFoldX,
                    endX = avgFoldX + castWidth
                )
            )

            // B) Curved paper backside flap with 3D cylindrical lighting gradient
            val gradientStartX = min(tipX, avgFoldX)
            val gradientEndX = max(tipX, avgFoldX).coerceAtLeast(gradientStartX + 12f)
            drawPath(
                path = backsidePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        backsideBaseColor.copy(alpha = 0.97f),
                        backsideHighlightColor,
                        backsideBaseColor,
                        Color.Black.copy(alpha = if (isDarkTheme) 0.55f else 0.16f)
                    ),
                    startX = gradientStartX,
                    endX = gradientEndX
                )
            )

            // C) Subtle faint bleed-through typography lines on the curled paper backside for tactile realism
            clipPath(backsidePath) {
                val lineInk = if (isDarkTheme) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.045f)
                val step = 34f
                var yLine = 80f
                while (yLine < size.height - 80f) {
                    drawLine(
                        color = lineInk,
                        start = Offset(gradientStartX + 24f, yLine),
                        end = Offset(gradientEndX - 18f, yLine),
                        strokeWidth = 3f
                    )
                    yLine += step
                }
            }

            // D) Crisp edge rim highlight along the curled fold axis
            drawLine(
                color = if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                start = Offset(foldXStart, 0f),
                end = Offset(foldXEnd, size.height),
                strokeWidth = 2f
            )
        }
    }
}

private fun reflectPointAcrossLine(
    px: Float,
    py: Float,
    midX: Float,
    midY: Float,
    nx: Float,
    ny: Float
): Offset {
    val lenSq = (nx * nx + ny * ny).coerceAtLeast(1f)
    val dot = (px - midX) * nx + (py - midY) * ny
    val rx = px - 2f * (dot / lenSq) * nx
    val ry = py - 2f * (dot / lenSq) * ny
    return Offset(rx, ry)
}

@Composable
private fun BookFlipLayer(
    direction: TurnDirection,
    progress: Float,
    shadowIntensity: Float,
    currentPage: @Composable () -> Unit,
    targetPage: @Composable () -> Unit
) {
    val angle = if (direction == TurnDirection.NEXT) -180f * progress else 180f * (1f - progress)
    Box(modifier = Modifier.fillMaxSize()) {
        targetPage()
        if (progress < 0.52f && direction == TurnDirection.NEXT || progress > 0.48f && direction == TurnDirection.PREVIOUS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        rotationY = if (direction == TurnDirection.NEXT) {
                            (-95f * progress).coerceIn(-95f, 0f)
                        } else {
                            (-95f * (1f - progress)).coerceIn(-95f, 0f)
                        }
                    }
            ) {
                currentPage()
            }
        }
        // Subtle spine fold shadow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spineAlpha = (0.35f * shadowIntensity * (1f - abs(progress - 0.5f) * 2f)).coerceIn(0f, 0.4f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = spineAlpha), Color.Transparent),
                    startX = 0f,
                    endX = size.width * 0.25f
                )
            )
        }
    }
}
