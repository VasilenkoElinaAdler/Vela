package com.velaelina.cards

/** Single training policy. Temporary attempt progress never qualifies for racing. */
internal object GameRules {
    const val INITIAL_HEARTS = 3
    const val ERROR_HEART_COST = 1
    const val STAR_PER_TASK = 1

    fun answer(
        progress: GameProgress,
        taskId: String,
        correct: Boolean,
        required: Set<String>,
        awardOnCompletion: Boolean = true,
    ): GameProgress {
        require(required.isNotEmpty() && taskId in required)
        if (progress.outcome != null || progress.exhausted || progress.mastered(required) || taskId in progress.completed) return progress
        if (!correct) {
            val lives = (progress.lives - ERROR_HEART_COST).coerceAtLeast(0)
            return progress.copy(
                lives = lives,
                taskHadError = true,
                outcome = AttemptOutcome.LOSS.takeIf { lives == 0 },
            )
        }
        val clean = !progress.taskHadError
        val completed = progress.completed + taskId
        val won = completed.containsAll(required)
        return progress.copy(
            lives = if (clean) (progress.lives + 1).coerceAtMost(INITIAL_HEARTS) else progress.lives,
            completed = completed,
            stars = progress.stars + if (clean && !progress.transition) STAR_PER_TASK else 0,
            taskHadError = false,
            outcome = AttemptOutcome.WIN.takeIf { won },
            earned = if (won && awardOnCompletion) progress.earned + required else progress.earned,
            awarded = if (won && awardOnCompletion) required - progress.earned else emptySet(),
        )
    }

    fun newAttempt(progress: GameProgress): GameProgress =
        GameProgress(earned = progress.earned, totalScore = progress.totalScore)

    fun result(previousScore: Int, progress: GameProgress, best: SuccessfulRun?, milliseconds: Long?): MissionResult {
        val outcome = requireNotNull(progress.outcome)
        val score = when {
            progress.transition -> previousScore
            outcome == AttemptOutcome.WIN -> progress.stars
            else -> minOf(previousScore, progress.stars)
        }
        val run = if (outcome == AttemptOutcome.WIN && !progress.transition) {
            SuccessfulRun(progress.stars, milliseconds?.div(1000))
        } else null
        val sameStars = run != null && best != null && run.stars == best.stars
        val faster = sameStars && run?.seconds != null && best?.seconds != null && run.seconds < best.seconds
        val moreStars = run != null && best != null && run.stars > best.stars
        val firstComparableTime = sameStars && run?.seconds != null && best?.seconds == null
        val record = moreStars || faster
        val bestRun = if (best == null || record || firstComparableTime) run else best
        return MissionResult(outcome, score, score - previousScore, run?.seconds, record, bestRun)
    }

    /**
     * The old preview did not distinguish attempt/achievement. A complete seven-task
     * set proves all seven were answered, even if a subsequent replay exhausted lives.
     * Partial old sets do not prove mission completion; keep them in untouched legacy
     * preferences, but never promote them to qualification stars.
     */
    fun migrateLegacy(oldCompleted:Set<String>, required:Set<String>):GameProgress =
        if (required.isNotEmpty() && oldCompleted.containsAll(required))
            GameProgress(completed=required,earned=required)
        else GameProgress()
}
internal data class GameProgress(
    val lives: Int = GameRules.INITIAL_HEARTS,
    val completed: Set<String> = emptySet(),
    val earned: Set<String> = emptySet(),
    val awarded: Set<String> = emptySet(),
    val stars: Int = 0,
    val taskHadError: Boolean = false,
    val transition: Boolean = false,
    val outcome: AttemptOutcome? = null,
    val result: MissionResult? = null,
    val totalScore: Int? = null,
    val activeMillis: Long? = 0L,
    val timingOpen: Boolean = false,
) {
    val permanentStars: Int get() = totalScore ?: earned.size * GameRules.STAR_PER_TASK
    val newStars: Int get() = result?.delta ?: awarded.size * GameRules.STAR_PER_TASK
    val exhausted: Boolean get() = lives == 0
    fun mastered(required: Set<String>): Boolean = !exhausted && completed.containsAll(required)
}

internal enum class AttemptOutcome { WIN, LOSS }

internal data class SuccessfulRun(val stars: Int, val seconds: Long?)

internal data class MissionResult(
    val outcome: AttemptOutcome,
    val score: Int,
    val delta: Int,
    val seconds: Long?,
    val record: Boolean,
    val best: SuccessfulRun?,
)
