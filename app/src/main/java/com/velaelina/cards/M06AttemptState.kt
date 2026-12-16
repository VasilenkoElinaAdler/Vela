package com.velaelina.cards

/** Versioned, locale-scoped extension of the existing attempt; no separate score or ledger.
 * Canonical IDs, orientation and stage are independent of button positions. */
internal data class M06AttemptState(
    val attemptId: String,
    val revision: Int,
    val taskId: String?,
    val flipped: Boolean,
    val stage: Int = 1,
    val observed: Boolean = false,
    val generation: Long = 0,
) {
    init {
        require(attemptId.isNotBlank() && '|' !in attemptId && revision >= 0 && generation >= 0)
        require(taskId == null || taskId in CASES)
        require(stage in 1..2 && (taskId != null || stage == 1 && !observed))
    }
    fun caseFor(id: String): String = requireNotNull(CASES[id])
    fun mirrorFor(id: String): Boolean {
        require(id in CASES)
        return (id == "m06.02" || id == "m06.04") xor flipped
    }
    fun matches(id: String?, revision: Int, task: String?) =
        attemptId == id && this.revision == revision && taskId == task
    fun beginObservation(): M06AttemptState {
        require(taskId != null)
        return copy(observed=false, generation=Math.addExact(generation,1L))
    }
    fun finishObservation(expectedGeneration: Long): M06AttemptState? =
        takeIf { taskId != null && !observed && generation == expectedGeneration }?.copy(observed=true)
    fun acceptFirst(): M06AttemptState {
        require(observed && stage == 1 && taskId != null)
        return copy(revision=Math.addExact(revision,1), stage=2)
    }
    fun wrong(): M06AttemptState {
        require(observed && taskId != null)
        return copy(revision=Math.addExact(revision,1), observed=false, generation=Math.addExact(generation,1L))
    }
    fun finishTask(nextId: String?): M06AttemptState {
        require(observed && stage == 2 && taskId != null && nextId != taskId)
        return copy(revision=Math.addExact(revision,1), taskId=nextId, stage=1,
            observed=false, generation=Math.addExact(generation,1L))
    }
    fun encode(): String = listOf(VERSION,attemptId,revision,taskId.orEmpty(),if(flipped)1 else 0,
        stage,if(observed)1 else 0,generation).joinToString("|")
    companion object {
        const val VERSION=1
        private val CASES=mapOf("m06.01" to "tack","m06.02" to "tack_loss",
            "m06.03" to "controlled","m06.04" to "loose")
        fun newAttempt(id: String, firstTask: String, lastFlipped: Boolean?): M06AttemptState =
            M06AttemptState(id,0,firstTask,lastFlipped?.not() ?: false)
        fun decode(token: String): M06AttemptState {
            val p=token.split('|')
            require(p.size==8 && p[0]==VERSION.toString() && p[4] in setOf("0","1") && p[6] in setOf("0","1"))
            return M06AttemptState(p[1],p[2].toInt(),p[3].ifEmpty{null},p[4]=="1",p[5].toInt(),p[6]=="1",p[7].toLong())
        }
    }
}
