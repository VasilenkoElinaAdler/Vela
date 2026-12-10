package com.velaelina.cards

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

/** Existing v2 ledger/attempt keys stay readable. v4 adds complete ordered attempts.
 * One editor writes the accepted progress and attempt identity/order together.
 * Unknown legacy IDs are preserved on disk, never counted as current awards.
 */
internal class GameProgressStore(private val prefs: SharedPreferences, private val registry: MissionSet) {
    constructor(context: Context) : this(context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE), MissionRegistry)
    // Legacy top key suffix is deliberately retained for migration only.
    private fun key(base:String,mission:TrainingMission<*>)=if(mission.storageKey=="top")base else base+"_"+mission.storageKey
    private fun ids(k:String)=runCatching{prefs.getStringSet(k,emptySet())?.toSet().orEmpty()}.getOrDefault(emptySet())
    private fun string(k:String)=runCatching{prefs.getString(k,null)}.getOrNull()
    private fun int(k:String,default:Int)=runCatching{prefs.getInt(k,default)}.getOrDefault(default)
    private fun rawEarned()=ids("training_earned_tasks_v2")
    private fun earned()=rawEarned().intersect(registry.taskIds)
    private fun ensureMigration() {
        if(!runCatching{prefs.getBoolean("training_migrated_v2",false)}.getOrDefault(false)) {
            save(GameRules.migrateLegacy(ids("training_tasks_v1"),PARTS_TASK_IDS),PartsMission.TOP)
        }
    }
    fun isUnlocked(mission:TrainingMission<*>):Boolean {ensureMigration();return registry.unlocked(mission,earned())}
    fun nextMission(mission:TrainingMission<*>):TrainingMission<*>? {ensureMigration();return registry.next(mission,earned())}
    fun activeMission():TrainingMission<*> {
        ensureMigration()
        val selected=registry.find(string("training_active_mission_v3"))
        return selected?.takeIf(::isUnlocked)?:registry.missions.first{isUnlocked(it)}
    }
    fun select(mission:TrainingMission<*>):Boolean {
        if(!isUnlocked(mission))return false
        prefs.edit().putString("training_active_mission_v3",mission.storageKey).apply()
        return true
    }
    fun load(mission:TrainingMission<*> = activeMission()):GameProgress {
        ensureMigration()
        val lives=int(key("training_lives_v2",mission),GameRules.INITIAL_HEARTS).coerceIn(0,GameRules.INITIAL_HEARTS)
        return GameProgress(lives=lives,
            completed=if(lives==0)emptySet() else ids(key("training_attempt_tasks_v2",mission)).intersect(mission.required),
            earned=earned(),
            awarded=if(lives==0)emptySet() else ids(key("training_awarded_tasks_v2",mission)).intersect(mission.required))
    }
    private fun editor(progress:GameProgress,mission:TrainingMission<*>)=prefs.edit()
        .putBoolean("training_migrated_v2",true)
        .putInt(key("training_lives_v2",mission),progress.lives)
        .putStringSet(key("training_attempt_tasks_v2",mission),progress.completed.intersect(mission.required))
        .putStringSet("training_earned_tasks_v2",rawEarned()+progress.earned.intersect(registry.taskIds))
        .putStringSet(key("training_awarded_tasks_v2",mission),progress.awarded.intersect(mission.required))
    fun save(progress:GameProgress,mission:TrainingMission<*> = activeMission()) {editor(progress,mission).apply()}
    private fun <Q : Any> readOrder(key: String, mission: TrainingMission<Q>, strict: Boolean): List<Q> {
        val tokens = string(key(key, mission))?.split(",") ?: return emptyList()
        val order = tokens.mapNotNull(mission::decode)
        if (strict) require(order.size == tokens.size)
        return order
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
    @Synchronized
    fun <Q : Any> resumeAttempt(mission: TrainingMission<Q>): TrainingAttempt<Q> {
        require(isUnlocked(mission))
        val progress = load(mission).copy(awarded = emptySet())
        if (!started(mission)) return newAttempt(mission)
        val attemptId = string(key("training_attempt_id_v4", mission))
        val revision = int(key("training_revision_v4", mission), -1)
        val cursor = progress.completed.size
        val order = if (prefs.contains(key("training_schema", mission))) {
            // An invalid ordered snapshot requires explicit restart; do not silently replace it.
            require(int(key("training_schema", mission), -1) == 4)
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
        )
        check(saveAttempt(state, mission)) { "Unable to persist attempt" }
        return state
    }

    @Synchronized
    fun <Q : Any> newAttempt(mission: TrainingMission<Q>): TrainingAttempt<Q> {
        require(isUnlocked(mission))
        val state = TrainingAttempt(
            mission, mission.newOrder(previousOrder(mission)), GameRules.newAttempt(load(mission)),
            attemptId = UUID.randomUUID().toString(),
        )
        check(saveAttempt(state, mission)) { "Unable to persist attempt" }
        return state
    }

    private fun <Q : Any> saveAttempt(state: TrainingAttempt<Q>, mission: TrainingMission<Q>): Boolean {
        require(state.mission == mission && mission.validOrder(state.questions))
        val cursor = state.progress.completed.size
        require(state.questions.take(cursor).map(mission::taskId).toSet() == state.progress.completed)
        val id = requireNotNull(state.attemptId)
        val order = state.questions.joinToString(",", transform = mission::encode)
        val update = editor(state.progress, mission)
            .putInt(key("training_schema", mission), 4)
            .putString(key("training_attempt_id_v4", mission), id)
            .putInt(key("training_revision_v4", mission), state.revision)
            .putString(key("training_order_v4", mission), order)
            .putInt(key("training_cursor_v4", mission), cursor)
        if (mission is PartsMission) update.putString(key("parts_order_v1", mission), order)
        return update.commit()
    }

    @Synchronized
    fun <Q : Any> saveAccepted(
        previous: TrainingAttempt<Q>, next: TrainingAttempt<Q>, mission: TrainingMission<Q>,
    ): Boolean {
        if (previous.attemptId == null || next.attemptId != previous.attemptId ||
            next.revision != previous.revision + 1 || previous.questions != next.questions
        ) return false
        if (string(key("training_attempt_id_v4", mission)) != previous.attemptId ||
            int(key("training_revision_v4", mission), 0) != previous.revision
        ) return false
        val persisted = load(mission)
        if (persisted.lives != previous.progress.lives || persisted.completed != previous.progress.completed) return false
        return saveAttempt(next, mission)
    }

    // Intro completion is scoped to the real persisted attempt; navigation/recreation
    // must not replay it or award anything. A new attempt gets a new identity.
    fun introSeen(mission:TrainingMission<*>,attemptId:String):Boolean =
        string(key("training_intro_v1",mission))==attemptId

    fun markIntroSeen(mission:TrainingMission<*>,attemptId:String):Boolean {
        if(string(key("training_attempt_id_v4",mission))!=attemptId)return false
        return prefs.edit().putString(key("training_intro_v1",mission),attemptId).commit()
    }

    fun voiceHintSeen(mission:TrainingMission<*>):Boolean =
        runCatching { prefs.getBoolean(key("training_voice_hint_v1",mission),false) }.getOrDefault(false)
    fun markVoiceHintSeen(mission:TrainingMission<*>) {
        prefs.edit().putBoolean(key("training_voice_hint_v1",mission),true).apply()
    }

    fun restart(mission: TrainingMission<*> = activeMission()): GameProgress = newAttempt(mission).progress
}
