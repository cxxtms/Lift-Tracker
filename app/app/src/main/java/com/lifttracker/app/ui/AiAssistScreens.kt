package com.lifttracker.app.ui

import com.lifttracker.app.l10n.shownSetupAnswer
import com.lifttracker.app.l10n.shownSource
import com.lifttracker.app.l10n.shownName
import com.lifttracker.app.l10n.shownTitle
import com.lifttracker.app.ai.RoutineChangeStatus
import com.lifttracker.app.viewmodel.ExerciseTask
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.ai.ImageModel
import com.lifttracker.app.ai.ImageModelDraft
import com.lifttracker.app.ai.SetupAnswers
import com.lifttracker.app.domain.EquipmentType
import com.lifttracker.app.domain.ExerciseMeasure
import com.lifttracker.app.domain.MuscleGroup
import com.lifttracker.app.domain.RoutineTemplate
import com.lifttracker.app.domain.RoutineTemplateExercise
import com.lifttracker.app.domain.SetType
import com.lifttracker.app.domain.WeightUnit
import com.lifttracker.app.domain.WorkoutMechanics
import com.lifttracker.app.domain.WorkoutSetEntry
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.RoutineProposal
import com.lifttracker.app.viewmodel.SettingsSection

// ============================================================================
// Shared pieces of the AI assist layers
// ============================================================================

/** Full-screen layer with a back bar and a scrolling body. */
@Composable
private fun AssistLayer(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Surface(color = CardBg, tonalElevation = 6.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Chip(str(R.string.back), onClick = onBack)
                    Column(Modifier.weight(1f)) {
                        Text(title, color = OnSurface, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (subtitle.isNotBlank()) {
                            Text(subtitle, color = Accent, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun AssistCard(
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, if (highlighted) Accent.copy(alpha = 0.45f) else Outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun CardTitle(text: String, sparkle: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sparkle) AppIcons.Sparkles(modifier = Modifier.size(18.dp), tint = Accent)
        Text(text, color = if (sparkle) Accent else OnSurface, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, color = Muted, fontSize = 12.sp)
}

/** Progress line with a Stop button, shown while a request is running. */
@Composable
private fun BusyRow(text: String, onStop: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onStop) { Text(str(R.string.stop), color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}

/** Says that the coach's note is read for this request, and opens it. */
@Composable
private fun CoachNoteLink(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (ai.notes.isEmpty()) str(R.string.coach_note_empty_for_request) else str(R.string.coach_note_read_for_request, ai.notes.size),
            color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f),
        )
        Chip(str(R.string.coachs_note)) { ai.isNotesOpen = true }
    }
}

/** Closes every AI assist layer and opens Settings → AI Coach. */
private fun openAiSettings(viewModel: LiftTrackerViewModel) {
    viewModel.assist.closeExerciseEditor()
    viewModel.assist.closeOptimize()
    viewModel.assist.closeSetup()
    viewModel.closeExerciseDetailLayer()
    viewModel.openSettingsLayer(SettingsSection.AI)
}

@Composable
private fun NeedsProviderCard(viewModel: LiftTrackerViewModel, what: String) {
    AssistCard(highlighted = true) {
        CardTitle(str(R.string.set_up_an_ai_provider_first), sparkle = true)
        Text(str(R.string.needs_an_ai_provider_with_a_model_add_one_wi, what), color = Muted, fontSize = 13.sp)
        Button(onClick = { openAiSettings(viewModel) }) { Text(str(R.string.open_ai_settings), fontWeight = FontWeight.Bold) }
    }
}

private fun setLine(set: WorkoutSetEntry, measure: ExerciseMeasure, unit: WeightUnit): String =
    if (measure == ExerciseMeasure.WEIGHT_REPS && set.weightKg <= 0.0) str(R.string.reps_2, set.reps)
    else WorkoutMechanics.formatSetSummary(set, measure, unit)

/** "W 40 kg × 10 · 3× 60 kg × 8": the sets of a routine exercise, equal neighbours folded together. */
private fun setsLine(ex: RoutineTemplateExercise, unit: WeightUnit): String {
    val groups = mutableListOf<Pair<String, Int>>()
    ex.plannedSets.forEach { s ->
        val tag = if (s.setType == SetType.NORMAL) "" else "${s.setType.code} "
        val text = tag + setLine(s, ex.measure, unit)
        val last = groups.lastOrNull()
        if (last != null && last.first == text) groups[groups.lastIndex] = text to last.second + 1 else groups.add(text to 1)
    }
    return groups.joinToString(" · ") { (text, n) -> if (n > 1) "$n× $text" else text } +
        str(R.string.rest_4, WorkoutMechanics.formatRest(ex.restSeconds))
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    )
}

/** One exercise of a proposed routine: picture, name, sets, and what it was before when it changed. */
@Composable
private fun ProposedExerciseRow(
    viewModel: LiftTrackerViewModel,
    ex: RoutineTemplateExercise,
    badge: String? = null,
    isNew: Boolean = false,
    before: String? = null,
) {
    val def = viewModel.findExercise(ex.exerciseId, ex.exerciseTitle)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DatasetExerciseImage(imagePath = def?.imagePath.orEmpty(), contentDescription = ex.shownTitle, modifier = Modifier.size(38.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    ex.shownTitle, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) Badge(badge, if (isNew) Color(0xFF27AE60) else Accent)
                if (def == null) Badge(str(R.string.not_in_library), Color(0xFFF2994A))
            }
            Text(setsLine(ex, viewModel.weightUnit), color = Muted, fontSize = 12.sp)
            if (before != null) WasText(before)
        }
    }
}

@Composable
private fun NewExercisesNote(titles: List<String>) {
    if (titles.isEmpty()) return
    Text(
        text = str(R.string.not_in_your_library_yet_accepting_adds_which, titles.joinToString(", "), if (titles.size == 1) str(R.string.it_as_a_custom_exercise) else str(R.string.them_as_custom_exercises)),
        color = Color(0xFFF2994A),
        fontSize = 12.sp,
    )
}

// ============================================================================
// Exercise editor (create / edit a custom exercise, with AI text and picture)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseEditorLayerScreen(viewModel: LiftTrackerViewModel) {
    val assist = viewModel.assist
    val state = assist.exerciseEditor ?: return
    val ai = viewModel.ai
    val busy = assist.exerciseBusy
    val initial = remember { state }
    var templatePickerOpen by remember { mutableStateOf(false) }
    var aliasPickerOpen by remember { mutableStateOf(false) }

    val close: () -> Unit = {
        if (state != initial) {
            viewModel.requestConfirmation(
                title = str(R.string.discard_changes),
                message = str(R.string.what_you_entered_or_generated_for_this_exerc),
                confirmLabel = str(R.string.discard),
            ) { assist.closeExerciseEditor() }
        } else {
            assist.closeExerciseEditor()
        }
    }
    BackHandler(enabled = true) { close() }

    if (templatePickerOpen) {
        ExercisePickerDialog(
            title = str(R.string.picture_to_use_as_the_style_template),
            exercises = viewModel.exercises.filter { it.imagePath.isNotBlank() && it.id != state.editingId },
            otherNames = viewModel::otherNameTitles,
            onDismiss = { templatePickerOpen = false },
            onSelect = { def ->
                assist.updateExercise { it.copy(useTemplate = true, templateExerciseId = def.id) }
                templatePickerOpen = false
            },
        )
    }

    if (aliasPickerOpen) {
        ExercisePickerDialog(
            title = str(R.string.this_exercise_is_another_name_for),
            exercises = viewModel.aliasCandidates(state.editingId),
            otherNames = viewModel::otherNameTitles,
            onDismiss = { aliasPickerOpen = false },
            onSelect = { def ->
                // An alias is logged the same way as the exercise it stands for.
                assist.updateExercise { it.copy(aliasOfId = def.id, measure = viewModel.measureFor(def.id, def.title)) }
                aliasPickerOpen = false
            },
        )
    }

    AssistLayer(
        title = if (state.editingId == null) str(R.string.new_exercise) else str(R.string.edit_exercise),
        subtitle = str(R.string.your_own_exercise_saved_to_the_library),
        onBack = close,
    ) {
        // ---- AI: write the details
        item(key = "ai_text") {
            AssistCard(highlighted = true) {
                CardTitle(str(R.string.fill_in_with_ai), sparkle = true)
                if (!ai.isConfigured) {
                    Text(str(R.string.add_an_ai_provider_in_settings_ai_coach_to_h), color = Muted, fontSize = 12.sp)
                    OutlinedButton(onClick = { openAiSettings(viewModel) }) { Text(str(R.string.open_ai_settings), fontSize = 12.sp) }
                } else {
                    VoiceTextField(
                        value = state.aiRequest,
                        onValueChange = { v -> assist.updateExercise { it.copy(aiRequest = v) } },
                        label = { Text(if (state.editingId == null) str(R.string.exercise_name_or_description) else str(R.string.what_should_change_optional)) },
                        voiceTag = "exercise_ai_mic",
                        placeholder = { Text(str(R.string.e_g_landmine_press_half_kneeling_one_arm)) },
                        minLines = 1,
                        maxLines = 4,
                        enabled = busy == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (busy != null && assist.exerciseTask == ExerciseTask.DETAILS) {
                        BusyRow(busy) { assist.stopExerciseAi() }
                    } else {
                        Button(onClick = { assist.fillExerciseWithAi() }, enabled = busy == null, modifier = Modifier.fillMaxWidth()) {
                            Text(str(R.string.write_the_details), fontWeight = FontWeight.Bold)
                        }
                        Text(str(R.string.fills_the_fields_below_with_nothing_is_saved, ai.activeProvider?.label), color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }

        // ---- Picture
        item(key = "picture") {
            AssistCard {
                CardTitle(str(R.string.picture))
                val template = remember(state.useTemplate, state.templateExerciseId, state.title, state.equipment, state.primaryMuscle) {
                    assist.templateFor(state)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(132.dp)) {
                        val generated = remember(state.newImage) {
                            state.newImage?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
                        }
                        if (generated != null) {
                            Image(
                                bitmap = generated,
                                contentDescription = state.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White),
                            )
                        } else {
                            DatasetExerciseImage(
                                imagePath = if (state.removeImage) "" else state.savedImagePath,
                                contentDescription = state.title,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FieldLabel(str(R.string.style_template))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (template != null) {
                                DatasetExerciseImage(imagePath = template.imagePath, contentDescription = template.shownTitle, modifier = Modifier.size(40.dp))
                            }
                            Text(
                                text = when {
                                    template == null -> str(R.string.none_drawn_from_the_description)
                                    state.templateExerciseId == null -> str(R.string.auto, template.shownTitle)
                                    else -> template.shownTitle
                                },
                                color = OnSurface, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(str(R.string.choose_2), enabled = busy == null) { templatePickerOpen = true }
                            Chip(str(R.string.auto_2), selected = state.useTemplate && state.templateExerciseId == null, enabled = busy == null) {
                                assist.updateExercise { it.copy(useTemplate = true, templateExerciseId = null) }
                            }
                            Chip(str(R.string.none), selected = !state.useTemplate, enabled = busy == null) {
                                assist.updateExercise { it.copy(useTemplate = false) }
                            }
                        }
                    }
                }
                Text(
                    str(R.string.the_template_is_an_existing_exercise_picture),
                    color = Muted, fontSize = 11.sp,
                )
                if (ai.imageModel == null) {
                    Text(str(R.string.no_picture_model_is_set_up_yet_add_one_in_se), color = Muted, fontSize = 12.sp)
                    OutlinedButton(onClick = { openAiSettings(viewModel) }) { Text(str(R.string.open_ai_settings), fontSize = 12.sp) }
                } else {
                    VoiceTextField(
                        value = state.imageNotes,
                        onValueChange = { v -> assist.updateExercise { it.copy(imageNotes = v) } },
                        voiceTag = "picture_wishes_mic",
                        label = { Text(str(R.string.picture_wishes_optional)) },
                        placeholder = { Text(str(R.string.e_g_side_view_show_start_and_end_position)) },
                        maxLines = 3,
                        enabled = busy == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (busy != null && assist.exerciseTask == ExerciseTask.PICTURE) {
                        BusyRow(busy) { assist.stopExerciseAi() }
                    } else {
                        val hasPicture = state.newImage != null || (state.savedImagePath.isNotBlank() && !state.removeImage)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { assist.generateExercisePicture() }, enabled = busy == null, modifier = Modifier.weight(1f)) {
                                Text(if (hasPicture) str(R.string.draw_again) else str(R.string.generate_picture), fontWeight = FontWeight.Bold)
                            }
                            if (hasPicture) {
                                OutlinedButton(
                                    onClick = { assist.updateExercise { it.copy(newImage = null, removeImage = true) } },
                                    enabled = busy == null,
                                ) { Text(str(R.string.remove), color = ErrorRed, fontSize = 12.sp) }
                            }
                        }
                        Text(str(R.string.uses_picture_models_charge_per_picture, ai.imageModel?.label), color = Muted, fontSize = 11.sp)
                    }
                }
                assist.exerciseNote?.let { Text(it, color = Color(0xFFF2994A), fontSize = 12.sp) }
            }
        }

        assist.exerciseError?.let { msg ->
            item(key = "error") { Text(msg, color = ErrorRed, fontSize = 13.sp) }
        }

        // ---- Fields
        item(key = "fields") {
            AssistCard {
                CardTitle(str(R.string.details))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { v -> assist.updateExercise { it.copy(title = v) } },
                    label = { Text(str(R.string.name_required)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldLabel(str(R.string.main_muscle_group))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MuscleGroup.entries.forEach { m ->
                        Chip(m.shownName, selected = state.primaryMuscle == m) {
                            assist.updateExercise { it.copy(primaryMuscle = m, secondaryMuscles = it.secondaryMuscles - m) }
                        }
                    }
                }
                FieldLabel(str(R.string.also_works))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MuscleGroup.entries.filter { it != state.primaryMuscle }.forEach { m ->
                        Chip(m.shownName, selected = m in state.secondaryMuscles) {
                            assist.updateExercise { it.copy(secondaryMuscles = if (m in it.secondaryMuscles) it.secondaryMuscles - m else it.secondaryMuscles + m) }
                        }
                    }
                }
                FieldLabel(str(R.string.equipment_2))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EquipmentType.entries.forEach { e ->
                        Chip(e.shownName, selected = state.equipment == e) { assist.updateExercise { it.copy(equipment = e) } }
                    }
                }
                FieldLabel(str(R.string.logged_as_2))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExerciseMeasure.entries.forEach { m ->
                        Chip(m.shortLabel, selected = state.measure == m) { assist.updateExercise { it.copy(measure = m) } }
                    }
                }
                OutlinedTextField(
                    value = state.targetMuscle,
                    onValueChange = { v -> assist.updateExercise { it.copy(targetMuscle = v) } },
                    label = { Text(str(R.string.target_muscle)) },
                    placeholder = { Text(str(R.string.e_g_biceps)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.summary,
                    onValueChange = { v -> assist.updateExercise { it.copy(summary = v) } },
                    label = { Text(str(R.string.summary)) },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.instructionsText,
                    onValueChange = { v -> assist.updateExercise { it.copy(instructionsText = v) } },
                    label = { Text(str(R.string.how_to_do_it_one_step_per_line)) },
                    minLines = 4,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.cuesText,
                    onValueChange = { v -> assist.updateExercise { it.copy(cuesText = v) } },
                    label = { Text(str(R.string.coaching_cues_one_per_line)) },
                    minLines = 3,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // ---- Alias of an existing exercise
        item(key = "alias") {
            AssistCard {
                CardTitle(str(R.string.alias_of_an_existing_exercise))
                val target = viewModel.exercises.find { it.id == state.aliasOfId }
                if (target == null) {
                    Text(
                        str(R.string.if_this_is_your_own_name_for_an_exercise_tha),
                        color = Muted, fontSize = 12.sp,
                    )
                    OutlinedButton(onClick = { aliasPickerOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(str(R.string.choose_exercise), fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DatasetExerciseImage(imagePath = target.imagePath, contentDescription = target.shownTitle, modifier = Modifier.size(44.dp))
                        Column(Modifier.weight(1f)) {
                            Text(target.shownTitle, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${target.shownSource} · ${target.primaryMuscle.shownName} · ${target.equipment.shownName}", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text(str(R.string.workouts_logged_under_either_name_count_as_t), color = Muted, fontSize = 12.sp)
                    if (busy != null && assist.exerciseTask == ExerciseTask.COPY) {
                        BusyRow(busy) { assist.stopExerciseAi() }
                    } else {
                        Button(
                            onClick = {
                                val hasOwnContent = state.summary.isNotBlank() || state.instructionsText.isNotBlank() || state.cuesText.isNotBlank() ||
                                    state.targetMuscle.isNotBlank() || state.newImage != null || (state.savedImagePath.isNotBlank() && !state.removeImage)
                                if (hasOwnContent) {
                                    viewModel.requestConfirmation(
                                        title = str(R.string.replace_details_and_picture),
                                        message = str(R.string.the_details_and_picture_in_this_form_will_be, target.shownTitle),
                                        confirmLabel = str(R.string.replace_2),
                                    ) { assist.fillFromAliasTarget() }
                                } else {
                                    assist.fillFromAliasTarget()
                                }
                            },
                            enabled = busy == null,
                            modifier = Modifier.fillMaxWidth().testTag("alias_fill_button"),
                        ) { Text(str(R.string.copy_details_picture_from_it), fontWeight = FontWeight.Bold) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { aliasPickerOpen = true }, enabled = busy == null, modifier = Modifier.weight(1f)) { Text(str(R.string.change)) }
                        OutlinedButton(onClick = { assist.updateExercise { it.copy(aliasOfId = "") } }, enabled = busy == null, modifier = Modifier.weight(1f)) {
                            Text(str(R.string.remove_alias), color = ErrorRed)
                        }
                    }
                }
            }
        }

        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val fromSettings = viewModel.isSettingsLayerOpen
                            if (assist.saveExercise() && !fromSettings) viewModel.openExerciseDetailLayer(viewModel.selectedExerciseId)
                        },
                        enabled = busy == null && state.title.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) { Text(str(R.string.save_exercise), fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = close, modifier = Modifier.weight(1f)) { Text(str(R.string.cancel)) }
                }
                state.editingId?.let { id ->
                    TextButton(
                        onClick = {
                            viewModel.requestConfirmation(
                                title = str(R.string.delete_exercise),
                                message = str(R.string.and_its_picture_will_be_removed_from_your_li, state.title),
                                confirmLabel = str(R.string.delete),
                            ) {
                                assist.closeExerciseEditor()
                                viewModel.deleteCustomExercise(id)
                            }
                        },
                    ) { Text(str(R.string.delete_exercise_2), color = ErrorRed) }
                }
            }
        }
    }
}

// ============================================================================
// Routine optimizer (proposal → accept, save as copy, or discard)
// ============================================================================

private val OPTIMIZE_GOALS: List<String> get() = listOf(
    str(R.string.more_muscle_building_volume),
    str(R.string.fit_it_in_45_minutes),
    str(R.string.break_my_plateau),
    str(R.string.easier_on_my_joints),
    str(R.string.update_the_loads_from_my_last_sessions),
)

/** Each exercise with the one it corresponds to in [before]: the first bench press with the first one, the second with the second. */
internal fun matchExercises(
    before: List<RoutineTemplateExercise>,
    after: List<RoutineTemplateExercise>,
): List<Pair<RoutineTemplateExercise, RoutineTemplateExercise?>> {
    val left = before.groupBy { it.exerciseId }.mapValues { it.value.toMutableList() }
    return after.map { it to left[it.exerciseId]?.removeFirstOrNull() }
}

/** What the AI suggests and the proposed routine, compared with [routine] as it is now (null: it no longer exists). */
private fun LazyListScope.proposalItems(viewModel: LiftTrackerViewModel, routine: RoutineTemplate?, proposal: RoutineProposal) {
    val unit = viewModel.weightUnit
    val before = routine?.exercises.orEmpty()
    val proposed = proposal.proposed
    val matched = matchExercises(before, proposed.exercises)
    val removed = before.filter { old -> matched.none { it.second === old } }
    val unchanged = routine != null && removed.isEmpty() && routine.title == proposed.title && routine.notes == proposed.notes &&
        proposed.exercises.map { it.exerciseId to setsLine(it, unit) } == before.map { it.exerciseId to setsLine(it, unit) }

    item(key = "summary") {
        AssistCard(highlighted = true) {
            CardTitle(str(R.string.what_the_ai_suggests), sparkle = true)
            if (proposal.summary.isNotBlank()) MarkdownText(proposal.summary)
            if (unchanged) Text(str(R.string.the_exercises_and_sets_are_the_same_as_in_yo), color = Muted, fontSize = 12.sp)
            proposal.changes.forEach { change ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(change, color = OnSurface, fontSize = 13.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
    item(key = "proposed") {
        AssistCard {
            CardTitle(str(R.string.proposed_routine))
            Text(proposed.title, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (routine != null && routine.title != proposed.title) WasText(routine.title)
            if (proposed.notes.isNotBlank()) Text(proposed.notes, color = Muted, fontSize = 12.sp)
            if (routine != null && routine.notes.isNotBlank() && routine.notes != proposed.notes) WasText(routine.notes)
            HorizontalDivider(color = CardHigh)
            matched.forEach { (ex, was) ->
                val line = setsLine(ex, unit)
                val wasLine = was?.let { setsLine(it, unit) }
                ProposedExerciseRow(
                    viewModel = viewModel,
                    ex = ex,
                    badge = when {
                        routine == null -> null
                        was == null -> str(R.string.text_new)
                        wasLine != line -> str(R.string.changed)
                        else -> null
                    },
                    isNew = was == null,
                    before = wasLine?.takeIf { it != line },
                )
            }
            if (removed.isNotEmpty()) {
                HorizontalDivider(color = CardHigh)
                FieldLabel(str(R.string.removed))
                removed.forEach { ex ->
                    Text("${ex.shownTitle} — ${setsLine(ex, unit)}", color = Muted, fontSize = 12.sp, textDecoration = TextDecoration.LineThrough)
                }
            }
            NewExercisesNote(proposal.newExerciseTitles)
        }
    }
}

@Composable
private fun WasText(before: String) {
    Text(str(R.string.was, before), color = Muted.copy(alpha = 0.7f), fontSize = 11.sp, textDecoration = TextDecoration.LineThrough)
}

// ============================================================================
// Coach chat → review a proposed routine change (accept, save as copy, or decline)
// ============================================================================

@Composable
internal fun CoachChangeReviewLayerScreen(viewModel: LiftTrackerViewModel) {
    val assist = viewModel.assist
    val review = assist.coachReview ?: return
    val routine = viewModel.routines.find { it.id == review.change.routineId }?.let(viewModel::currentPlan)

    BackHandler(enabled = true) { assist.closeCoachChange() }

    AssistLayer(
        title = str(R.string.review_the_coachs_change),
        subtitle = review.change.routineTitle,
        onBack = { assist.closeCoachChange() },
    ) {
        proposalItems(viewModel, routine, review.proposal)
        if (viewModel.ai.routineChange(review.change.id)?.status != RoutineChangeStatus.PENDING) {
            item(key = "outdated") { Text(str(R.string.change_superseded), color = Muted, fontSize = 13.sp) }
            return@AssistLayer
        }
        item(key = "decide") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (routine == null) {
                    Text(str(R.string.coach_change_routine_gone), color = Muted, fontSize = 12.sp)
                } else {
                    Button(
                        onClick = { assist.acceptCoachChange(asCopy = false) },
                        modifier = Modifier.fillMaxWidth().testTag("coach_change_accept"),
                    ) {
                        Text(str(R.string.accept_replace_my_routine), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { assist.acceptCoachChange(asCopy = true) },
                    modifier = Modifier.fillMaxWidth().testTag("coach_change_copy"),
                ) {
                    Text(if (routine == null) str(R.string.save_as_a_new_routine) else str(R.string.keep_both_save_as_a_copy))
                }
                OutlinedButton(
                    onClick = { assist.declineCoachChange(review.change) },
                    modifier = Modifier.fillMaxWidth().testTag("coach_change_decline"),
                ) {
                    Text(str(R.string.decline), color = ErrorRed)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoutineOptimizeLayerScreen(viewModel: LiftTrackerViewModel) {
    val assist = viewModel.assist
    val routine = assist.optimizeTarget ?: return
    val proposal = assist.optimizeProposal

    BackHandler(enabled = true) { if (proposal != null) assist.discardOptimizeProposal() else assist.closeOptimize() }

    AssistLayer(
        title = str(R.string.optimize_routine),
        subtitle = routine.title,
        onBack = { assist.closeOptimize() },
    ) {
        if (!viewModel.ai.isConfigured) {
            item { NeedsProviderCard(viewModel, str(R.string.optimizing_a_routine)) }
            return@AssistLayer
        }
        if (proposal == null) {
            item(key = "ask") {
                AssistCard(highlighted = true) {
                    CardTitle(str(R.string.what_should_the_ai_improve), sparkle = true)
                    VoiceTextField(
                        value = assist.optimizeGoal,
                        onValueChange = { assist.optimizeGoal = it },
                        voiceTag = "optimize_goal_mic",
                        label = { Text(str(R.string.your_goal_for_this_routine_optional)) },
                        placeholder = { Text(str(R.string.leave_empty_for_a_general_review)) },
                        minLines = 2,
                        maxLines = 5,
                        enabled = assist.optimizeBusy == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OPTIMIZE_GOALS.forEach { g ->
                            Chip(g, selected = assist.optimizeGoal == g, enabled = assist.optimizeBusy == null) {
                                assist.optimizeGoal = if (assist.optimizeGoal == g) "" else g
                            }
                        }
                    }
                    val busy = assist.optimizeBusy
                    if (busy != null) {
                        BusyRow(busy) { assist.stopOptimize() }
                    } else {
                        Button(onClick = { assist.runOptimize() }, modifier = Modifier.fillMaxWidth()) {
                            Text(str(R.string.optimize_with_ai_2), fontWeight = FontWeight.Bold)
                        }
                    }
                    assist.optimizeError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                    CoachNoteLink(viewModel)
                    Text(
                        str(R.string.sends_this_routine_your_recent_sets_of_its_e, viewModel.ai.activeProvider?.label),
                        color = Muted, fontSize = 11.sp,
                    )
                }
            }
            item(key = "current") {
                AssistCard {
                    CardTitle(str(R.string.current_routine))
                    if (routine.exercises.isEmpty()) Text(str(R.string.no_exercises_yet), color = Muted, fontSize = 12.sp)
                    routine.exercises.forEach { ex -> ProposedExerciseRow(viewModel, ex) }
                }
            }
        } else {
            proposalItems(viewModel, routine, proposal)
            item(key = "decide") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { assist.acceptOptimize(asCopy = false) }, modifier = Modifier.fillMaxWidth()) {
                        Text(str(R.string.accept_replace_my_routine), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { assist.acceptOptimize(asCopy = true) }, modifier = Modifier.fillMaxWidth()) {
                        Text(str(R.string.keep_both_save_as_a_copy))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { assist.discardOptimizeProposal() }, modifier = Modifier.weight(1f)) { Text(str(R.string.ask_again)) }
                        OutlinedButton(onClick = { assist.closeOptimize() }, modifier = Modifier.weight(1f)) { Text(str(R.string.discard), color = ErrorRed) }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Routine set-up (questions or workout history → program → pick routines to add)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoutineSetupLayerScreen(viewModel: LiftTrackerViewModel) {
    val assist = viewModel.assist
    val proposal = assist.setupProposal
    val answers = assist.setupAnswers
    val busy = assist.setupBusy

    BackHandler(enabled = true) { if (proposal != null) assist.discardSetupProposal() else assist.closeSetup() }

    AssistLayer(
        title = str(R.string.ai_routine_set_up),
        subtitle = str(R.string.a_program_built_for_you_as_routines),
        onBack = { assist.closeSetup() },
    ) {
        if (!viewModel.ai.isConfigured) {
            item { NeedsProviderCard(viewModel, str(R.string.setting_up_routines)) }
            return@AssistLayer
        }
        if (proposal == null) {
            item(key = "source") {
                AssistCard(highlighted = true) {
                    CardTitle(str(R.string.what_should_the_program_be_based_on), sparkle = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(str(R.string.my_answers), selected = !answers.useHistory, enabled = busy == null) {
                            assist.setupAnswers = answers.copy(useHistory = false)
                        }
                        Chip(str(R.string.my_workout_history), selected = answers.useHistory, enabled = busy == null && assist.canSetupFromHistory) {
                            assist.setupAnswers = answers.copy(useHistory = true)
                        }
                    }
                    Text(
                        text = when {
                            !assist.canSetupFromHistory -> str(R.string.log_at_least_3_workouts_to_build_a_program_f)
                            answers.useHistory -> str(R.string.your_level_exercises_and_loads_are_read_from, viewModel.workoutHistory.size)
                            else -> str(R.string.tell_the_ai_your_level_and_it_starts_from_th)
                        },
                        color = Muted, fontSize = 12.sp,
                    )
                }
            }
            item(key = "questions") {
                AssistCard {
                    if (!answers.useHistory) {
                        FieldLabel(str(R.string.how_long_have_you_been_lifting))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SetupAnswers.LEVELS.forEach { v ->
                                Chip(shownSetupAnswer(v), selected = answers.level == v, enabled = busy == null) { assist.setupAnswers = answers.copy(level = v) }
                            }
                        }
                    }
                    FieldLabel(str(R.string.main_goal))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetupAnswers.GOALS.forEach { v ->
                            Chip(shownSetupAnswer(v), selected = answers.goal == v, enabled = busy == null) { assist.setupAnswers = answers.copy(goal = v) }
                        }
                    }
                    FieldLabel(str(R.string.training_days_per_week))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (2..6).forEach { v ->
                            Chip("$v", selected = answers.daysPerWeek == v, enabled = busy == null) { assist.setupAnswers = answers.copy(daysPerWeek = v) }
                        }
                    }
                    FieldLabel(str(R.string.time_per_session))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetupAnswers.MINUTES.forEach { v ->
                            Chip(str(R.string.min, v), selected = answers.sessionMinutes == v, enabled = busy == null) { assist.setupAnswers = answers.copy(sessionMinutes = v) }
                        }
                    }
                    FieldLabel(str(R.string.equipment_you_can_use))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetupAnswers.EQUIPMENT.forEach { v ->
                            Chip(shownSetupAnswer(v), selected = v in answers.equipment, enabled = busy == null) {
                                val next = if (v in answers.equipment) answers.equipment - v else answers.equipment + v
                                assist.setupAnswers = answers.copy(equipment = next)
                            }
                        }
                    }
                    VoiceTextField(
                        value = answers.notes,
                        onValueChange = { assist.setupAnswers = answers.copy(notes = it) },
                        voiceTag = "setup_notes_mic",
                        label = { Text(str(R.string.anything_else_optional)) },
                        placeholder = { Text(str(R.string.e_g_sore_lower_back_want_bigger_shoulders_no)) },
                        minLines = 2,
                        maxLines = 5,
                        enabled = busy == null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (busy != null) {
                        BusyRow(busy) { assist.stopSetup() }
                    } else {
                        Button(onClick = { assist.runSetup() }, enabled = answers.equipment.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                            Text(str(R.string.build_my_program), fontWeight = FontWeight.Bold)
                        }
                    }
                    assist.setupError?.let { Text(it, color = ErrorRed, fontSize = 13.sp) }
                    CoachNoteLink(viewModel)
                    Text(
                        text = str(R.string.sends_your_answers) + (if (answers.useHistory) str(R.string.your_logged_workouts_body_weight_and_saved_r) else "") +
                            str(R.string.to_you_choose_which_routines_to_keep, viewModel.ai.activeProvider?.label),
                        color = Muted, fontSize = 11.sp,
                    )
                }
            }
        } else {
            item(key = "summary") {
                AssistCard(highlighted = true) {
                    CardTitle(str(R.string.your_program), sparkle = true)
                    if (proposal.summary.isNotBlank()) MarkdownText(proposal.summary)
                    NewExercisesNote(proposal.newExerciseTitles)
                }
            }
            proposal.routines.forEachIndexed { index, r ->
                item(key = "routine_$index") { SetupRoutineCard(viewModel, r, index in assist.setupSelected) { checked ->
                    assist.setupSelected = if (checked) assist.setupSelected + index else assist.setupSelected - index
                } }
            }
            item(key = "decide") {
                val count = assist.setupSelected.size
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { assist.acceptSetup() }, enabled = count > 0, modifier = Modifier.fillMaxWidth()) {
                        Text(if (count == 1) str(R.string.add_1_routine) else str(R.string.add_routines, count), fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { assist.discardSetupProposal() }, modifier = Modifier.weight(1f)) { Text(str(R.string.change_answers)) }
                        OutlinedButton(onClick = { assist.closeSetup() }, modifier = Modifier.weight(1f)) { Text(str(R.string.discard), color = ErrorRed) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupRoutineCard(viewModel: LiftTrackerViewModel, routine: RoutineTemplate, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, if (checked) Accent.copy(alpha = 0.45f) else Outline),
    ) {
        Column(Modifier.padding(start = 4.dp, end = 14.dp, top = 6.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCheckedChange(!checked) },
            ) {
                Checkbox(checked = checked, onCheckedChange = onCheckedChange)
                Column(Modifier.weight(1f)) {
                    Text(routine.title, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = str(R.string.exercises_sets, routine.exercises.size, routine.exercises.sumOf { it.sets.size }) +
                            if (routine.folderName.isBlank()) "" else " · ${routine.folderName}",
                        color = Muted, fontSize = 11.sp,
                    )
                }
            }
            Column(Modifier.padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (routine.notes.isNotBlank()) Text(routine.notes, color = Muted, fontSize = 12.sp)
                routine.exercises.forEach { ex -> ProposedExerciseRow(viewModel, ex) }
            }
        }
    }
}

// ============================================================================
// Settings → AI Coach: picture model
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ImageModelSettingsCard(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    var draft by remember { mutableStateOf<ImageModelDraft?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val saved = ai.imageModel
    val plainText = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)

    AssistCard(highlighted = draft != null) {
        CardTitle(str(R.string.picture_model))
        Text(str(R.string.draws_the_pictures_of_exercises_you_create_i), color = Muted, fontSize = 12.sp)
        val d = draft
        if (d == null) {
            if (saved == null) {
                Text(str(R.string.not_set_up_2), color = OnSurface, fontSize = 13.sp)
            } else {
                Text(saved.model, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("${saved.protocol.label} · ${saved.baseUrl}", color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(onClick = { draft = ai.imageDraft(); error = null }) {
                Text(if (saved == null) str(R.string.set_up_picture_model) else str(R.string.edit_2), fontWeight = FontWeight.Bold)
            }
        } else {
            FieldLabel(str(R.string.api_type))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ImageModel.PROTOCOLS.forEach { p ->
                    Chip(if (p == com.lifttracker.app.ai.Protocol.OPENAI) str(R.string.openai_images_api) else "Google Gemini", selected = d.protocol == p) {
                        if (d.protocol != p) {
                            draft = d.copy(
                                protocol = p, baseUrl = ImageModel.defaultBaseUrl(p), model = ImageModel.defaultModel(p),
                                keyFromProviderId = null, hasSavedKey = false,
                            )
                        }
                    }
                }
            }
            val reusable = ai.imageCapableProviders.filter { it.protocol == d.protocol }
            if (reusable.isNotEmpty()) {
                FieldLabel(str(R.string.use_the_address_and_key_of_a_chat_provider))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reusable.forEach { p ->
                        Chip(p.name, selected = d.keyFromProviderId == p.id) {
                            draft = d.copy(baseUrl = p.baseUrl, keyFromProviderId = p.id, apiKey = "")
                        }
                    }
                }
            }
            OutlinedTextField(
                value = d.baseUrl,
                onValueChange = { draft = d.copy(baseUrl = it) },
                label = { Text(str(R.string.base_url)) },
                singleLine = true,
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = d.apiKey,
                onValueChange = { draft = d.copy(apiKey = it) },
                label = { Text(str(R.string.api_key)) },
                placeholder = {
                    when {
                        d.keyFromProviderId != null -> Text(str(R.string.using_the_chat_providers_key))
                        d.hasSavedKey -> Text(str(R.string.saved_leave_empty_to_keep_it))
                    }
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = d.model,
                onValueChange = { draft = d.copy(model = it) },
                label = { Text(str(R.string.model)) },
                supportingText = {
                    Text(
                        if (d.protocol == com.lifttracker.app.ai.Protocol.GEMINI) str(R.string.a_gemini_model_with_image_output_e_g_gemini)
                        else str(R.string.a_model_of_the_images_api_e_g_gpt_image_1_te),
                    )
                },
                singleLine = true,
                keyboardOptions = plainText,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        error = ai.saveImageModel(d)
                        if (error == null) draft = null
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(str(R.string.save_2), fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = { draft = null; error = null }, modifier = Modifier.weight(1f)) { Text(str(R.string.cancel)) }
            }
            if (saved != null) {
                TextButton(onClick = { ai.removeImageModel(); draft = null }) { Text(str(R.string.remove_picture_model), color = ErrorRed) }
            }
        }
    }
}

// ============================================================================
// Settings → Exercise Library: the user's own exercises
// ============================================================================

@Composable
internal fun UserExercisesSettingsCard(viewModel: LiftTrackerViewModel) {
    val mine = viewModel.exercises.filter { it.isCustom }
    val expanded = viewModel.isUserExercisesExpanded
    AssistCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = if (expanded) str(R.string.fold) else str(R.string.unfold)) { viewModel.toggleUserExercisesExpanded() },
        ) {
            Box(Modifier.weight(1f)) { CardTitle(str(R.string.your_exercises, mine.size)) }
            if (expanded) {
                AppIcons.ChevronDown(modifier = Modifier.size(18.dp), tint = Accent)
            } else {
                AppIcons.ChevronRight(modifier = Modifier.size(18.dp), tint = Muted)
            }
        }
        if (!expanded) return@AssistCard
        Text(
            str(R.string.exercises_you_created_or_that_came_in_with_a),
            color = Muted, fontSize = 12.sp,
        )
        if (mine.isEmpty()) {
            Text(str(R.string.none_yet), color = OnSurface, fontSize = 13.sp)
        }
        mine.forEach { ex ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { viewModel.assist.openEditExercise(ex) },
            ) {
                DatasetExerciseImage(imagePath = ex.imagePath, contentDescription = ex.title, modifier = Modifier.size(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(ex.title, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = (viewModel.aliasTargetOf(ex)?.let { str(R.string.alias_of_2, it.shownTitle) } ?: "") +
                            "${ex.primaryMuscle.shownName} · ${ex.equipment.shownName}" +
                            (if (ex.instructions.isEmpty()) str(R.string.no_how_to_yet) else "") +
                            (if (ex.imagePath.isBlank()) str(R.string.no_picture) else ""),
                        color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Chip(str(R.string.edit_2)) { viewModel.assist.openEditExercise(ex) }
                Chip(str(R.string.delete)) {
                    viewModel.requestConfirmation(
                        title = str(R.string.delete_exercise),
                        message = str(R.string.and_its_picture_will_be_removed_from_your_li, ex.title),
                        confirmLabel = str(R.string.delete),
                    ) { viewModel.deleteCustomExercise(ex.id) }
                }
            }
        }
        Button(onClick = { viewModel.assist.openNewExercise() }, modifier = Modifier.fillMaxWidth()) {
            Text(str(R.string.new_exercise_2), fontWeight = FontWeight.Bold)
        }
    }
}
