package com.velaelina.cards

/** Question identity is separate from the term shown to the player. */
internal interface TrainingMission<Q : Any> {
    val storageKey: String
    val titleRes: Int
    val prerequisites: Set<String>
    val required: Set<String>

    fun taskId(question: Q): String
    fun encode(question: Q): String
    fun decode(token: String): Q?
    fun validOrder(order: List<Q>): Boolean
    fun newOrder(previous: List<Q>): List<Q>
    fun legacyOrder(previous: List<Q>, completed: Set<String>): List<Q>? = null
}

internal data class TrainingFeedback(
    val correct: Boolean,
    val x: Float,
    val y: Float,
    val reaction: GameReaction? = null,
)

internal data class TrainingAttempt<Q : Any>(
    val mission: TrainingMission<Q>,
    val questions: List<Q>,
    val progress: GameProgress = GameProgress(),
    val index: Int = 0,
    val feedback: TrainingFeedback? = null,
    val series: AnswerSeries = AnswerSeries(),
    val attemptId: String? = null,
    val revision: Int = 0,
    val m06: M06AttemptState? = null,
) {
    val current get() = questions.getOrNull(index)
    val lives get() = progress.lives
    val stars get() = progress.stars
    val done get() = feedback == null && (progress.exhausted || current == null)
    val won get() = done && current == null && progress.mastered(mission.required)

    fun answer(correct: Boolean, x: Float, y: Float): TrainingAttempt<Q> {
        val question = current ?: return this
        if (done || feedback != null) return this
        val id = mission.taskId(question)
        val step = m06
        if (step != null) {
            if (mission.storageKey != "m06" || !step.matches(attemptId, revision, id) || !step.observed) return this
            if (correct && step.stage == 1) {
                // The first correct choice is an accepted event, not completion of the task.
                return copy(revision = revision + 1, m06 = step.acceptFirst())
            }
        }
        val next = GameRules.answer(progress, id, correct, mission.required)
        if (next == progress) return this
        val completed = correct && index == questions.lastIndex && next.mastered(mission.required)
        val (nextSeries, reaction) = series.accept(correct, completed)
        return copy(progress = next, series = nextSeries, revision = revision + 1,
            feedback = TrainingFeedback(correct, x, y, reaction),
            m06 = step?.let { if (correct) it.finishTask(questions.getOrNull(index + 1)?.let(mission::taskId)) else it.wrong() })
    }

    fun advance(): TrainingAttempt<Q> {
        val response = feedback ?: return this
        return copy(index = index + if (response.correct) 1 else 0, feedback = null)
    }

    companion object
}
