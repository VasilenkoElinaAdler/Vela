package com.velaelina.cards

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Exact Decision 031 handover data; angle is internal, never a displayed answer. */
internal enum class SailSetting(val voiceId: String, val labelRes: Int) {
    CAZADA("m07.cazada", R.string.m07_cazada),
    INTERMEDIA("m07.intermedia", R.string.m07_intermedia),
    LASCADA("m07.lascada", R.string.m07_lascada),
}

internal enum class M07Question(val id: String, val setting: SailSetting, val angleDegrees: Int) {
    CAZADA_BABOR("m07.01", SailSetting.CAZADA, -12),
    CAZADA_ESTRIBOR("m07.02", SailSetting.CAZADA, 12),
    INTERMEDIA_BABOR("m07.03", SailSetting.INTERMEDIA, -42),
    INTERMEDIA_ESTRIBOR("m07.04", SailSetting.INTERMEDIA, 42),
    LASCADA_BABOR("m07.05", SailSetting.LASCADA, -78),
    LASCADA_ESTRIBOR("m07.06", SailSetting.LASCADA, 78);

    fun accepts(choice: SailSetting): Boolean = setting == choice
}

/** Use the actual registered M06 ID at integration, not a placeholder in production. */
internal class M07Mission(m06StorageKey: String) : TrainingMission<M07Question> {
    init { require(m06StorageKey.isNotBlank() && m06StorageKey != "m07") }
    override val storageKey = "m07"
    override val titleRes = R.string.m07_title
    override val prerequisites = setOf(m06StorageKey)
    override val required = M07Question.entries.map { it.id }.toSet()

    override fun taskId(question: M07Question) = question.id
    override fun encode(question: M07Question) = question.id
    override fun decode(token: String) = M07Question.entries.firstOrNull { it.id == token }
    override fun validOrder(order: List<M07Question>) =
        order.size == required.size && order.map { it.id }.toSet() == required

    override fun newOrder(previous: List<M07Question>) = newOrder(previous, Random.Default)
    internal fun newOrder(previous: List<M07Question>, random: Random): List<M07Question> {
        val shuffled = M07Question.entries.shuffled(random)
        return if (shuffled == previous) shuffled.drop(1) + shuffled.first() else shuffled
    }
}

/** Handover art/geometry.json, logical SVG coordinates. */
internal object M07Geometry {
    const val WIDTH = 320f
    const val HEIGHT = 252f
    const val MAST_X = 160f
    const val MAST_Y = 100f
    const val SHEET_X = 160f
    const val SHEET_Y = 211f
    const val BOOM_LENGTH = 115f
    fun boomEnd(question: M07Question): Pair<Float, Float> {
        val a = Math.toRadians(question.angleDegrees.toDouble())
        return (MAST_X + BOOM_LENGTH * sin(a).toFloat()) to
            (MAST_Y + BOOM_LENGTH * cos(a).toFloat())
    }
}
