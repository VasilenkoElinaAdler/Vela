package com.velaelina.cards

/** Six confirmed transitions from VELA_M05_SPECIFICATION.md; not a full eight-task registry.
 * Catalogue references are not permanent earned IDs. Both tacks share each reference.
 */
internal enum class CourseChange(val reference: String, val from: M03Course, val to: M03Course) {
    LARGO_TRAVES("01", M03Course.LARGO, M03Course.TRAVES),
    TRAVES_CENIDA("02", M03Course.TRAVES, M03Course.CENIDA),
    CENIDA_TRAVES("03", M03Course.CENIDA, M03Course.TRAVES),
    TRAVES_LARGO("04", M03Course.TRAVES, M03Course.LARGO),
    LARGO_CENIDA("05", M03Course.LARGO, M03Course.CENIDA),
    CENIDA_LARGO("06", M03Course.CENIDA, M03Course.LARGO);

    val startHeading get() = heading(from)
    val endHeading get() = heading(to)
    val cazar get() = endHeading < startHeading

    fun pose(fraction: Float, mirrored: Boolean = false): SailingPose {
        val t = fraction.coerceIn(0f,1f)
        val h = startHeading + (endHeading-startHeading)*t
        return SailingPose(h, openingAt(h), mirrored)
    }
    fun target(mirrored: Boolean = false) = SailingPose(endHeading, null, mirrored)
    fun correctPose(mirrored: Boolean = false) = pose(1f, mirrored)

    companion object {
        private fun heading(course: M03Course): Float = when(course) {
            M03Course.CENIDA -> 45f
            M03Course.TRAVES -> 90f
            M03Course.LARGO -> 135f
            M03Course.EMPOPADA -> error("Not an approved M05 course")
        }
        fun openingAt(heading: Float): Float = (heading-45f)*(2f/3f)+15f
    }
}
