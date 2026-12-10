package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource

/**
 * Native drawing of the three exact SVG layers from
 * design/Vela_M07_Handover_v1.0.0.zip, art/{background,casco,rig_template}.svg.
 * Original paths, gradients, colours and coordinate system are retained.
 * The sheet anchor and mast are fixed; only the rig rotates/mirrors.
 */
@Composable
internal fun M07Field(question: M07Question, modifier: Modifier = Modifier) {
    val hull = remember { PathParser().parsePathString("M160 17 Q79 79 105 232 L215 232 Q241 79 160 17Z").toPath() }
    val innerHull = remember { PathParser().parsePathString("M160 28 Q94 82 117 220 L203 220 Q226 82 160 28Z").toPath() }
    val sail = remember { PathParser().parsePathString("M160 100 Q142 161 160 215 Q167 154 160 100Z").toPath() }
    val description = stringResource(R.string.m07_field_description)
    Canvas(modifier.aspectRatio(M07Geometry.WIDTH / M07Geometry.HEIGHT)
        .testTag("m07_field").semantics { contentDescription = description }) {
        val ratio = minOf(size.width / M07Geometry.WIDTH, size.height / M07Geometry.HEIGHT)
        val origin = Offset((size.width - M07Geometry.WIDTH * ratio) / 2f,
            (size.height - M07Geometry.HEIGHT * ratio) / 2f)
        translate(origin.x, origin.y) {
            scale(ratio, ratio, Offset.Zero) {
                // SVG radialGradient is in objectBoundingBox coordinates (ellipse on a rectangle).
                scale(M07Geometry.WIDTH, M07Geometry.HEIGHT, Offset.Zero) {
                    drawRect(Brush.radialGradient(listOf(Color(0xFF7746AE), Color(0xFF402068)),
                        center = Offset(.5f, .5f), radius = .5f), size = Size(1f, 1f))
                }
                // Quadratic hull extrema: 160 +/- 81^2 / 107, not its control-point bounds.
                drawPath(hull, Brush.horizontalGradient(listOf(Color(0xFFFFF0D0), Color(0xFFD7B181)),
                    startX = 98.68224f, endX = 221.31776f))
                drawPath(hull, Color(0xFFB49771), style = Stroke(2f))
                drawPath(innerHull, Color(0xFFFFF0D0), style = Stroke(2f))
                drawLine(Color(0xFFA68C74), Offset(160f, 36f), Offset(160f, 225f),
                    strokeWidth = 1f, alpha = .65f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)))

                val mast = Offset(M07Geometry.MAST_X, M07Geometry.MAST_Y)
                val sheet = Offset(M07Geometry.SHEET_X, M07Geometry.SHEET_Y)
                val (endX, endY) = M07Geometry.boomEnd(question)
                drawLine(Color(0xFF36D8DD), sheet, Offset(endX, endY), strokeWidth = 4f, cap = StrokeCap.Round)
                drawCircle(Color(0xFF36D8DD), 3f, sheet)
                rotate(-question.angleDegrees.toFloat(), mast) {
                    scale(if (question.angleDegrees < 0) -1f else 1f, 1f, mast) {
                        drawPath(sail, Color(0xFFBDF4E9))
                        drawPath(sail, Color(0xFFE7FFF8), style = Stroke(2f))
                        drawLine(Color(0xFFFF5267), mast, Offset(160f, 215f),
                            strokeWidth = 5f, cap = StrokeCap.Round)
                    }
                }
                drawCircle(Color(0xFFF5E6BE), 6f, mast)
                drawCircle(Color(0xFF967C65), 6f, mast, style = Stroke(2f))
            }
        }
    }
}
