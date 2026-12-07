package com.velaelina.cards

import kotlin.random.Random

internal data class M03Question(val id: String, val rotationStep: Int) {
    val course: M03Course get() = m03Course(id)
    val word: String get() = course.word
    val voiceId: String get() = course.voiceId
}

internal object M03Mission : TrainingMission<M03Question> {
    override val storageKey = "courses"
    override val titleRes = R.string.mission_courses_title
    override val prerequisites = setOf("side")
    override val required: Set<String> get() = m03TaskIds

    override fun taskId(question: M03Question): String = question.id

    override fun encode(question: M03Question): String = "${question.id}:${question.rotationStep}"

    override fun decode(token: String): M03Question? {
        val fields = token.split(':', limit = 2)
        val id = fields[0]
        val step = fields.getOrNull(1)?.toIntOrNull()
        return if (id in required && step != null && step in 0..7) M03Question(id, step) else null
    }

    override fun validOrder(order: List<M03Question>): Boolean =
        m03ValidOrder(order.map { it.id }) && order.map { it.rotationStep }.toSet() == (0..7).toSet()

    override fun newOrder(previous: List<M03Question>): List<M03Question> =
        newOrder(previous, Random.Default)

    internal fun newOrder(previous: List<M03Question>, random: Random): List<M03Question> =
        m03Order(random, previous.map { it.id }).zip((0..7).shuffled(random), ::M03Question)
}
