package com.velaelina.cards

import android.content.res.Configuration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** D050: preserve the entire proven 1.0/1.3 geometry envelope. The system
 * configuration is never changed; use Android's font conversion at the
 * proven ceiling, including Android 14+ nonlinear scaling. All existing
 * exact pixel fit/group/floor rules still operate within that envelope. */
internal const val VELA_GEOMETRY_MAX_FONT_SCALE = 1.3f
internal fun velaGeometryFontScale(requested: Float): Float =
    requested.coerceAtMost(VELA_GEOMETRY_MAX_FONT_SCALE)

@Composable
internal fun VelaGeometryScope(content: @Composable () -> Unit) {
    val systemDensity = LocalDensity.current
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val scale = velaGeometryFontScale(systemDensity.fontScale)
    if (systemDensity.fontScale <= VELA_GEOMETRY_MAX_FONT_SCALE &&
        configuration.fontScale <= VELA_GEOMETRY_MAX_FONT_SCALE) {
        content()
    } else {
        val reference = remember(context, configuration, scale, systemDensity.density) {
            val bounded = Configuration(configuration).apply { fontScale = scale }
            val native = Density(context.createConfigurationContext(bounded))
            // Do not change physical dp density, even if a preview supplies a
            // different density from the Android Context.
            val safeDensity = if (native.density == systemDensity.density) native
                else Density(systemDensity.density, scale)
            bounded to safeDensity
        }
        CompositionLocalProvider(
            LocalDensity provides reference.second,
            LocalConfiguration provides reference.first,
            content = content
        )
    }
}

/** D040/D049: common exact pixel budget. Reserve fixed controls and gaps before
 * equal slots; residual pixels belong to the gap, never one answer. */
internal fun velaReadableFloor(preferred: TextUnit): TextUnit = minOf(preferred.value,14f).sp

internal fun velaEqualSlotPx(available: Int, slots: Int, gap: Int,
    fixedSlots: Int = 0, fixedWidth: Int = 0): Int {
    require(slots > 0 && gap >= 0 && fixedSlots >= 0 && fixedWidth >= 0)
    val reserved = (slots.toLong() + fixedSlots - 1) * gap + fixedSlots.toLong() * fixedWidth
    return ((available.toLong() - reserved).coerceAtLeast(0) / slots).toInt()
}

internal data class VelaEqualTextSpec(
    val preferred: TextUnit,
    val gap: Dp,
    val inset: Dp,
    val weight: FontWeight? = null,
    val slots: Int = 2,
    val fixedSlots: Int = 0,
    val fixedWidth: Dp = 0.dp,
    val minimumInset: Dp = inset,
)
internal data class VelaTextGroupRequirement(val labels: List<String>, val spec: VelaEqualTextSpec,
    val buttonStyle: Boolean = true)
internal data class VelaEqualTextPlan(val slotWidth: Dp, val font: TextUnit, val fits: Boolean,
    val contentInset: Dp)
internal val VelaGroupFits = SemanticsPropertyKey<Boolean>("VelaGroupFits")
internal fun Modifier.velaGroupFits(fits: Boolean) = semantics { this[VelaGroupFits] = fits }

/** Existing approved dimensions, never device- or language-specific patches. */
internal object VelaTextGroups {
    val maneuverAnswers = VelaEqualTextSpec(20.sp,8.dp,4.dp)
    val maneuverPlayback = VelaEqualTextSpec(20.sp,0.dp,8.dp,slots=1,minimumInset=4.dp)
    // The allocator must use the exact padding drawn by the button, not a
    // second fictitious safety inset. Real glyph/bounds checks remain mandatory.
    val sailAnswers = VelaEqualTextSpec(22.sp,7.dp,2.dp,FontWeight.Bold)
    val courseCaptions = VelaEqualTextSpec(16.sp,0.dp,0.dp)
    val homeLanguages = VelaEqualTextSpec(20.sp,12.dp,8.dp,FontWeight.Medium,minimumInset=4.dp)
    val homeScores = VelaEqualTextSpec(18.sp,12.dp,8.dp,minimumInset=4.dp)
    val lessonHeading = VelaEqualTextSpec(34.sp,0.dp,0.dp,FontWeight.ExtraBold,slots=1)
    fun navigation(count: Int, listen: Boolean) = VelaEqualTextSpec(
        19.sp,8.dp,6.dp,FontWeight.Bold,slots=count,
        fixedSlots=if(listen)1 else 0,fixedWidth=if(listen)52.dp else 0.dp,minimumInset=4.dp)
}

@Composable
internal fun planVelaEqualText(
    labels: List<String>, available: Dp, spec: VelaEqualTextSpec,
    style: TextStyle = LocalTextStyle.current,
): VelaEqualTextPlan {
    require(labels.isNotEmpty())
    val density = LocalDensity.current
    require(spec.minimumInset>=0.dp && spec.minimumInset<=spec.inset)
    val widthPx=with(density) { velaEqualSlotPx(available.roundToPx(),spec.slots,spec.gap.roundToPx(),
        spec.fixedSlots,spec.fixedWidth.roundToPx()) }
    val slot=with(density) { widthPx.toDp() }
    fun textWidth(inset: Dp)=with(density) { (widthPx-2*inset.roundToPx()).coerceAtLeast(0).toDp() }
    val regular=equalLabelFont(labels,textWidth(spec.inset),spec.preferred,spec.weight,style)
    if(regular!=null) return VelaEqualTextPlan(slot,regular,true,spec.inset)
    val compact=if(spec.minimumInset!=spec.inset)
        equalLabelFont(labels,textWidth(spec.minimumInset),spec.preferred,spec.weight,style) else null
    return VelaEqualTextPlan(slot,compact ?: velaReadableFloor(spec.preferred),compact!=null,spec.minimumInset)
}

internal data class VelaFramePlan(val inset: Dp, val fits: Boolean)

/** Prefer approved regular inset; reclaim decorative space only when actual widest
 * localized label at readable floor requires it. If compact cannot fit, report false
 * and keep the supported geometry; do not silently shrink or change into columns. */
@Composable
internal fun planVelaFrame(
    available: Dp, requirements: List<VelaTextGroupRequirement>,
    regularInset: Dp, compactInset: Dp = 4.dp,
): VelaFramePlan {
    val buttonStyle = MaterialTheme.typography.labelLarge
    val bodyStyle = LocalTextStyle.current
    val regular = requirements.map { planVelaEqualText(it.labels,available-regularInset*2,it.spec,
        if(it.buttonStyle)buttonStyle else bodyStyle) }
    if(regular.all { it.fits }) return VelaFramePlan(regularInset,true)
    if(regularInset==compactInset) return VelaFramePlan(regularInset,false)
    val compact = requirements.map { planVelaEqualText(it.labels,available-compactInset*2,it.spec,
        if(it.buttonStyle)buttonStyle else bodyStyle) }
    return VelaFramePlan(compactInset,compact.all { it.fits })
}
