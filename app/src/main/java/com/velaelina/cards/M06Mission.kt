package com.velaelina.cards

import kotlin.random.Random

/** Confirmed four M06 catalogue keys. Persistence IDs are technical mappings
 * of 06.01…04; the actual M05 prerequisite is injected at integration.
 * Never register a partial catalogue or replace a missing predecessor.
 */
internal class M06Mission(m05StorageKey: String) : TrainingMission<TackChangeExercise> {
    init { require(m05StorageKey.isNotBlank() && m05StorageKey != "m06") }
    override val storageKey = "m06"
    override val titleRes = R.string.m06_title
    override val prerequisites = setOf(m05StorageKey)
    override val required = TackChangeExercise.entries.map(::taskId).toSet()
    override fun taskId(question: TackChangeExercise) = "m06.0${question.number}"
    override fun encode(question: TackChangeExercise) = taskId(question)
    override fun decode(token: String) = TackChangeExercise.entries.firstOrNull { taskId(it) == token }
    override fun validOrder(order: List<TackChangeExercise>) =
        order.size == required.size && order.map(::taskId).toSet() == required
    override fun newOrder(previous: List<TackChangeExercise>) = newOrder(previous, Random.Default)
    internal fun newOrder(previous: List<TackChangeExercise>, random: Random): List<TackChangeExercise> {
        val next = TackChangeExercise.entries.shuffled(random)
        return if (next == previous) next.drop(1) + next.first() else next
    }
    fun accepts(question: TackChangeExercise, choice: WindCrossing) = question.crossing == choice
}
