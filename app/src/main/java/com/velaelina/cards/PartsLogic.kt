package com.velaelina.cards

internal enum class BoatPart(val word: String) {
    PROA("PROA"), POPA("POPA"),
    BABOR("BABOR"), ESTRIBOR("ESTRIBOR"),
    TIMON("TIMÓN"), FOQUE("FOQUE"),
    VELA_MAYOR("VELA MAYOR"),
    CASCO("CASCO"), ORZA("ORZA"),
    BOTAVARA("BOTAVARA"), MASTIL("MÁSTIL");
    val labelRes: Int get() = when (this) {
        PROA -> R.string.term_proa
        POPA -> R.string.term_popa
        BABOR -> R.string.term_babor
        ESTRIBOR -> R.string.term_estribor
        TIMON -> R.string.term_timon
        FOQUE -> R.string.term_foque
        VELA_MAYOR -> R.string.term_vela_mayor
        CASCO -> R.string.term_casco
        ORZA -> R.string.term_orza
        BOTAVARA -> R.string.term_botavara
        MASTIL -> R.string.term_mastil
    }
    val voiceId: String get() = name.lowercase(java.util.Locale.ROOT)
    val taskId: String get() = "parts." + voiceId
}
internal data class BoatHit(val part: BoatPart?)

// Distance to a visible rounded segment of the supplied illustration.
private fun nearSegment(px:Float,py:Float,ax:Float,ay:Float,bx:Float,by:Float,r:Float):Boolean {
    val dx=bx-ax; val dy=by-ay
    val t=(((px-ax)*dx+(py-ay)*dy)/(dx*dx+dy*dy)).coerceIn(0f,1f)
    val x=px-ax-t*dx; val y=py-ay-t*dy
    return x*x+y*y <= r*r
}

// Normalized coordinates on the original artwork field crop.
// Original 1010x1536; crop [66,589] to [945,1488], never stretched.
internal fun boatHit(x: Float, y: Float): BoatHit? {
    if (x !in 0f..1f || y !in 0f..1f) return null
    val px = 66f + x * 879f
    val py = 589f + y * 899f
    // Owner-approved visual vocabulary: upper red FOQUE, lower red VELA MAYOR,
    // cyan stern control TIMON (not separately CAÑA). Use visible shapes first.
    if (nearSegment(px,py,505f,1204f,505f,1393f,19f)) return BoatHit(BoatPart.TIMON)
    // CI90 native artwork: stern crossbar ~y1294..1326; do not steal its visible pixels.
    // The small non-overlapping near-rudder tolerance is independent of the question.
    if (nearSegment(px,py,381f,1310f,629f,1310f,16f)) return BoatHit(BoatPart.POPA)
    if (nearSegment(px,py,505f,1204f,505f,1393f,27f)) return BoatHit(BoatPart.TIMON)
    if (nearSegment(px,py,506f,803f,590f,889f,19f)) return BoatHit(BoatPart.FOQUE)
    if (nearSegment(px,py,506f,962f,429f,1105f,19f)) return BoatHit(BoatPart.VELA_MAYOR)
    // Bow, stern and side rails.
    if(py in 625f..788f && kotlin.math.abs(px-505f) <= (py-615f)*0.63f+13f)
        return BoatHit(BoatPart.PROA)
    if(py in 1260f..1343f && px in 355f..655f && !(px in 480f..530f && py >= 1285f))
        return BoatHit(BoatPart.POPA)
    if(py in 940f..1237f && px in 328f..402f) return BoatHit(BoatPart.BABOR)
    if(py in 940f..1237f && px in 607f..686f) return BoatHit(BoatPart.ESTRIBOR)
    // Taps on other parts of the boat count as a wrong answer;
    // accidental taps well outside the boat are ignored.
    if(py in 770f..1310f && px in 365f..645f) return BoatHit(null)
    if(py in 1180f..1420f && px in 475f..535f) return BoatHit(null)
    return null
}

/** The same lesson engine runs a new mission by changing only this catalogue. */
internal enum class PartsMission(
    override val storageKey:String, val art:String, val aspectRatio:Float, val parts:List<BoatPart>,
    override val prerequisites:Set<String>, val taskPrefix:String, override val titleRes:Int, val diagramRes:Int,
    val archives:List<String>, val hitMap:(Float,Float)->BoatHit?
) : TrainingMission<BoatPart> {
    TOP("top","boat.webp",879f/899f,listOf(BoatPart.PROA,BoatPart.POPA,BoatPart.BABOR,BoatPart.ESTRIBOR,BoatPart.TIMON,BoatPart.FOQUE,BoatPart.VELA_MAYOR),emptySet(),"parts.",R.string.mission_top_title,R.string.parts_diagram,listOf("vela_parts_assets_v2.zip"),::boatHit),
    SIDE("side","boat_side.webp",1208f/1302f,listOf(BoatPart.FOQUE,BoatPart.VELA_MAYOR,BoatPart.CASCO,BoatPart.ORZA,BoatPart.BOTAVARA,BoatPart.MASTIL),setOf("top"),"parts.side.",R.string.mission_side_title,R.string.parts_side_diagram,listOf("vela_parts_assets_v2.zip","vela_parts_side_assets.zip"),::sideBoatHit);

    override fun taskId(question: BoatPart): String = taskPrefix + question.voiceId
    override val required: Set<String> get() = parts.map(::taskId).toSet()
    override fun encode(question: BoatPart): String = question.name
    override fun decode(token: String): BoatPart? = parts.firstOrNull { it.name == token }
    override fun validOrder(order: List<BoatPart>): Boolean =
        order.size == parts.size && order.toSet() == parts.toSet()

    override fun newOrder(previous: List<BoatPart>): List<BoatPart> =
        partsQuestions(candidates = parts, previous = previous)

    override fun legacyOrder(previous: List<BoatPart>, completed: Set<String>): List<BoatPart> {
        val (correct, remaining) = parts.partition { taskId(it) in completed }
        val known = previous.filter { it in remaining }.distinct()
        return correct + known + remaining.filterNot { it in known }.shuffled()
    }
    fun hit(x:Float,y:Float):BoatHit? = hitMap(x,y)
}
internal val PARTS_TASK_IDS get() = PartsMission.TOP.required
internal fun partsQuestions(
    random: kotlin.random.Random = kotlin.random.Random.Default,
    candidates: List<BoatPart> = PartsMission.TOP.parts,
    previous: List<BoatPart> = emptyList()
): List<BoatPart> {
    var shuffled = candidates.shuffled(random)
    // Every term can appear first; sample uniformly among distinct permutations.
    if (shuffled.size > 1 && shuffled == previous) {
        repeat(32) {
            shuffled = candidates.shuffled(random)
            if (shuffled != previous) return shuffled
        }
        // Defensive fallback for a pathological random generator.
        return shuffled.drop(1) + shuffled.first()
    }
    return shuffled
}

internal typealias PartsState = TrainingAttempt<BoatPart>

internal fun PartsState(questions: List<BoatPart>, progress: GameProgress = GameProgress()): PartsState =
    TrainingAttempt(PartsMission.TOP, questions, progress)

internal fun PartsState.answer(hit: BoatHit?, x: Float, y: Float): PartsState =
    if (hit == null) this else answer(hit.part == current, x, y)

internal fun TrainingAttempt.Companion.resume(
    progress: GameProgress,
    previous: List<BoatPart> = emptyList(),
    mission: PartsMission = PartsMission.TOP,
): PartsState {
    val remaining = mission.parts.filterNot { mission.taskId(it) in progress.completed }
    val order = if (progress.exhausted) emptyList() else partsQuestions(candidates = remaining, previous = previous)
    return TrainingAttempt(mission, order, progress)
}

internal fun TrainingAttempt.Companion.practice(
    progress: GameProgress,
    previous: List<BoatPart> = emptyList(),
    mission: PartsMission = PartsMission.TOP,
): PartsState = TrainingAttempt(mission, mission.newOrder(previous), GameRules.newAttempt(progress))
