package com.velaelina.cards

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Pure steering transforms. Actual touch area, gain, speed and scoring are
 * deliberately not fixed here; they belong to the approved M04 gesture spec.
 * Screen coordinates are x right/y down, heading clockwise from the bow.
 */
internal object SteeringGeometry {
    fun localVector(x: Float, y: Float, headingDegrees: Float): Pair<Float,Float> {
        val a = Math.toRadians(headingDegrees.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return (c*x+s*y) to (-s*x+c*y)
    }

    // Positive means caña towards the starboard/right side of the hull.
    fun tillerAngle(x: Float, y: Float, headingDegrees: Float): Float? {
        val (localX,localY) = localVector(x,y,headingDegrees)
        if (localX == 0f && localY == 0f) return null
        return Math.toDegrees(atan2(localX.toDouble(),-localY.toDouble())).toFloat()
    }

    // Caña right -> bow left; caña left -> bow right.
    fun bowDirection(tillerAngle: Float): Int = when {
        tillerAngle > 0f -> -1
        tillerAngle < 0f -> 1
        else -> 0
    }
}
