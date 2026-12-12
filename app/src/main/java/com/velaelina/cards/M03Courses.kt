package com.velaelina.cards

import kotlin.random.Random

internal enum class M03Course(
    val voiceId: String,
    val word: String,
    private val boats: Set<String>
) {
    CENIDA("cenida", "CEÑIDA", setOf("boat_03", "boat_05")),
    TRAVES("traves", "TRAVÉS", setOf("boat_02", "boat_06")),
    LARGO("largo", "LARGO", setOf("boat_01", "boat_07")),
    EMPOPADA("empopada", "EMPOPADA", setOf("boat_08"));

    val labelRes: Int get() = when (this) {
        CENIDA -> R.string.term_cenida
        TRAVES -> R.string.term_traves
        LARGO -> R.string.term_largo
        EMPOPADA -> R.string.term_empopada
    }
    fun taskId(block: Int): String = "courses.$voiceId.$block"

    fun accepts(boatId: String): Boolean = boatId in boats
}

private val courseForTask = (1..2).flatMap { block ->
    M03Course.entries.map { course -> course.taskId(block) to course }
}.toMap()

internal val m03TaskIds: Set<String> get() = courseForTask.keys

internal val m03BoatIds = (1..8).map { "boat_0$it" }.toSet()

internal fun m03Course(taskId: String): M03Course = courseForTask.getValue(taskId)

internal fun m03Order(random: Random, previous: List<String>): List<String> {
    val first = M03Course.entries.shuffled(random).map { it.taskId(1) }
    val second = M03Course.entries.shuffled(random).map { it.taskId(2) }
    val order = first + second
    // Keep both blocks intact even if this shuffle happened to repeat the previous order.
    return if (order == previous) first.drop(1) + first.first() + second else order
}

internal fun m03ValidOrder(order: List<String>): Boolean {
    val blockSize = M03Course.entries.size
    return order.size == m03TaskIds.size &&
        order.take(blockSize).toSet() == M03Course.entries.map { it.taskId(1) }.toSet() &&
        order.drop(blockSize).toSet() == M03Course.entries.map { it.taskId(2) }.toSet()
}
