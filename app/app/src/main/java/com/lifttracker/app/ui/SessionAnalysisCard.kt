package com.lifttracker.app.ui

import com.lifttracker.app.l10n.shownExerciseTitle
import com.lifttracker.app.l10n.shownLabel
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.domain.HeartRateComparison
import com.lifttracker.app.domain.HeartRateMerge
import com.lifttracker.app.domain.HeartRateSummary
import com.lifttracker.app.domain.MaxHeartRateSource
import com.lifttracker.app.domain.SessionAnalysis
import com.lifttracker.app.domain.SessionAnalyzer
import com.lifttracker.app.domain.SetStartSource
import com.lifttracker.app.domain.SetType
import com.lifttracker.app.domain.WeightUnit
import com.lifttracker.app.domain.WorkoutMechanics
import com.lifttracker.app.domain.WorkoutSession
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val CardDark: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainer
private val CardElevated: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
private val CardOutline: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
private val AccentBlue: Color @Composable get() = MaterialTheme.colorScheme.primary
private val AccentCyan: Color @Composable get() = MaterialTheme.colorScheme.secondary
private val AccentGreen = Color(0xFF27AE60)
private val AccentRed = Color(0xFFEB5757)
/** The watch's line when comparing it with the chest strap. */
private val WatchLineColor = Color(0xFF2F9BEA)
private val TextPrimary: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val TextSecondary: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

/** Below zone 1, then zone 1 to 5, coolest to hottest. */
private val ZoneColors = listOf(
    Color(0xFF5B6270),
    Color(0xFF8E9AAF),
    Color(0xFF2D9CDB),
    Color(0xFF27AE60),
    Color(0xFFF2994A),
    Color(0xFFEB5757)
)

/** Workout analysis on the workout detail page: pace, rest, heart rate and a line per exercise. */
@Composable
internal fun SessionAnalysisCard(viewModel: LiftTrackerViewModel, session: WorkoutSession) {
    val historySize = viewModel.workoutHistory.size
    val body = viewModel.effectiveBodyProfile
    val analysis = remember(session, historySize, body) {
        SessionAnalyzer.analyze(session, viewModel.workoutHistory.toList(), body)
    }
    val unit = viewModel.weightUnit
    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_analysis")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(str(R.string.workout_analysis), color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            OverviewRow(analysis, unit)
            analysis.comparison?.let { ComparisonRow(analysis, unit) }
            val heartRate = analysis.heartRate
            if (heartRate != null) {
                HeartRateSection(heartRate, analysis, session)
            } else {
                Text(
                    text = str(R.string.no_heart_rate_for_this_workout_wear_the_watc),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.testTag("session_analysis_no_hr")
                )
            }
            if (analysis.exercises.isNotEmpty()) {
                HorizontalDivider(color = CardOutline)
                ExerciseBreakdown(analysis, unit)
            }
            if (analysis.undoneTicks > 0) {
                Text(
                    text = if (analysis.undoneTicks == 1) {
                        str(R.string.text_1_tick_was_taken_back_during_this_workout_se)
                    } else {
                        str(R.string.ticks_were_taken_back_during_this_workout_se, analysis.undoneTicks)
                    },
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.testTag("session_analysis_undone")
                )
            }
            if (!analysis.hasSetTimes) {
                Text(
                    text = str(R.string.set_times_start_with_workouts_logged_on_this),
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun OverviewRow(analysis: SessionAnalysis, unit: WeightUnit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(
            label = str(R.string.sets_done),
            value = "${analysis.completedSets}/${analysis.totalSets}",
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = str(R.string.per_minute),
            value = WorkoutMechanics.formatWeight(analysis.volumePerMinuteKg, unit),
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = str(R.string.avg_rest),
            value = analysis.averageRestSeconds?.let { WorkoutMechanics.formatClock(it) } ?: "—",
            modifier = Modifier
                .weight(1f)
                .testTag("session_analysis_avg_rest")
        )
        analysis.averageWorkSeconds?.let { work ->
            StatTile(
                label = str(R.string.avg_set),
                value = WorkoutMechanics.formatClock(work),
                modifier = Modifier
                    .weight(1f)
                    .testTag("session_analysis_avg_set")
            )
        }
    }
}

@Composable
private fun ComparisonRow(analysis: SessionAnalysis, unit: WeightUnit) {
    val comparison = analysis.comparison ?: return
    val dateLabel = remember(comparison.previousEndEpochSeconds) {
        SimpleDateFormat(str(R.string.mmm_d), L10n.locale).format(Date(comparison.previousEndEpochSeconds * 1000L))
    }
    val parts = buildList {
        add(signed(comparison.volumeChangeKg, WorkoutMechanics.formatWeight(abs(comparison.volumeChangeKg), unit)) + str(R.string.volume_2))
        if (comparison.completedSetsChange != 0) add(signed(comparison.completedSetsChange.toDouble(), "${abs(comparison.completedSetsChange)}") + str(R.string.sets_7))
        add(signed(comparison.durationChangeSeconds.toDouble(), WorkoutMechanics.formatDuration(abs(comparison.durationChangeSeconds))) + str(R.string.time_2))
        comparison.averageBpmChange?.let { add(signed(it.toDouble(), "${abs(it)}") + str(R.string.avg_bpm)) }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardElevated)
            .padding(10.dp)
            .testTag("session_analysis_comparison")
    ) {
        Text(str(R.string.since_last_time, dateLabel), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text = parts.joinToString("  ·  "),
            color = if (comparison.volumeChangeKg >= 0) AccentGreen else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun signed(value: Double, magnitude: String): String = when {
    value > 0 -> "+$magnitude"
    value < 0 -> "−$magnitude"
    else -> "±$magnitude"
}

@Composable
private fun HeartRateSection(heartRate: HeartRateSummary, analysis: SessionAnalysis, session: WorkoutSession) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("session_analysis_hr")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(str(R.string.avg_hr), "${heartRate.averageBpm}", Modifier.weight(1f), AccentRed)
            StatTile(str(R.string.peak), "${heartRate.maxBpm}", Modifier.weight(1f), AccentRed)
            StatTile(str(R.string.low_2), "${heartRate.minBpm}", Modifier.weight(1f))
            StatTile(
                label = str(R.string.recovery),
                value = heartRate.averageRecoveryBpm?.let { "−$it" } ?: "—",
                modifier = Modifier.weight(1f),
                valueColor = AccentGreen
            )
        }
        heartRate.caloriesKcal?.let { kcal ->
            Text(
                text = str(R.string.kcal_from_heart_rate_age_weight_and_sex, kcal),
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("session_analysis_hr_calories")
            )
        }
        HeartRateMerge.describeSource(session.heartRateSamples)?.let { source ->
            Text(
                text = str(R.string.heart_rate_from_the, source),
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.testTag("session_analysis_hr_source")
            )
        }
        val comparison = remember(session) { HeartRateMerge.compare(session) }
        var comparing by rememberSaveable(session.id) { mutableStateOf(false) }
        if (comparison != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = str(R.string.compare_with_watch),
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = comparing,
                    onCheckedChange = { comparing = it },
                    modifier = Modifier.testTag("session_analysis_hr_compare_toggle")
                )
            }
        }
        HeartRateChart(heartRate, analysis, session, comparison?.takeIf { comparing })
        if (comparison != null && comparing) HeartRateComparisonStats(comparison)
        ZoneBreakdown(heartRate)
        if (heartRate.referenceSource == MaxHeartRateSource.HIGHEST_RECORDED) {
            Text(
                text = str(R.string.add_your_birth_year_or_max_heart_rate_in_pro),
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.testTag("session_analysis_body_hint")
            )
        }
        if (heartRate.averageRecoveryBpm != null) {
            Text(
                text = str(R.string.recovery_how_far_your_heart_rate_dropped_on),
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun HeartRateChart(
    heartRate: HeartRateSummary,
    analysis: SessionAnalysis,
    session: WorkoutSession,
    /** When set, the strap and the watch are drawn as two lines instead of the merged one. */
    comparison: HeartRateComparison? = null
) {
    val points = comparison?.strapPoints ?: heartRate.points
    val watchPoints = comparison?.watchPoints.orEmpty()
    val durationSec = analysis.durationSeconds.coerceAtLeast(1L)
    val startMs = session.startTimeEpochSeconds * 1000L
    val setMarks = remember(session) {
        session.exercises.flatMap { ex -> ex.sets.filter { it.completed && it.completedAtEpochMs > 0L } }
            .map { (it.completedAtEpochMs - startMs) / 1000L }
            .filter { it in 0..durationSec }
    }
    // Start to tick of each set whose start is known: shaded behind the line.
    val setSpans = remember(analysis) {
        analysis.exercises.flatMap { it.sets }.mapNotNull { set ->
            set.startedAtEpochMs?.let { (it - startMs) / 1000L to (set.completedAtEpochMs - startMs) / 1000L }
        }.filter { (_, to) -> to in 0..durationSec }.map { (from, to) -> from.coerceAtLeast(0L) to to }
    }
    val spanColor = AccentCyan.copy(alpha = 0.14f)
    val lineColor = AccentRed
    val gridColor = CardOutline
    val markColor = AccentCyan.copy(alpha = 0.55f)
    val watchColor = WatchLineColor
    val allBpm = (points + watchPoints).map { it.second }
    val minBpm = ((allBpm.minOrNull() ?: heartRate.minBpm).coerceAtMost(heartRate.minBpm) - 5).coerceAtLeast(30)
    val maxBpm = (allBpm.maxOrNull() ?: heartRate.maxBpm).coerceAtLeast(heartRate.maxBpm) + 5
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$maxBpm bpm", color = TextSecondary, fontSize = 10.sp)
        if (comparison != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("session_analysis_hr_compare_legend")) {
                Text(str(R.string.strap), color = lineColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text(str(R.string.watch_3), color = watchColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (setMarks.isNotEmpty()) {
            Text(if (setSpans.isNotEmpty()) str(R.string.set_tick) else str(R.string.set_done), color = markColor, fontSize = 10.sp)
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CardElevated)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("session_analysis_hr_chart")
            .semantics {
                contentDescription = str(R.string.heart_rate_chart_to_bpm_average, heartRate.minBpm, heartRate.maxBpm, heartRate.averageBpm)
            }
    ) {
        val range = (maxBpm - minBpm).coerceAtLeast(1).toFloat()
        fun xAt(sec: Long) = size.width * (sec.toFloat() / durationSec.toFloat()).coerceIn(0f, 1f)
        fun yAt(bpm: Int) = size.height - size.height * ((bpm - minBpm) / range).coerceIn(0f, 1f)
        listOf(0f, 0.5f, 1f).forEach { f ->
            drawLine(gridColor, Offset(0f, size.height * f), Offset(size.width, size.height * f), strokeWidth = 1.dp.toPx())
        }
        setSpans.forEach { (from, to) ->
            val left = xAt(from)
            drawRect(
                color = spanColor,
                topLeft = Offset(left, 0f),
                size = androidx.compose.ui.geometry.Size((xAt(to) - left).coerceAtLeast(1f), size.height)
            )
        }
        setMarks.forEach { sec ->
            val x = xAt(sec)
            drawLine(markColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        }
        /** Draws [series]; a pause longer than [maxGapSec] between readings is left as a gap, not bridged. */
        fun drawLineOf(series: List<Pair<Long, Int>>, color: Color, widthDp: Float, maxGapSec: Long) {
            if (series.isEmpty()) return
            if (series.size == 1) {
                drawCircle(color, radius = 3.dp.toPx(), center = Offset(xAt(series[0].first), yAt(series[0].second)))
                return
            }
            val path = Path()
            series.forEachIndexed { i, (sec, bpm) ->
                val newRun = i == 0 || sec - series[i - 1].first > maxGapSec
                if (newRun) path.moveTo(xAt(sec), yAt(bpm)) else path.lineTo(xAt(sec), yAt(bpm))
            }
            drawPath(path, color, style = Stroke(width = widthDp.dp.toPx(), cap = StrokeCap.Round))
        }
        if (comparison != null) {
            // The watch underneath and thinner, so the strap's line stays readable where they agree.
            // Each device's dropouts show as gaps: the strap sends every second, the watch less often.
            drawLineOf(watchPoints, watchColor, 1.5f, maxGapSec = 60L)
            drawLineOf(points, lineColor, 2f, maxGapSec = 15L)
        } else {
            drawLineOf(points, lineColor, 2f, maxGapSec = Long.MAX_VALUE)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("0:00", color = TextSecondary, fontSize = 10.sp)
        Text("$minBpm bpm", color = TextSecondary, fontSize = 10.sp)
        Text(WorkoutMechanics.formatDuration(analysis.durationSeconds), color = TextSecondary, fontSize = 10.sp)
    }
}

/** Strap against watch at the same moments: averages, peaks and how far apart they read. */
@Composable
private fun HeartRateComparisonStats(comparison: HeartRateComparison) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag("session_analysis_hr_compare_stats")
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(str(R.string.strap_avg), "${comparison.strapAverageBpm}", Modifier.weight(1f), AccentRed)
            StatTile(str(R.string.watch_avg), "${comparison.watchAverageBpm}", Modifier.weight(1f), WatchLineColor)
            StatTile(str(R.string.strap_peak), "${comparison.strapPeakBpm}", Modifier.weight(1f), AccentRed)
            StatTile(str(R.string.watch_peak), "${comparison.watchPeakBpm}", Modifier.weight(1f), WatchLineColor)
        }
        val bias = comparison.meanDifferenceBpm
        val direction = when {
            bias > 0 -> str(R.string.the_watch_read_bpm_higher_on_average, bias)
            bias < 0 -> str(R.string.the_watch_read_bpm_lower_on_average, -bias)
            else -> str(R.string.on_average_the_watch_matched_the_strap)
        }
        Text(
            text = str(R.string.over_readings_taken_at_the_same_time_bpm_apa, comparison.pairedSamples, direction, comparison.meanAbsoluteDifferenceBpm),
            color = TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.testTag("session_analysis_hr_compare_summary")
        )
    }
}

@Composable
private fun ZoneBreakdown(heartRate: HeartRateSummary) {
    val total = heartRate.zones.sumOf { it.seconds }
    if (total <= 0L || heartRate.referenceMaxBpm <= 0) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("session_analysis_zones")) {
        Text(
            text = if (heartRate.restingBpm != null) {
                str(R.string.time_in_zones_heart_rate_reserve_bpm_max, heartRate.restingBpm, heartRate.referenceMaxBpm, heartRate.referenceSource.description)
            } else {
                str(R.string.time_in_zones_of_bpm, heartRate.referenceMaxBpm, heartRate.referenceSource.description)
            },
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(CardElevated)
        ) {
            heartRate.zones.forEach { zone ->
                if (zone.seconds > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(zone.seconds.toFloat())
                            .fillMaxHeight()
                            .background(ZoneColors[zone.zone])
                    )
                }
            }
        }
        heartRate.zones.reversed().filter { it.zone > 0 || it.seconds > 0L }.forEach { zone ->
            val share = if (total > 0) (zone.seconds * 100 / total).toInt() else 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ZoneColors[zone.zone])
                )
                Text(
                    text = if (zone.zone > 0) "Z${zone.zone} ${zone.shownLabel}" else zone.shownLabel,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    modifier = Modifier.width(110.dp)
                )
                Text(
                    text = if (zone.zone > 0) "${zone.lowerPercent}%+" else "<50%",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.width(40.dp)
                )
                Text(
                    text = "${WorkoutMechanics.formatDuration(zone.seconds)} · $share%",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ExerciseBreakdown(analysis: SessionAnalysis, unit: WeightUnit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(str(R.string.by_exercise), color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        analysis.exercises.forEach { ex ->
            Column(modifier = Modifier.testTag("session_analysis_exercise_${ex.entryId}")) {
                Text(
                    text = shownExerciseTitle(ex.exerciseId, ex.title),
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val details = buildList {
                    add(str(R.string.sets_8, ex.completedSets, ex.totalSets))
                    if (ex.volumeKg > 0.0) add(WorkoutMechanics.formatWeight(ex.volumeKg, unit))
                    if (ex.bestOneRepMaxKg > 0.0) {
                        val perBodyWeight = ex.oneRepMaxPerBodyWeight?.let { str(R.string.bw_2, String.format(java.util.Locale.US, "%.2f", it)) }.orEmpty()
                        add(str(R.string.e1rm, WorkoutMechanics.formatWeight(ex.bestOneRepMaxKg, unit), perBodyWeight))
                    }
                    ex.activeSeconds?.takeIf { it > 0 }?.let { add(WorkoutMechanics.formatDuration(it)) }
                    ex.averageRestSeconds?.let { add(str(R.string.rest_5, WorkoutMechanics.formatClock(it))) }
                }
                Text(details.joinToString(" · "), color = TextSecondary, fontSize = 11.sp)
                if (ex.averageBpm != null) {
                    Text(
                        text = str(R.string.avg_peak_bpm, ex.averageBpm, ex.peakBpm ?: ex.averageBpm),
                        color = AccentRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val detailedSets = ex.sets.filter { it.peakBpm != null || it.workSeconds != null }
                detailedSets.forEach { set ->
                    val parts = buildList {
                        set.workSeconds?.let {
                            // A start read from heart rate is approximate.
                            val approx = if (set.startSource == SetStartSource.HEART_RATE) "~" else ""
                            add(approx + WorkoutMechanics.formatClock(it.toInt()))
                        }
                        set.averageBpm?.let { add(str(R.string.avg, it)) }
                        set.peakBpm?.let { add(str(R.string.peak_2, it)) }
                        set.restBeforeSeconds?.let { add(str(R.string.after_rest, WorkoutMechanics.formatClock(it.toInt()))) }
                    }
                    Text(
                        text = str(R.string.set_4, set.setNumber, if (set.setType == SetType.NORMAL) "" else set.setType.code) +
                            parts.joinToString(" · "),
                        color = TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.testTag("session_analysis_set_${set.setId}")
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = AccentBlue
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardElevated)
            .border(1.dp, CardOutline, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(modifier = Modifier.height(1.dp))
        Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}
