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

/** Decision 034: the correct setting and one distractor, with persisted left/right order.
 * IDs and geometry remain exactly the six handover tasks. Side is not a reward ID.
 */
internal data class M07Prompt(val pose: M07Question, val correctOnLeft: Boolean) {
    val distractor: SailSetting get() = when (pose) {
        M07Question.CAZADA_BABOR -> SailSetting.INTERMEDIA
        M07Question.CAZADA_ESTRIBOR -> SailSetting.LASCADA
        M07Question.INTERMEDIA_BABOR -> SailSetting.CAZADA
        M07Question.INTERMEDIA_ESTRIBOR -> SailSetting.LASCADA
        M07Question.LASCADA_BABOR -> SailSetting.INTERMEDIA
        M07Question.LASCADA_ESTRIBOR -> SailSetting.CAZADA
    }
    val choices: List<SailSetting> get() = if (correctOnLeft) listOf(pose.setting,distractor)
        else listOf(distractor,pose.setting)
    val voiceTerms: List<String> get() = choices.map { it.voiceId }
    fun accepts(choice: SailSetting): Boolean = choice in choices && pose.accepts(choice)
}

/** Use the actual registered M06 ID at integration, not a placeholder in production. */
internal class M07Mission(m06StorageKey: String) : TrainingMission<M07Prompt> {
    init { require(m06StorageKey.isNotBlank() && m06StorageKey != "m07") }
    override val storageKey = "m07"
    override val titleRes = R.string.m07_title
    override val prerequisites = setOf(m06StorageKey)
    override val required = M07Question.entries.map { it.id }.toSet()

    override fun taskId(question: M07Prompt) = question.pose.id
    override fun encode(question: M07Prompt) = question.pose.id + if (question.correctOnLeft) ":L" else ":R"
    override fun decode(token: String): M07Prompt? {
        val parts = token.split(':')
        if (parts.size != 2 || parts[1] !in setOf("L","R")) return null
        val pose = M07Question.entries.firstOrNull { it.id == parts[0] } ?: return null
        return M07Prompt(pose, parts[1] == "L")
    }
    override fun validOrder(order: List<M07Prompt>) =
        order.size == required.size && order.map(::taskId).toSet() == required

    override fun newOrder(previous: List<M07Prompt>) = newOrder(previous, Random.Default)
    internal fun newOrder(previous: List<M07Prompt>, random: Random): List<M07Prompt> {
        val shuffled = M07Question.entries.shuffled(random)
        val poses = if (shuffled == previous.map { it.pose }) shuffled.drop(1) + shuffled.first() else shuffled
        return poses.map { M07Prompt(it, random.nextBoolean()) }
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
