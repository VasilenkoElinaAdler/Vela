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
    val hasStartedTask: Boolean = observed || stage == 2,
    val viewing: Boolean = false,
) {
    init {
        require(attemptId.isNotBlank() && '|' !in attemptId && revision >= 0 && generation >= 0)
        require(taskId == null || taskId in CASES)
        require(stage in 1..2 && (taskId != null || stage == 1 && !observed && !hasStartedTask))
        require(!observed || hasStartedTask)
        require(!viewing || taskId != null && hasStartedTask && !observed)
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
        return copy(observed=false, generation=Math.addExact(generation,1L), hasStartedTask=true, viewing=true)
    }
    fun cancelObservation(): M06AttemptState? =
        takeIf { viewing }?.copy(generation=Math.addExact(generation,1L), viewing=false)
    fun finishObservation(expectedGeneration: Long): M06AttemptState? =
        takeIf { taskId != null && viewing && !observed && generation == expectedGeneration }?.copy(observed=true, viewing=false)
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
            observed=false, generation=Math.addExact(generation,1L), hasStartedTask=false)
    }
    fun encode(): String = listOf(VERSION,attemptId,revision,taskId.orEmpty(),if(flipped)1 else 0,
        stage,if(observed)1 else 0,generation,if(hasStartedTask)1 else 0,if(viewing)1 else 0).joinToString("|")
    companion object {
        const val VERSION=2
        private val CASES=mapOf("m06.01" to "tack","m06.02" to "tack_loss",
            "m06.03" to "controlled","m06.04" to "loose")
        fun newAttempt(id: String, firstTask: String, lastFlipped: Boolean?): M06AttemptState =
            M06AttemptState(id,0,firstTask,lastFlipped?.not() ?: false)
        fun decode(token: String): M06AttemptState {
            val p=token.split('|')
            val legacy=p.size==8 && p[0]=="1"
            require((legacy || p.size==10 && p[0]==VERSION.toString() && p[8] in setOf("0","1") && p[9] in setOf("0","1")) && p[4] in setOf("0","1") && p[6] in setOf("0","1"))
            val observed=p[6]=="1"; val stage=p[5].toInt()
            val started=if(legacy) observed || stage==2 else p[8]=="1"
            return M06AttemptState(p[1],p[2].toInt(),p[3].ifEmpty{null},p[4]=="1",stage,observed,p[7].toLong(),started,!legacy && p[9]=="1")
        }
    }
}
