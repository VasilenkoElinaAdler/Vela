package com.velaelina.cards

/** Pure graph; routing depends on stable IDs, never on a particular view of a boat. */
internal data class MissionNode(val id:String,val prerequisites:Set<String>,val tasks:Set<String>)
internal class MissionGraph(val nodes:List<MissionNode>) {
    private val byId=nodes.associateBy{it.id}
    init {
        require(nodes.isNotEmpty() && byId.size==nodes.size)
        require(nodes.all{it.id.isNotBlank() && it.tasks.isNotEmpty() && it.prerequisites.all(byId::containsKey)})
        require(nodes.flatMap{it.tasks}.distinct().size==nodes.sumOf{it.tasks.size})
        val visited=mutableSetOf<String>()
        val visiting=mutableSetOf<String>()
        fun visit(id:String) {
            if(id in visited)return
            require(visiting.add(id)){"Cyclic mission prerequisites"}
            byId.getValue(id).prerequisites.forEach(::visit)
            visiting.remove(id);visited.add(id)
        }
        nodes.forEach{visit(it.id)}
    }
    fun unlocked(id:String,earned:Set<String>):Boolean {
        val n=byId[id]?:return false
        return n.prerequisites.all{earned.containsAll(byId.getValue(it).tasks) && unlocked(it,earned)}
    }
    // Do not qualify a partial registry or count unrelated/historical star IDs.
    fun regataQualified(earned:Set<String>):Boolean {
        val required = nodes.flatMap { it.tasks }.toSet()
        return nodes.size == 7 && required.size == 43 && earned.containsAll(required)
    }
    fun next(id:String,earned:Set<String>):String? {
        val i=nodes.indexOfFirst{it.id==id}
        return if(i<0)null else nodes.drop(i+1).firstOrNull{unlocked(it.id,earned)}?.id
    }
}
/** A single catalogue/graph implementation. The app always uses MissionRegistry;
 * isolated instrumentation may supply a separate catalogue and preferences. */
internal open class MissionSet(val missions: List<TrainingMission<*>>) {
    val graph=MissionGraph(missions.map{MissionNode(it.storageKey,it.prerequisites,it.required)})
    val taskIds=missions.flatMap{it.required}.toSet()
    fun find(id:String?)=missions.firstOrNull{it.storageKey==id}
    fun unlocked(mission:TrainingMission<*>,earned:Set<String>)=graph.unlocked(mission.storageKey,earned)
    fun next(mission:TrainingMission<*>,earned:Set<String>)=find(graph.next(mission.storageKey,earned))
}

internal object MissionRegistry : MissionSet(PartsMission.entries + listOf(M03Mission,M04Mission,M05Mission,M06Mission(M05Mission.storageKey),M07Mission("m06")))

internal enum class AppRoute { HOME, CATALOGUE, MISSION, REGATA;
    fun back()=when(this){MISSION->CATALOGUE;CATALOGUE,REGATA->HOME;HOME->HOME}
    companion object { fun restore(raw:String)=entries.firstOrNull{it.name==raw}?:HOME }
}
