package com.example.nothingaction

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun GlowingEdgePill(
    isVisible: Boolean,
    iconRes: Int,
    modifier: Modifier = Modifier,
    glowColor: Color = Color(0xFFD71921),
    style: ActionPrefs.AnimationStyle = ActionPrefs.AnimationStyle.EDGE_PILL
) {
    Box(
        modifier = modifier
            .padding(vertical = 48.dp)
            .wrapContentSize(),
        contentAlignment = Alignment.CenterEnd
    ) {
        when (style) {
            ActionPrefs.AnimationStyle.EDGE_PILL -> {
                AnimatedVisibility(
                    visible = isVisible,
                    enter = scaleIn(
                        initialScale = 0.25f,
                        transformOrigin = TransformOrigin(1f, 0.5f),
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f)
                    ) + slideInHorizontally(
                        initialOffsetX = { it / 3 },
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f)
                    ) + fadeIn(animationSpec = tween(40)),
                    exit = scaleOut(
                        targetScale = 0f,
                        transformOrigin = TransformOrigin(1f, 0.5f),
                        animationSpec = tween(220, easing = CubicBezierEasing(0.5f, 0f, 1f, 0.5f))
                    ) + fadeOut(animationSpec = tween(180, delayMillis = 40))
                ) {
                    Box(
                        modifier = Modifier.padding(end = 0.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Canvas(
                            modifier = Modifier.size(16.dp, 104.dp)
                        ) {
                            val w = size.width
                            val h = size.height

                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(w, 0f)
                                cubicTo(w, h * 0.15f, 0f, h * 0.2f, 0f, h * 0.30f)
                                lineTo(0f, h * 0.70f)
                                cubicTo(0f, h * 0.8f, w, h * 0.85f, w, h)
                                lineTo(w, 0f)
                                close()
                            }

                            drawPath(
                                path = path,
                                color = Color(0xFF000000)
                            )
                        }

                        Box(
                            modifier = Modifier.size(16.dp, 104.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = iconRes,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(150)) + scaleIn(initialScale = 0.5f, animationSpec = tween(150)))
                                        .togetherWith(fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.5f, animationSpec = tween(150)))
                                },
                                label = "iconSwapAnimation"
                            ) { targetIcon ->
                                Icon(
                                    painter = painterResource(id = targetIcon),
                                    contentDescription = null,
                                    tint = glowColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            ActionPrefs.AnimationStyle.MINIMAL_DOT -> {
                AnimatedVisibility(
                    visible = isVisible,
                    enter = scaleIn(initialScale = 0.2f, transformOrigin = TransformOrigin(1f, 0.5f), animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f)) + fadeIn(tween(40)),
                    exit = scaleOut(targetScale = 0f, transformOrigin = TransformOrigin(1f, 0.5f), animationSpec = tween(180)) + fadeOut(tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF000000))
                            .border(1.dp, glowColor.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = iconRes,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(150)) + scaleIn(initialScale = 0.5f, animationSpec = tween(150)))
                                    .togetherWith(fadeOut(animationSpec = tween(150)) + scaleOut(targetScale = 0.5f, animationSpec = tween(150)))
                            },
                            label = "dotIconAnimation"
                        ) { targetIcon ->
                            Icon(
                                painter = painterResource(id = targetIcon),
                                contentDescription = null,
                                tint = glowColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
