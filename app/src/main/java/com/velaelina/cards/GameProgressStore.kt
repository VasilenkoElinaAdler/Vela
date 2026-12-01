package com.velaelina.cards

import android.content.Context
import java.util.UUID

/** Existing v2 ledger/attempt keys stay readable. v4 adds complete ordered attempts.
 * One editor writes the accepted progress and attempt identity/order together.
 * Unknown legacy IDs are preserved on disk, never counted as current awards.
 */
internal class GameProgressStore(context: Context) {
    private val prefs=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
    // Legacy top key suffix is deliberately retained for migration only.
    private fun key(base:String,mission:PartsMission)=if(mission.storageKey=="top")base else base+"_"+mission.storageKey
    private fun ids(k:String)=runCatching{prefs.getStringSet(k,emptySet())?.toSet().orEmpty()}.getOrDefault(emptySet())
    private fun string(k:String)=runCatching{prefs.getString(k,null)}.getOrNull()
    private fun int(k:String,default:Int)=runCatching{prefs.getInt(k,default)}.getOrDefault(default)
    private fun rawEarned()=ids("training_earned_tasks_v2")
    private fun earned()=rawEarned().intersect(MissionRegistry.taskIds)
    private fun ensureMigration() {
        if(!runCatching{prefs.getBoolean("training_migrated_v2",false)}.getOrDefault(false)) {
            save(GameRules.migrateLegacy(ids("training_tasks_v1"),PARTS_TASK_IDS),PartsMission.TOP)
        }
    }
    fun isUnlocked(mission:PartsMission):Boolean {ensureMigration();return MissionRegistry.unlocked(mission,earned())}
    fun nextMission(mission:PartsMission):PartsMission? {ensureMigration();return MissionRegistry.next(mission,earned())}
    fun activeMission():PartsMission {
        ensureMigration()
        val selected=MissionRegistry.find(string("training_active_mission_v3"))
        return selected?.takeIf(::isUnlocked)?:MissionRegistry.missions.first{isUnlocked(it)}
    }
    fun select(mission:PartsMission):Boolean {
        if(!isUnlocked(mission))return false
        prefs.edit().putString("training_active_mission_v3",mission.storageKey).apply()
        return true
    }
    fun load(mission:PartsMission=activeMission()):GameProgress {
        ensureMigration()
        val lives=int(key("training_lives_v2",mission),GameRules.INITIAL_HEARTS).coerceIn(0,GameRules.INITIAL_HEARTS)
        return GameProgress(lives=lives,
            completed=if(lives==0)emptySet() else ids(key("training_attempt_tasks_v2",mission)).intersect(mission.required),
            earned=earned(),
            awarded=if(lives==0)emptySet() else ids(key("training_awarded_tasks_v2",mission)).intersect(mission.required))
    }
    private fun editor(progress:GameProgress,mission:PartsMission)=prefs.edit()
        .putBoolean("training_migrated_v2",true)
        .putInt(key("training_lives_v2",mission),progress.lives)
        .putStringSet(key("training_attempt_tasks_v2",mission),progress.completed.intersect(mission.required))
        .putStringSet("training_earned_tasks_v2",rawEarned()+progress.earned.intersect(MissionRegistry.taskIds))
        .putStringSet(key("training_awarded_tasks_v2",mission),progress.awarded.intersect(mission.required))
    fun save(progress:GameProgress,mission:PartsMission=activeMission()) {editor(progress,mission).apply()}
    private fun readOrder(k:String,mission:PartsMission):List<BoatPart> =
        string(key(k,mission)).orEmpty().split(",").mapNotNull{n->mission.parts.firstOrNull{it.name==n}}
    private fun validOrder(order:List<BoatPart>,mission:PartsMission)=order.size==mission.parts.size && order.toSet()==mission.parts.toSet()
    fun previousPartsOrder(mission:PartsMission=activeMission()):List<BoatPart> =
        readOrder("training_order_v4",mission).ifEmpty{readOrder("parts_order_v1",mission)}
    fun savePartsOrder(order:List<BoatPart>,mission:PartsMission=activeMission()) {
        if(order.isNotEmpty())prefs.edit().putString(key("parts_order_v1",mission),order.joinToString(","){it.name}).apply()
    }
    fun started(mission:PartsMission):Boolean {
        val p=load(mission)
        return prefs.contains(key("training_schema",mission))||previousPartsOrder(mission).isNotEmpty()||p.lives!=GameRules.INITIAL_HEARTS||p.completed.isNotEmpty()
    }
    /** Reconstruct only evidence available in 0.3.5; old remaining order was not always complete. */
    fun resumeAttempt(mission:PartsMission):PartsState {
        require(isUnlocked(mission))
        val progress=load(mission).copy(awarded=emptySet())
        if(!started(mission))return newAttempt(mission)
        val old=previousPartsOrder(mission)
        if(prefs.contains(key("training_schema",mission))) {
            // Do not silently overwrite an invalid v4 snapshot. An explicit restart is available from the catalogue.
            require(int(key("training_schema",mission),-1)==4)
            require(validOrder(readOrder("training_order_v4",mission),mission))
            require(!string(key("training_attempt_id_v4",mission)).isNullOrBlank())
            require(int(key("training_revision_v4",mission),-1)>=0)
            require(int(key("training_lives_v2",mission),-1) in 0..GameRules.INITIAL_HEARTS)
            require(ids(key("training_attempt_tasks_v2",mission)).all{it in mission.required})
            require(int(key("training_cursor_v4",mission),-1)==progress.completed.size)
            require(old.take(progress.completed.size).map{mission.taskId(it)}.toSet()==progress.completed)
        }
        val completed=mission.parts.filter{mission.taskId(it) in progress.completed}
        val remaining=mission.parts.filterNot{mission.taskId(it) in progress.completed}
        val order=if(validOrder(old,mission)&&old.take(completed.size).toSet()==completed.toSet())old
            else completed+old.filter{it in remaining}.distinct().let{known->known+remaining.filterNot{it in known}.shuffled()}
        val state=PartsState(questions=order,progress=progress,index=completed.size,mission=mission,
            attemptId=string(key("training_attempt_id_v4",mission))?:UUID.randomUUID().toString(),revision=int(key("training_revision_v4",mission),0).coerceIn(0,1000000))
        check(saveAttempt(state,mission)){"Unable to persist attempt"}
        return state
    }
    fun newAttempt(mission:PartsMission):PartsState {
        require(isUnlocked(mission))
        val state=PartsState.practice(load(mission),previousPartsOrder(mission),mission).copy(attemptId=UUID.randomUUID().toString())
        check(saveAttempt(state,mission)){"Unable to persist attempt"}
        return state
    }
    private fun saveAttempt(state:PartsState,mission:PartsMission):Boolean {
        require(state.mission==mission && validOrder(state.questions,mission))
        require(state.questions.take(state.progress.completed.size).map{mission.taskId(it)}.toSet()==state.progress.completed)
        val id=requireNotNull(state.attemptId)
        val cursor=state.progress.completed.size
        return editor(state.progress,mission)
            .putInt(key("training_schema",mission),4)
            .putString(key("training_attempt_id_v4",mission),id)
            .putInt(key("training_revision_v4",mission),state.revision)
            .putString(key("training_order_v4",mission),state.questions.joinToString(","){it.name})
            .putInt(key("training_cursor_v4",mission),cursor)
            .putString(key("parts_order_v1",mission),state.questions.joinToString(","){it.name})
            .commit()
    }
    @Synchronized
    fun saveAccepted(previous:PartsState,next:PartsState,mission:PartsMission):Boolean {
        if(previous.attemptId==null||next.attemptId!=previous.attemptId||next.revision!=previous.revision+1)return false
        if(string(key("training_attempt_id_v4",mission))!=previous.attemptId||
            int(key("training_revision_v4",mission),0)!=previous.revision)return false
        val persisted=load(mission)
        if(persisted.lives!=previous.progress.lives||persisted.completed!=previous.progress.completed)return false
        return saveAttempt(next,mission)
    }
    fun restart(mission:PartsMission=activeMission()):GameProgress=newAttempt(mission).progress
}
