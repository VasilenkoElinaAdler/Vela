package com.velaelina.cards

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/** One read projection; no new persisted score or locale namespace. */
internal data class HomeScoreSnapshot(val perLocale: Map<AppLanguage, Int?>) {
    val global: Int? get() {
        val values = AppLanguage.entries.map { perLocale[it] ?: return null }
        return values.sum()
    }
}

/** v5 extends the v4 ordered snapshot with current scores and independent completion records. */
internal class GameProgressStore(private val prefs: SharedPreferences, private val registry: MissionSet, val language: AppLanguage = AppLanguage.ES) {
    constructor(context: Context, language: AppLanguage = AppLanguage.ES) : this(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE), MissionRegistry, language)
    private fun localeKey(base: String) = if (language == AppLanguage.ES) base else "l10n_v1_" + language.tag + "_" + base
    // Legacy top key suffix is deliberately retained for migration only.
    private fun key(base:String,mission:TrainingMission<*>)=localeKey(if(mission.storageKey=="top")base else base+"_"+mission.storageKey)
    private fun ids(k:String)=runCatching{prefs.getStringSet(k,emptySet())?.toSet().orEmpty()}.getOrDefault(emptySet())
    private fun string(k:String)=runCatching{prefs.getString(k,null)}.getOrNull()
    private fun int(k:String,default:Int)=runCatching{prefs.getInt(k,default)}.getOrDefault(default)
    private fun rawEarned() = prefs.getStringSet("training_earned_tasks_v2", emptySet()).orEmpty().toSet()
    private fun earned()=rawEarned().intersect(registry.taskIds)
    private fun ensureMigration(): Unit = synchronized(prefs) {
        if (language != AppLanguage.ES) {
            GameProgressStore(prefs, registry, AppLanguage.ES).ensureMigration()
            return@synchronized
        }
        if (!prefs.getBoolean("training_migrated_v2", false)) {
            val ordered = prefs.contains("training_schema") || prefs.contains("training_order_v4")
            if (!ordered && !prefs.contains("training_earned_tasks_v2") && !prefs.contains("training_lives_v2")) {
                val legacy = prefs.getStringSet("training_tasks_v1", emptySet()).orEmpty()
                save(GameRules.migrateLegacy(legacy, PARTS_TASK_IDS), PartsMission.TOP)
            }
        }
    }
    fun isUnlocked(mission:TrainingMission<*>):Boolean {ensureMigration();return registry.unlocked(mission,earned())}
    fun nextMission(mission:TrainingMission<*>):TrainingMission<*>? {ensureMigration();return registry.next(mission,earned())}
    fun activeMission():TrainingMission<*> {
        ensureMigration()
        val selected=registry.find(string(localeKey("training_active_mission_v3")))
        return selected?.takeIf(::isUnlocked)?:registry.missions.first{isUnlocked(it)}
    }
    fun select(mission:TrainingMission<*>):Boolean {
        if(!isUnlocked(mission))return false
        prefs.edit().putString(localeKey("training_active_mission_v3"),mission.storageKey).apply()
        return true
    }
    private fun scoreKey(mission: TrainingMission<*>) = key("training_score_v5", mission)
    private fun legacyScore(mission: TrainingMission<*>) =
        if (prefs.contains(key("training_legacy_score_v5", mission)))
            prefs.getInt(key("training_legacy_score_v5", mission), 0)
        else if (language == AppLanguage.ES) earned().intersect(mission.required).size else 0
    fun score(mission: TrainingMission<*>): Int =
        prefs.getInt(scoreKey(mission), legacyScore(mission)).also { require(it in 0..mission.required.size) }
    fun masteredInLocale(mission: TrainingMission<*>): Boolean = synchronized(prefs) {
        ensureMigration()
        best(mission) != null || legacyScore(mission) == mission.required.size
    }
    fun totalScore(): Int = synchronized(prefs) {
        ensureMigration()
        registry.missions.sumOf(::score)
    }
    fun homeScores(): HomeScoreSnapshot = synchronized(prefs) {
        HomeScoreSnapshot(AppLanguage.entries.associateWith { locale ->
            runCatching { GameProgressStore(prefs, registry, locale).totalScore() }.getOrNull()
        })
    }
    fun earnedTaskIds(): Set<String> = synchronized(prefs) {
        ensureMigration()
        earned()
    }
    private fun schema(mission: TrainingMission<*>) = prefs.getInt(key("training_schema", mission), 0)
    private fun outcome(k: String) = prefs.getString(k, null)?.let(AttemptOutcome::valueOf)
    private fun best(mission: TrainingMission<*>): SuccessfulRun? {
        val stars = prefs.getInt(key("training_best_stars_v5", mission), -1)
        if (stars == -1) return null
        require(stars in 0..mission.required.size)
        return SuccessfulRun(stars, prefs.getLong(key("training_best_seconds_v5", mission), -1).takeIf { it >= 0 })
    }
    fun load(mission: TrainingMission<*> = activeMission()): GameProgress = synchronized(prefs) {
        ensureMigration()
        val schema = schema(mission)
        require(schema in setOf(0, 4, 5))
        val lives = prefs.getInt(key("training_lives_v2", mission), GameRules.INITIAL_HEARTS)
        require(lives in 0..GameRules.INITIAL_HEARTS)
        val completed = prefs.getStringSet(key("training_attempt_tasks_v2", mission), emptySet()).orEmpty().toSet()
        require(mission.required.containsAll(completed))
        val terminal = if (schema == 5) outcome(key("training_outcome_v5", mission)) else when {
            lives == 0 -> AttemptOutcome.LOSS
            completed.containsAll(mission.required) -> AttemptOutcome.WIN
            else -> null
        }
        if (schema == 5) {
            require((terminal == AttemptOutcome.LOSS) == (lives == 0))
            require((terminal == AttemptOutcome.WIN) == completed.containsAll(mission.required))
        }
        val stars = if (schema == 5) prefs.getInt(key("training_stars_v5", mission), -1) else 0
        require(stars in 0..completed.size)
        val timingOpen = schema == 5 && prefs.getBoolean(key("training_timing_open_v5", mission), false)
        val result = terminal?.let {
            MissionResult(it, score(mission), int(key("training_delta_v5", mission), 0),
                prefs.getLong(key("training_run_seconds_v5", mission), -1).takeIf { seconds -> seconds >= 0 },
                prefs.getBoolean(key("training_record_v5", mission), false), best(mission))
        }
        GameProgress(
            lives = lives, completed = completed, earned = earned(), stars = stars,
            taskHadError = schema == 5 && prefs.getBoolean(key("training_task_error_v5", mission), false),
            transition = schema != 5 || prefs.getBoolean(key("training_transition_v5", mission), false),
            outcome = terminal, result = result, totalScore = totalScore(),
            activeMillis = if (schema != 5) null
                else prefs.getLong(key("training_active_ms_v5", mission), -1).takeIf { it >= 0 },
            timingOpen = timingOpen,
        )
    }
    private fun editor(progress: GameProgress, mission: TrainingMission<*>): SharedPreferences.Editor {
        val update = prefs.edit()
        // Freeze inherited ES scores before the first non-ES write can grow the shared unlock ledger.
        // Store the freeze and the attempt atomically in the existing preferences transaction.
        if (language != AppLanguage.ES && !prefs.getBoolean("training_locale_namespace_v1", false)) {
            val spanish = GameProgressStore(prefs, registry, AppLanguage.ES)
            registry.missions.forEach { m ->
                val k = spanish.key("training_legacy_score_v5", m)
                if (!prefs.contains(k)) update.putInt(k, spanish.legacyScore(m))
            }
            update.putBoolean("training_locale_namespace_v1", true)
        }
        return update
        .putBoolean("training_migrated_v2", true)
        .putInt(key("training_lives_v2", mission), progress.lives)
        .putStringSet(key("training_attempt_tasks_v2", mission), progress.completed.intersect(mission.required))
        .putStringSet("training_earned_tasks_v2", rawEarned() + progress.earned.intersect(registry.taskIds))
        .putStringSet(key("training_awarded_tasks_v2", mission), progress.awarded.intersect(mission.required))
    }
    private fun save(progress: GameProgress, mission: TrainingMission<*>) {
        check(persist(editor(progress, mission)))
    }
    // SharedPreferences applies the edit to memory before attempting the disk write.
    // Restore the prior snapshot if disk persistence fails so a retry sees the same revision.
    private fun persist(update: SharedPreferences.Editor): Boolean {
        val before = prefs.all
        if (update.commit()) return true
        val rollback = prefs.edit()
        (prefs.all.keys - before.keys).forEach(rollback::remove)
        before.forEach { (key, value) ->
            when (value) {
                is Boolean -> rollback.putBoolean(key, value)
                is Int -> rollback.putInt(key, value)
                is Long -> rollback.putLong(key, value)
                is Float -> rollback.putFloat(key, value)
                is String -> rollback.putString(key, value)
                is Set<*> -> rollback.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        rollback.commit()
        return false
    }

    private fun <Q : Any> readOrder(key: String, mission: TrainingMission<Q>, strict: Boolean): List<Q> {
        val tokens = string(key(key, mission))?.split(",") ?: return emptyList()
        val order = tokens.mapNotNull(mission::decode)
        if (strict) require(order.size == tokens.size)
        return order
    }

    private fun m06MarkerKey(mission:TrainingMission<*>) = key("training_m06_state_v1",mission)
    private fun storedM06(mission:TrainingMission<*>):M06AttemptState? =
        if(mission !is M06Mission) null else prefs.getString(m06MarkerKey(mission),null)?.let(M06AttemptState::decode)

    /** A valid marker from a reverted build is retained but cannot affect another attempt/revision. */
    private fun restoredM06(mission:TrainingMission<*>,id:String?,revision:Int,task:String?):M06AttemptState? {
        val marker=storedM06(mission) ?: return null
        if(marker.attemptId!=id) return null
        require(marker.revision<=revision) { "M06 marker ahead of attempt" }
        if(marker.revision!=revision) return null // old engine accepted an answer after rollback
        require(marker.taskId==task) { "M06 marker task mismatch" }
        return marker
    }

    private fun <Q : Any> previousOrder(mission: TrainingMission<Q>): List<Q> =
        readOrder("training_order_v4", mission, strict = false)
            .ifEmpty { readOrder("parts_order_v1", mission, strict = false) }

    fun started(mission: TrainingMission<*>): Boolean {
        val p = load(mission)
        return prefs.contains(key("training_schema", mission)) ||
            previousOrder(mission).isNotEmpty() || p.lives != GameRules.INITIAL_HEARTS || p.completed.isNotEmpty()
    }

    /** Reconstruct only evidence available in 0.3.5; old remaining order was not always complete. */
    fun <Q : Any> resumeAttempt(
        mission: TrainingMission<Q>, recoverInterruptedTiming: Boolean = false,
    ): TrainingAttempt<Q> = synchronized(prefs) {
        require(isUnlocked(mission))
        val progress = load(mission).copy(awarded = emptySet())
        if (!started(mission)) return@synchronized newAttempt(mission)
        val attemptId = string(key("training_attempt_id_v4", mission))
        val revision = int(key("training_revision_v4", mission), -1)
        val cursor = progress.completed.size
        val order = if (prefs.contains(key("training_schema", mission))) {
            // An invalid ordered snapshot requires explicit restart; do not silently replace it.
            require(schema(mission) in setOf(4, 5))
            require(!attemptId.isNullOrBlank() && revision >= 0)
            require(int(key("training_lives_v2", mission), -1) in 0..GameRules.INITIAL_HEARTS)
            require(ids(key("training_attempt_tasks_v2", mission)) == progress.completed)
            require(int(key("training_cursor_v4", mission), -1) == cursor)
            readOrder("training_order_v4", mission, strict = true).also {
                require(mission.validOrder(it) && it.take(cursor).map(mission::taskId).toSet() == progress.completed)
            }
        } else {
            val previous = previousOrder(mission)
            if (mission.validOrder(previous) && previous.take(cursor).map(mission::taskId).toSet() == progress.completed) {
                previous
            } else {
                requireNotNull(mission.legacyOrder(previous, progress.completed))
            }
        }
        val state = TrainingAttempt(
            mission, order, progress, index = cursor,
            attemptId = attemptId ?: UUID.randomUUID().toString(), revision = revision.coerceAtLeast(0),
            m06 = restoredM06(mission,attemptId,revision,order.getOrNull(cursor)?.let(mission::taskId)),
        )
        if (schema(mission) != 5 || recoverInterruptedTiming && progress.timingOpen) {
            val recovered = state.copy(progress = progress.copy(
                timingOpen = false, activeMillis = if (progress.timingOpen) null else progress.activeMillis,
            ))
            check(saveAttempt(recovered, mission)) { "Unable to persist attempt" }
            recovered
        } else state
    }

    fun <Q : Any> newAttempt(
        mission: TrainingMission<Q>, replaceUnreadable: Boolean = false,
    ): TrainingAttempt<Q> = synchronized(prefs) {
        require(isUnlocked(mission))
        require(schema(mission) in setOf(0, 4, 5))
        val previous = if (replaceUnreadable) null else if (started(mission)) resumeAttempt(mission) else null
        val prior = previous?.progress ?: GameProgress(earned = earned(), totalScore = totalScore())
        val abandoned = previous?.takeIf { it.revision > 0 && it.progress.outcome == null }?.let {
            GameRules.result(score(mission), it.progress.copy(outcome = AttemptOutcome.LOSS), best(mission), null)
        }
        val progress = GameRules.newAttempt(prior).copy(totalScore = totalScore() + (abandoned?.delta ?: 0))
        val order=mission.newOrder(previousOrder(mission))
        val id=UUID.randomUUID().toString()
        val marker=if(mission.storageKey=="m06") {
            val last=if(replaceUnreadable) runCatching { storedM06(mission) }.getOrNull() else storedM06(mission)
            M06AttemptState.newAttempt(id,mission.taskId(order.first()),last?.flipped)
        } else null
        val state = TrainingAttempt(mission,order,progress,attemptId=id,m06=marker)
        check(saveAttempt(state, mission, abandoned)) { "Unable to persist attempt" }
        state
    }

    fun restartLoss(mission: TrainingMission<*>): Int {
        val progress = load(mission)
        return if (progress.transition || progress.outcome != null || int(key("training_revision_v4", mission), 0) == 0) 0
        else (score(mission) - progress.stars).coerceAtLeast(0)
    }

    private fun <Q : Any> saveAttempt(
        state: TrainingAttempt<Q>, mission: TrainingMission<Q>, applied: MissionResult? = null,
    ): Boolean {
        require(state.mission == mission && mission.validOrder(state.questions))
        val cursor = state.progress.completed.size
        require(state.questions.take(cursor).map(mission::taskId).toSet() == state.progress.completed)
        val id = requireNotNull(state.attemptId)
        val order = state.questions.joinToString(",", transform = mission::encode)
        val update = editor(state.progress, mission)
            .putInt(key("training_schema", mission), 5)
            .putInt(key("training_legacy_score_v5", mission), legacyScore(mission))
            .putInt(key("training_stars_v5", mission), state.progress.stars)
            .putBoolean(key("training_task_error_v5", mission), state.progress.taskHadError)
            .putBoolean(key("training_transition_v5", mission), state.progress.transition)
            .putString(key("training_outcome_v5", mission), state.progress.outcome?.name)
            .putLong(key("training_active_ms_v5", mission), state.progress.activeMillis ?: -1)
            .putBoolean(key("training_timing_open_v5", mission), state.progress.timingOpen)
            .putInt(key("training_delta_v5", mission), state.progress.result?.delta ?: 0)
            .putLong(key("training_run_seconds_v5", mission), state.progress.result?.seconds ?: -1)
            .putBoolean(key("training_record_v5", mission), state.progress.result?.record == true)
            .putString(key("training_attempt_id_v4", mission), id)
            .putInt(key("training_revision_v4", mission), state.revision)
            .putString(key("training_order_v4", mission), order)
            .putInt(key("training_cursor_v4", mission), cursor)
        state.m06?.let { marker ->
            require(mission.storageKey=="m06" && marker.matches(id,state.revision,state.questions.getOrNull(cursor)?.let(mission::taskId)))
            val old=prefs.all[m06MarkerKey(mission)]
            // Preserve a prior extension, including a stale rollback marker or malformed value, on explicit replacement.
            if(old!=null) {
                val previous=(old as? String)?.let { runCatching { M06AttemptState.decode(it) }.getOrNull() }
                if(previous==null || previous.attemptId!=marker.attemptId) {
                    val retired=key("training_m06_retired_v1_"+(previous?.attemptId?:UUID.randomUUID().toString()),mission)
                    when(old) {
                        is String -> update.putString(retired,old)
                        is Int -> update.putInt(retired,old)
                        is Long -> update.putLong(retired,old)
                        is Boolean -> update.putBoolean(retired,old)
                        is Float -> update.putFloat(retired,old)
                        is Set<*> -> update.putStringSet(retired,old.filterIsInstance<String>().toSet())
                    }
                }
            }
            update.putString(m06MarkerKey(mission),marker.encode())
        }
        if (applied != null) {
            update.putInt(scoreKey(mission), applied.score)
            update.putString(key("training_last_outcome_v5", mission), applied.outcome.name)
            applied.best?.let {
                update.putInt(key("training_best_stars_v5", mission), it.stars)
                update.putLong(key("training_best_seconds_v5", mission), it.seconds ?: -1)
            }
        }
        if (mission is PartsMission) update.putString(key("parts_order_v1", mission), order)
        return persist(update)
    }

    fun <Q : Any> saveAccepted(
        previous: TrainingAttempt<Q>, next: TrainingAttempt<Q>, mission: TrainingMission<Q>,
    ): Boolean = commitAnswer(previous, next, mission) != null

    fun <Q : Any> commitAnswer(
        previous: TrainingAttempt<Q>, next: TrainingAttempt<Q>, mission: TrainingMission<Q>,
    ): TrainingAttempt<Q>? = synchronized(prefs) {
        if (previous.attemptId == null || next.attemptId != previous.attemptId ||
            next.revision != previous.revision + 1 || previous.questions != next.questions
        ) return@synchronized null
        if (string(key("training_attempt_id_v4", mission)) != previous.attemptId ||
            int(key("training_revision_v4", mission), 0) != previous.revision
        ) return@synchronized null
        val persisted = load(mission)
        if (persisted.lives != previous.progress.lives || persisted.completed != previous.progress.completed ||
            persisted.stars != previous.progress.stars || persisted.taskHadError != previous.progress.taskHadError
        ) return@synchronized null
        if (persisted.outcome != null) return@synchronized null
        if(mission.storageKey=="m06") {
            val marker=restoredM06(mission,previous.attemptId,previous.revision,previous.current?.let(mission::taskId))
            if(marker!=previous.m06) return@synchronized null
            if(marker!=null) {
                if(!marker.observed) return@synchronized null
                val expected=when {
                    next.feedback==null && marker.stage==1 -> marker.acceptFirst()
                    next.feedback?.correct==false -> marker.wrong()
                    next.feedback?.correct==true -> marker.finishTask(next.questions.getOrNull(next.progress.completed.size)?.let(mission::taskId))
                    else -> return@synchronized null
                }
                if(next.m06!=expected) return@synchronized null
            } else if(next.m06!=null) return@synchronized null
        }
        val result = next.progress.outcome?.let {
            GameRules.result(score(mission), next.progress, best(mission), next.progress.activeMillis)
        }
        val accepted = next.copy(progress = next.progress.copy(
            result = result, totalScore = totalScore() + (result?.delta ?: 0), timingOpen = false,
        ))
        accepted.takeIf { saveAttempt(it, mission, result) }
    }

    /** Observation changes do not count as accepted answers. Compare the entire generation marker
     * under the same preference lock so a stale animation cannot unlock a later question. */
    fun <Q:Any> commitM06Observation(previous:TrainingAttempt<Q>,next:M06AttemptState,
        mission:TrainingMission<Q>):Boolean = synchronized(prefs) {
        val marker=previous.m06 ?: return@synchronized false
        if(mission.storageKey!="m06" || previous.done || previous.feedback!=null ||
            string(key("training_attempt_id_v4",mission))!=previous.attemptId ||
            int(key("training_revision_v4",mission),-1)!=previous.revision ||
            outcome(key("training_outcome_v5",mission))!=null ||
            storedM06(mission)!=marker || !marker.matches(previous.attemptId,previous.revision,previous.current?.let(mission::taskId))) return@synchronized false
        if(next!=marker.beginObservation() && next!=marker.cancelObservation() && next!=marker.finishObservation(marker.generation))return@synchronized false
        persist(prefs.edit().putString(m06MarkerKey(mission),next.encode()))
    }

    fun <Q : Any> saveTiming(state: TrainingAttempt<Q>, mission: TrainingMission<Q>): Boolean = synchronized(prefs) {
        if (string(key("training_attempt_id_v4", mission)) != state.attemptId ||
            int(key("training_revision_v4", mission), -1) != state.revision ||
            outcome(key("training_outcome_v5", mission)) != null
        ) return@synchronized false
        val update = prefs.edit()
            .putBoolean(key("training_timing_open_v5", mission), state.progress.timingOpen)
            .putLong(key("training_active_ms_v5", mission), state.progress.activeMillis ?: -1)
        persist(update)
    }

    // Intro completion is scoped to the real persisted attempt; navigation/recreation
    // must not replay it or award anything. A new attempt gets a new identity.
    fun introSeen(mission:TrainingMission<*>,attemptId:String):Boolean =
        string(key("training_intro_v1",mission))==attemptId

    fun markIntroSeen(mission:TrainingMission<*>,attemptId:String):Boolean {
        if(string(key("training_attempt_id_v4",mission))!=attemptId)return false
        return persist(prefs.edit().putString(key("training_intro_v1",mission),attemptId))
    }

    fun voiceHintSeen(mission:TrainingMission<*>):Boolean =
        runCatching { prefs.getBoolean(key("training_voice_hint_v1",mission),false) }.getOrDefault(false)
    fun markVoiceHintSeen(mission:TrainingMission<*>) {
        prefs.edit().putBoolean(key("training_voice_hint_v1",mission),true).apply()
    }

}
