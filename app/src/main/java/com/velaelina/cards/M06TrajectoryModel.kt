package com.velaelina.cards

import java.io.Reader
import kotlin.math.abs
import kotlin.math.floor

/** A rev.3 sample in the approved world coordinates. Angles are unwrapped and
 * the mirror signs are already present in the source; do not mirror twice. */
internal data class M06Frame(
    val t: Double, val heading: Double, val rudder: Double,
    val mainOpening: Double, val jibOpening: Double,
    val speed: Double, val x: Double, val y: Double
) {
    internal fun finite() = listOf(t,heading,rudder,mainOpening,jibOpening,speed,x,y).all { it.isFinite() }
}

/** Interpolate the immutable samples by visible elapsed time, never by frame count. */
internal class M06Trajectory(private val samples: List<M06Frame>) {
    init {
        require(samples.size >= 2 && samples.all { it.finite() && it.speed >= 0.0 })
        samples.forEachIndexed { index, frame -> require(abs(frame.t - index*.02) < 1e-8) }
    }
    val duration get() = samples.last().t
    val sampleCount get() = samples.size
    fun at(seconds: Double): M06Frame {
        require(seconds.isFinite())
        if(seconds <= 0.0) return samples.first()
        if(seconds >= duration) return samples.last()
        val index=floor(seconds/.02).toInt().coerceIn(0,samples.lastIndex-1)
        val a=samples[index];val b=samples[index+1]
        val p=((seconds-a.t)/(b.t-a.t)).coerceIn(0.0,1.0)
        fun lerp(x:Double,y:Double)=x+(y-x)*p
        return M06Frame(seconds,lerp(a.heading,b.heading),lerp(a.rudder,b.rudder),
            lerp(a.mainOpening,b.mainOpening),lerp(a.jibOpening,b.jibOpening),
            lerp(a.speed,b.speed),lerp(a.x,b.x),lerp(a.y,b.y))
    }
}

/** Strict offline reader for the original rev.3 table (8 trajectories, 5008 rows).
 * No runtime simulation or modification of approved physical data. */
internal class M06ModelRev3 private constructor(private val tracks: Map<Pair<String,Boolean>,M06Trajectory>) {
    fun trajectory(case:String,mirror:Boolean):M06Trajectory = requireNotNull(tracks[case to mirror])
    companion object {
        const val ASSET="missions/m06/trajectories_rev3.csv"
        private const val HEADER="case,mirror,t,h,r,opening,jib,boom_rate,jib_rate,u,x,y,awa,aws,q,drive,drag,target,tension,torque_yaw,boom_energy_index"
        private val counts=mapOf("tack" to 501,"tack_loss" to 1001,"controlled" to 501,"loose" to 501)
        fun read(source:Reader):M06ModelRev3 = source.buffered().useLines { lines ->
            val rows=lines.iterator()
            require(rows.hasNext() && rows.next()==HEADER)
            val groups=linkedMapOf<Pair<String,Boolean>,MutableList<M06Frame>>()
            while(rows.hasNext()) {
                val row=rows.next().split(',')
                require(row.size==21 && row[0] in counts && row[1] in setOf("0","1"))
                val values=row.drop(2).map { it.toDouble().also { n->require(n.isFinite()) } }
                val key=row[0] to (row[1]=="1")
                val group=groups.getOrPut(key) { mutableListOf() }
                require(group.size < requireNotNull(counts[row[0]]))
                group.add(M06Frame(values[0],values[1],values[2],values[3],values[4],
                    values[7],values[8],values[9]))
            }
            require(groups.size==8)
            counts.forEach { (case,count) ->
                for(mirror in listOf(false,true)) require(groups[case to mirror]?.size==count)
            }
            M06ModelRev3(groups.mapValues { M06Trajectory(it.value.toList()) })
        }
    }
}
