package com.lifttracker.app.ui

import com.lifttracker.app.l10n.shownName
import com.lifttracker.app.l10n.shownTitle
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.ai.AiChatMessage
import com.lifttracker.app.ai.AiContextItem
import com.lifttracker.app.ai.AiProvider
import com.lifttracker.app.ai.CoachBlocks
import com.lifttracker.app.ai.CoachNote
import com.lifttracker.app.ai.CoachPrompts
import com.lifttracker.app.ai.PROVIDER_PRESETS
import com.lifttracker.app.ai.Protocol
import com.lifttracker.app.ai.ProviderDraft
import com.lifttracker.app.ai.RoutineChange
import com.lifttracker.app.ai.RoutineChangeStatus
import com.lifttracker.app.ai.SavedNote
import com.lifttracker.app.ai.shownName
import com.lifttracker.app.ai.Thinking
import com.lifttracker.app.domain.WorkoutSession
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.SettingsSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val Bg: Color @Composable get() = MaterialTheme.colorScheme.background
internal val CardBg: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainer
internal val CardHigh: Color @Composable get() = MaterialTheme.colorScheme.surfaceContainerHigh
internal val Outline: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
internal val Accent: Color @Composable get() = MaterialTheme.colorScheme.tertiary
internal val OnSurface: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val ErrorRed = Color(0xFFEB5757)

// ============================================================================
// Shared pieces
// ============================================================================

@Composable
internal fun Chip(
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.tertiaryContainer else CardHigh,
        border = BorderStroke(1.dp, if (selected) Accent.copy(alpha = 0.6f) else Outline),
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> Muted.copy(alpha = 0.5f)
                selected -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> OnSurface
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

/** Inline Markdown: **bold**, *italic* and `code`. */
private fun inlineMarkdown(text: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }
                    i = end + 2
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            text[i] == '*' && i + 1 < text.length && !text[i + 1].isWhitespace() -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1 && !text[end - 1].isWhitespace()) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append(text[i]); i++
                }
            }
            else -> {
                append(text[i]); i++
            }
        }
    }
}

private val NUMBERED = Regex("""^(\d+)[.)]\s+(.*)""")

/** A small Markdown renderer: headings, lists, quotes, code fences and tables shown as monospace rows. */
@Composable
internal fun MarkdownText(text: String, modifier: Modifier = Modifier, color: Color = OnSurface) {
    val codeBg = CardHigh
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var inCode = false
        val code = StringBuilder()

        @Composable
        fun CodeBlock(content: String) {
            Text(
                text = content,
                color = color,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(codeBg, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp),
            )
        }

        text.lines().forEach { raw ->
            val line = raw.trimEnd()
            val trimmed = line.trimStart()
            if (trimmed.startsWith("```")) {
                if (inCode) {
                    CodeBlock(code.toString().trimEnd('\n'))
                    code.clear()
                }
                inCode = !inCode
                return@forEach
            }
            if (inCode) {
                code.appendLine(line)
                return@forEach
            }
            when {
                trimmed.isEmpty() -> Spacer(Modifier.height(2.dp))
                trimmed.startsWith("#") -> {
                    val level = trimmed.takeWhile { it == '#' }.length
                    Text(
                        text = inlineMarkdown(trimmed.drop(level).trim(), codeBg),
                        color = color,
                        fontWeight = FontWeight.Bold,
                        fontSize = when (level) {
                            1 -> 18.sp
                            2 -> 16.sp
                            else -> 14.sp
                        },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                trimmed.startsWith("|") -> Text(
                    text = trimmed,
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
                trimmed == "---" || trimmed == "***" -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Outline),
                )
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val indent = ((line.length - trimmed.length) / 2).coerceAtMost(3)
                    Row(Modifier.padding(start = (indent * 12).dp)) {
                        Text("•  ", color = color, fontSize = 14.sp)
                        Text(inlineMarkdown(trimmed.drop(2), codeBg), color = color, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
                NUMBERED.matches(trimmed) -> {
                    val m = NUMBERED.find(trimmed)!!
                    Row {
                        Text("${m.groupValues[1]}.  ", color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(inlineMarkdown(m.groupValues[2], codeBg), color = color, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
                trimmed.startsWith(">") -> Text(
                    text = inlineMarkdown(trimmed.drop(1).trim(), codeBg),
                    color = color.copy(alpha = 0.8f),
                    fontStyle = FontStyle.Italic,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 10.dp),
                )
                else -> Text(inlineMarkdown(trimmed, codeBg), color = color, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        // A fence that is still open while the answer streams in.
        if (inCode && code.isNotEmpty()) CodeBlock(code.toString().trimEnd('\n'))
    }
}

@Composable
internal fun SetUpAiCard(viewModel: LiftTrackerViewModel, message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppIcons.Sparkles(modifier = Modifier.size(20.dp), tint = Accent)
                Text(str(R.string.set_up_the_ai_coach), color = OnSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text(message, color = Muted, fontSize = 13.sp)
            Button(
                onClick = {
                    viewModel.closeWorkoutSessionDetailLayer()
                    viewModel.openSettingsLayer(SettingsSection.AI)
                },
            ) {
                Text(str(R.string.open_ai_settings), fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// Settings → AI Coach
// ============================================================================

@Composable
internal fun AiSettingsSubScreen(
    viewModel: LiftTrackerViewModel,
    listState: LazyListState,
    onBack: () -> Unit,
) {
    val ai = viewModel.ai
    var draft by remember { mutableStateOf<ProviderDraft?>(null) }
    var initialDraft by remember { mutableStateOf<ProviderDraft?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var presetMenuOpen by remember { mutableStateOf(false) }

    fun closeForm() {
        draft = null
        initialDraft = null
        formError = null
        ai.resetModelList()
    }

    fun requestCloseForm() {
        val current = draft
        if (current != null && initialDraft != null && current != initialDraft) {
            viewModel.requestConfirmation(
                title = str(R.string.discard_unsaved_changes),
                message = str(R.string.your_edits_to_this_ai_provider_have_not_been),
                confirmLabel = str(R.string.quit_without_saving),
            ) { closeForm() }
        } else {
            closeForm()
        }
    }

    // Back leaves the form first, then the screen.
    BackHandler(enabled = draft != null) { requestCloseForm() }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SubScreenHeader(
                title = str(R.string.ai_coach),
                subtitle = str(R.string.connect_the_ai_provider_of_your_choice_for_w),
                onBack = { if (draft != null) requestCloseForm() else onBack() },
            )
        }

        val current = draft
        if (current != null) {
            item {
                ProviderForm(
                    viewModel = viewModel,
                    draft = current,
                    error = formError,
                    onChange = { draft = it; formError = null },
                    onSave = {
                        val error = ai.saveProvider(current)
                        if (error == null) closeForm() else formError = error
                    },
                    onCancel = { requestCloseForm() },
                    onDelete = current.id?.let { id ->
                        {
                            viewModel.requestConfirmation(
                                title = str(R.string.delete_provider),
                                message = str(R.string.and_its_saved_api_key_will_be_removed, current.name),
                                confirmLabel = str(R.string.delete),
                            ) {
                                ai.deleteProvider(id)
                                closeForm()
                            }
                        }
                    },
                )
            }
        } else {
            if (ai.providers.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        border = BorderStroke(1.dp, Outline),
                    ) {
                        Text(
                            text = str(R.string.no_provider_yet_add_one_with_your_own_api_ke),
                            color = Muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            items(ai.providers, key = { it.id }) { provider ->
                ProviderCard(
                    provider = provider,
                    active = provider.id == ai.activeProvider?.id,
                    onSelect = { ai.selectProvider(provider.id) },
                    onEdit = {
                        val loaded = ai.draftFrom(provider)
                        initialDraft = loaded
                        draft = loaded
                    },
                )
            }
            item {
                Box {
                    Button(onClick = { presetMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(str(R.string.add_provider), fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = presetMenuOpen, onDismissRequest = { presetMenuOpen = false }) {
                        PROVIDER_PRESETS.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(preset.shownName, fontWeight = FontWeight.SemiBold)
                                        Text(preset.protocol.label, fontSize = 11.sp, color = Muted)
                                    }
                                },
                                onClick = {
                                    presetMenuOpen = false
                                    val fresh = ai.draftFromPreset(preset)
                                    initialDraft = fresh
                                    draft = fresh
                                },
                            )
                        }
                    }
                }
            }
            item { ImageModelSettingsCard(viewModel) }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBg),
                    border = BorderStroke(1.dp, Outline),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(str(R.string.privacy), color = OnSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = str(R.string.nothing_is_sent_until_you_ask_for_an_analysi),
                            color = Muted,
                            fontSize = 12.sp,
                        )
                        if (ai.chats.isNotEmpty() || ai.analyses.isNotEmpty()) {
                            Text(
                                text = str(R.string.chats_and_workout_analyses_are_saved_on_this, ai.chats.size, ai.analyses.size),
                                color = Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderCard(provider: AiProvider, active: Boolean, onSelect: () -> Unit, onEdit: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, if (active) Accent.copy(alpha = 0.7f) else Outline),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = provider.name,
                        color = OnSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (active) {
                        Text(str(R.string.in_use), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(
                    text = provider.model.ifBlank { str(R.string.no_model_chosen) },
                    color = Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${provider.protocol.label} · ${provider.baseUrl}",
                    color = Muted.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Chip(str(R.string.edit_2), onClick = onEdit)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProviderForm(
    viewModel: LiftTrackerViewModel,
    draft: ProviderDraft,
    error: String?,
    onChange: (ProviderDraft) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val ai = viewModel.ai
    var modelMenuOpen by remember { mutableStateOf(false) }
    val plainText = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (draft.id == null) str(R.string.new_provider) else str(R.string.edit_provider),
                color = OnSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )

            OutlinedTextField(
                value = draft.name,
                onValueChange = { onChange(draft.copy(name = it)) },
                label = { Text(str(R.string.name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(str(R.string.api_type), color = Muted, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Protocol.entries.forEach { p ->
                        Chip(p.label, selected = draft.protocol == p) {
                            onChange(draft.copy(protocol = p))
                            ai.resetModelList()
                        }
                    }
                }
            }

            OutlinedTextField(
                value = draft.baseUrl,
                onValueChange = { onChange(draft.copy(baseUrl = it)) },
                label = { Text(str(R.string.base_url)) },
                singleLine = true,
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Uri),
                supportingText = {
                    Text(
                        when (draft.protocol) {
                            Protocol.OPENAI -> str(R.string.usually_ends_with_v1)
                            Protocol.ANTHROPIC -> str(R.string.https_api_anthropic_com_or_an_anthropic_comp)
                            Protocol.GEMINI -> "https://generativelanguage.googleapis.com"
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.apiKey,
                onValueChange = { onChange(draft.copy(apiKey = it)) },
                label = { Text(if (draft.needsKey) str(R.string.api_key) else str(R.string.api_key_optional)) },
                placeholder = { if (draft.hasSavedKey) Text(str(R.string.saved_leave_empty_to_keep_it)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft.model,
                    onValueChange = { onChange(draft.copy(model = it)) },
                    label = { Text(str(R.string.model)) },
                    singleLine = true,
                    keyboardOptions = plainText,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(
                        label = if (ai.isLoadingModels) str(R.string.connecting) else str(R.string.fetch_models),
                        enabled = !ai.isLoadingModels,
                    ) { ai.fetchModels(draft) }
                    if (ai.availableModels.isNotEmpty()) {
                        Box {
                            Chip(str(R.string.choose_model)) { modelMenuOpen = true }
                            DropdownMenu(
                                expanded = modelMenuOpen,
                                onDismissRequest = { modelMenuOpen = false },
                                modifier = Modifier.heightIn(max = 360.dp),
                            ) {
                                ai.availableModels.forEach { id ->
                                    DropdownMenuItem(
                                        text = { Text(id, fontSize = 13.sp) },
                                        onClick = {
                                            modelMenuOpen = false
                                            onChange(draft.copy(model = id))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                ai.modelsMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = if (ai.modelsFailed) ErrorRed else Accent,
                        fontSize = 12.sp,
                    )
                }
            }

            val levels = Thinking.levelsFor(draft.protocol, draft.model.trim())
            if (levels.size > 1) {
                val selected = Thinking.resolve(draft.protocol, draft.model.trim(), draft.thinkingLevel)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(str(R.string.thinking_effort), color = Muted, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        levels.forEach { level ->
                            Chip(level.label, selected = level == selected) { onChange(draft.copy(thinkingLevel = level)) }
                        }
                    }
                    Text(selected.description, color = Muted.copy(alpha = 0.8f), fontSize = 11.sp)
                }
            }

            OutlinedTextField(
                value = draft.maxTokens,
                onValueChange = { v -> onChange(draft.copy(maxTokens = v.filter { it.isDigit() }.take(6))) },
                label = { Text(str(R.string.max_output_tokens)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            VoiceTextField(
                value = draft.extraSystem,
                onValueChange = { onChange(draft.copy(extraSystem = it)) },
                voiceTag = "coach_instructions_mic",
                label = { Text(str(R.string.coach_instructions_optional)) },
                placeholder = { Text(str(R.string.e_g_i_train_4_days_a_week_for_powerlifting_m)) },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )

            error?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onSave, modifier = Modifier.weight(1f)) {
                    Text(str(R.string.save_2), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text(str(R.string.cancel))
                }
            }
            if (onDelete != null) {
                TextButton(onClick = onDelete) {
                    Text(str(R.string.delete_provider_2), color = ErrorRed)
                }
            }
        }
    }
}

// ============================================================================
// Coach tab: chat panel
// ============================================================================

private fun chatDate(epochMs: Long): String = SimpleDateFormat(str(R.string.mmm_d_hh_mm), L10n.locale).format(Date(epochMs))

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiCoachPanel(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    val chat = ai.currentChat
    val messages = chat?.messages.orEmpty()
    val streaming = ai.streamingChatId != null && ai.streamingChatId == chat?.id
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var providerMenuOpen by remember { mutableStateOf(false) }

    // Follow the conversation as messages arrive and the reply grows.
    LaunchedEffect(chat?.id, messages.size, ai.chatStreamingText.length) {
        val count = listState.layoutInfo.totalItemsCount
        if (count > 0) listState.scrollToItem(count - 1, Int.MAX_VALUE / 2)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg),
    ) {
        Surface(color = CardBg) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcons.Sparkles(modifier = Modifier.size(18.dp), tint = Accent)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = chat?.title ?: str(R.string.new_chat),
                        color = OnSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box {
                        Text(
                            text = (ai.activeProvider?.label ?: str(R.string.no_provider)) + if (ai.providers.size > 1) " ▾" else "",
                            color = Accent,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = ai.providers.size > 1) { providerMenuOpen = true },
                        )
                        DropdownMenu(expanded = providerMenuOpen, onDismissRequest = { providerMenuOpen = false }) {
                            ai.providers.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.label, fontSize = 13.sp) },
                                    onClick = {
                                        providerMenuOpen = false
                                        ai.selectProvider(p.id)
                                    },
                                )
                            }
                        }
                    }
                }
                Chip(str(R.string.history), enabled = ai.chats.isNotEmpty()) { ai.isHistoryOpen = true }
                Chip(str(R.string.text_new_2), enabled = chat != null) { ai.startNewChat() }
            }
        }

        if (!ai.isConfigured) {
            Box(Modifier.padding(16.dp)) {
                SetUpAiCard(
                    viewModel,
                    str(R.string.add_an_ai_provider_with_your_own_api_key_cla),
                )
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && !streaming) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = str(R.string.ask_about_your_training),
                            color = OnSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        Text(
                            text = str(R.string.choose_below_what_the_coach_can_see_your_who),
                            color = Muted,
                            fontSize = 13.sp,
                        )
                        CoachNoteCard(ai.notes) { ai.isNotesOpen = true }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CoachPrompts.QUICK_PROMPTS.forEach { (label, prompt) ->
                                Chip(label) { ai.sendChatMessage(prompt, title = label) }
                            }
                        }
                    }
                }
            }
            items(messages, key = { it.id }) { m ->
                ChatBubble(
                    viewModel = viewModel,
                    message = m,
                    onRetry = if (m.id == messages.last().id && ai.canRetry(m) && !ai.isChatStreaming) {
                        { ai.retryLastReply() }
                    } else {
                        null
                    },
                )
            }
            if (streaming) {
                item(key = "streaming") {
                    AssistantBubble {
                        val raw = ai.chatStreamingText
                        val shown = remember(raw) { CoachBlocks.visibleText(raw, streaming = true) }
                        if (shown.isNotBlank()) MarkdownText(shown)
                        // Also while a note or routine change is being written, which isn't shown.
                        if (shown.isBlank() || CoachBlocks.hasBlock(raw)) {
                            Text(str(R.string.thinking), color = Muted, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        Surface(color = CardBg) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(str(R.string.context), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Chip(
                        label = if (ai.includeTrainingInChat) str(R.string.training_log) else str(R.string.training_log_2),
                        selected = ai.includeTrainingInChat,
                    ) { ai.setIncludeTrainingInChat(!ai.includeTrainingInChat) }
                    Chip(
                        label = if (ai.notes.isEmpty()) str(R.string.coachs_note) else str(R.string.coachs_note_count, ai.notes.size),
                        selected = ai.notes.isNotEmpty(),
                        modifier = Modifier.testTag("coach_note_chip"),
                    ) { ai.isNotesOpen = true }
                    ai.chatContext.forEach { item ->
                        Chip(label = "${item.kindLabel}: ${item.shownTitle.take(28)}  ✕", selected = true) {
                            ai.toggleContextItem(item)
                        }
                    }
                    Chip(str(R.string.add)) { ai.isContextPickerOpen = true }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceTextField(
                        value = input,
                        onValueChange = { input = it },
                        voiceTag = "coach_mic",
                        placeholder = { Text(str(R.string.message_your_coach)) },
                        maxLines = 5,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f),
                    )
                    if (ai.isChatStreaming) {
                        Button(
                            onClick = { ai.stopChatReply() },
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                        ) {
                            Text(str(R.string.stop), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            enabled = input.isNotBlank(),
                            onClick = {
                                ai.sendChatMessage(input)
                                input = ""
                            },
                        ) {
                            Text(str(R.string.send), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Header shared by the coach's full-screen layers. */
@Composable
private fun CoachLayerHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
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
            Text(
                text = title,
                color = OnSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            action()
        }
    }
}

// ============================================================================
// Coach → chat history (full-screen layer)
// ============================================================================

@Composable
internal fun AiChatHistoryLayerScreen(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    val close = { ai.isHistoryOpen = false }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = true) { close() }

    Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            CoachLayerHeader(str(R.string.chat_history), close) {
                Chip(str(R.string.new_chat_2)) {
                    ai.startNewChat()
                    close()
                }
            }
            val q = query.trim()
            val shown = ai.chats.filter { c ->
                q.isEmpty() || c.title.contains(q, ignoreCase = true) || c.messages.any { it.text.contains(q, ignoreCase = true) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(str(R.string.search_chats)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            text = if (ai.chats.isEmpty()) str(R.string.no_chats_yet) else str(R.string.no_chats_match, q),
                            color = Muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                items(shown, key = { it.id }) { c ->
                    val isCurrent = c.id == ai.currentChatId
                    Card(
                        onClick = {
                            ai.openChat(c.id)
                            close()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        border = BorderStroke(1.dp, if (isCurrent) Accent.copy(alpha = 0.6f) else Outline),
                    ) {
                        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = c.title,
                                    color = OnSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                c.messages.lastOrNull { it.text.isNotBlank() }?.let { last ->
                                    Text(
                                        text = last.text.replace('\n', ' ').take(140),
                                        color = Muted,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = chatDate(c.updatedEpochMs) + str(R.string.messages, c.messages.size) +
                                        if (c.contextItems.isEmpty()) "" else " · " + c.contextItems.joinToString(", ") { it.shownTitle },
                                    color = if (isCurrent) Accent else Muted.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.requestConfirmation(
                                        title = str(R.string.delete_chat),
                                        message = str(R.string.will_be_removed_from_this_phone, c.title),
                                        confirmLabel = str(R.string.delete),
                                    ) { ai.deleteChat(c.id) }
                                },
                            ) {
                                Text(str(R.string.delete), color = ErrorRed, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Coach → coach's note (card in an empty chat, and full-screen layer)
// ============================================================================

@Composable
private fun CoachNoteCard(notes: List<CoachNote>, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("coach_note_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = if (notes.isEmpty()) str(R.string.coachs_note) else str(R.string.coachs_note_count, notes.size),
                color = OnSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            if (notes.isEmpty()) Text(str(R.string.coach_note_empty), color = Muted, fontSize = 12.sp)
            notes.take(3).forEach { Text("• ${it.text}", color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
internal fun CoachNotesLayerScreen(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    var input by rememberSaveable { mutableStateOf("") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editText by rememberSaveable { mutableStateOf("") }
    val close = { ai.isNotesOpen = false }
    BackHandler(enabled = true) { if (editingId != null) editingId = null else close() }

    Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            CoachLayerHeader(str(R.string.coachs_note), close)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "add") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(str(R.string.coach_note_explained), color = Muted, fontSize = 12.sp)
                        VoiceTextField(
                            value = input,
                            onValueChange = { input = it.take(CoachBlocks.MAX_NOTE_LENGTH) },
                            voiceTag = "coach_note_mic",
                            placeholder = { Text(str(R.string.coach_note_example)) },
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth().testTag("coach_note_input"),
                        )
                        Button(
                            enabled = input.isNotBlank(),
                            onClick = {
                                ai.addNote(input)
                                input = ""
                            },
                            modifier = Modifier.fillMaxWidth().testTag("coach_note_add"),
                        ) { Text(str(R.string.add_to_note), fontWeight = FontWeight.Bold) }
                    }
                }
                if (ai.notes.isEmpty()) {
                    item(key = "empty") { Text(str(R.string.coach_note_nothing_yet), color = Muted, fontSize = 13.sp) }
                }
                items(ai.notes, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("coach_note"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBg),
                        border = BorderStroke(1.dp, Outline),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (editingId == note.id) {
                                OutlinedTextField(
                                    value = editText,
                                    onValueChange = { editText = it.take(CoachBlocks.MAX_NOTE_LENGTH) },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier.fillMaxWidth().testTag("coach_note_edit"),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Chip(str(R.string.save_2), selected = true, enabled = editText.isNotBlank()) {
                                        ai.updateNote(note.id, editText)
                                        editingId = null
                                    }
                                    Chip(str(R.string.cancel)) { editingId = null }
                                }
                            } else {
                                Text(note.text, color = OnSurface, fontSize = 14.sp, lineHeight = 20.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = str(if (note.byCoach) R.string.note_by_the_coach else R.string.note_by_you, chatDate(note.updatedEpochMs)),
                                        color = if (note.byCoach) Accent else Muted,
                                        fontSize = 11.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Chip(str(R.string.edit_2)) {
                                        editText = note.text
                                        editingId = note.id
                                    }
                                    Chip(str(R.string.delete)) {
                                        viewModel.requestConfirmation(
                                            title = str(R.string.delete_note),
                                            message = str(R.string.delete_note_message, note.text),
                                            confirmLabel = str(R.string.delete),
                                        ) { ai.deleteNote(note.id) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Coach → add context (full-screen layer)
// ============================================================================

@Composable
internal fun AiContextPickerLayerScreen(viewModel: LiftTrackerViewModel) {
    val ai = viewModel.ai
    val close = { ai.isContextPickerOpen = false }
    var kind by rememberSaveable { mutableStateOf(AiContextItem.ROUTINE) }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = true) { close() }

    val selected = ai.chatContext
    val q = query.trim()
    // (item, subtitle) rows of the chosen kind.
    val rows: List<Pair<AiContextItem, String>> = when (kind) {
        AiContextItem.ROUTINE -> viewModel.routines.map { r ->
            AiContextItem(AiContextItem.ROUTINE, r.id, r.title) to
                (if (r.folderName.isBlank()) "" else "${r.folderName} · ") + str(R.string.exercises, r.exercises.size)
        }
        AiContextItem.EXERCISE -> {
            // Exercises you have logged come first, most-trained on top.
            val counts = remember(viewModel.workoutHistory.size) {
                val m = HashMap<String, Int>()
                viewModel.workoutHistory.forEach { s -> s.exercises.map { it.exerciseId }.distinct().forEach { m.merge(it, 1, Int::plus) } }
                m
            }
            viewModel.exercises.sortedByDescending { counts[it.id] ?: 0 }.map { e ->
                val n = counts[e.id] ?: 0
                AiContextItem(AiContextItem.EXERCISE, e.id, e.title) to
                    e.primaryMuscle.shownName + if (n > 0) str(R.string.logged_in_workouts, n) else ""
            }
        }
        else -> viewModel.workoutHistory.sortedByDescending { it.endTimeEpochSeconds }.map { s ->
            AiContextItem(AiContextItem.WORKOUT, s.id, s.title) to
                SimpleDateFormat(str(R.string.eee_mmm_d_yyyy), L10n.locale).format(Date(s.endTimeEpochSeconds * 1000)) +
                str(R.string.exercises_3, s.exercises.size)
        }
    }.filter { q.isEmpty() || it.first.title.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true) }

    Surface(color = Bg, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            CoachLayerHeader(str(R.string.add_context), close) {
                Button(onClick = close) {
                    Text(if (selected.isEmpty()) str(R.string.done) else str(R.string.done_2, selected.size), fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = str(R.string.the_coach_gets_the_full_details_and_your_log),
                    color = Muted,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AiContextItem.ROUTINE to str(R.string.routines),
                        AiContextItem.EXERCISE to str(R.string.exercises_4),
                        AiContextItem.WORKOUT to str(R.string.workouts_4),
                    ).forEach { (k, label) ->
                        val n = selected.count { it.kind == k }
                        Chip(label = if (n > 0) "$label ($n)" else label, selected = kind == k) {
                            kind = k
                            query = ""
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(str(R.string.search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (rows.isEmpty()) {
                    item { Text(str(R.string.nothing_here), color = Muted, fontSize = 13.sp) }
                }
                items(rows, key = { it.first.kind + it.first.id }) { (item, subtitle) ->
                    val isOn = selected.any { it.kind == item.kind && it.id == item.id }
                    Surface(
                        onClick = { ai.toggleContextItem(item) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isOn) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f) else CardBg,
                        border = BorderStroke(1.dp, if (isOn) Accent.copy(alpha = 0.6f) else Outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (subtitle.isNotBlank()) {
                                    Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Text(if (isOn) "✓" else "+", color = if (isOn) Accent else Muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(4.dp, 14.dp, 14.dp, 14.dp),
            color = CardBg,
            border = BorderStroke(1.dp, Outline),
            modifier = Modifier.fillMaxWidth(0.94f),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
        }
    }
}

/** What a reply added to the coach's note, each entry with a way to take it back out. */
@Composable
private fun SavedNotes(viewModel: LiftTrackerViewModel, saved: List<SavedNote>) {
    val ai = viewModel.ai
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardHigh, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = str(R.string.added_to_the_coachs_note),
            color = Accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { ai.isNotesOpen = true },
        )
        saved.forEach { note ->
            val kept = ai.notes.any { it.id == note.id }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = note.text,
                    color = if (kept) OnSurface else Muted,
                    fontSize = 13.sp,
                    textDecoration = if (kept) null else TextDecoration.LineThrough,
                    modifier = Modifier.weight(1f),
                )
                if (kept) Chip(str(R.string.undo_note), modifier = Modifier.testTag("undo_note")) { ai.deleteNote(note.id) }
                else Text(str(R.string.removed), color = Muted, fontSize = 11.sp)
            }
        }
    }
}

/** A routine change the coach proposed. It can only be accepted on the review page, which shows what changes. */
@Composable
private fun RoutineChangeCard(viewModel: LiftTrackerViewModel, change: RoutineChange) {
    val pending = change.status == RoutineChangeStatus.PENDING
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardHigh, RoundedCornerShape(10.dp))
            .padding(10.dp)
            .testTag("routine_change"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = str(R.string.suggested_change_to, change.routineTitle),
            color = if (pending) Accent else Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        if (change.summary.isNotBlank()) Text(change.summary, color = OnSurface, fontSize = 13.sp)
        if (pending) {
            Text(str(R.string.nothing_changes_until_you_accept), color = Muted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.assist.openCoachChange(change) },
                    modifier = Modifier.weight(1f).testTag("routine_change_review"),
                ) { Text(str(R.string.review_change), fontWeight = FontWeight.Bold, maxLines = 1) }
                OutlinedButton(onClick = { viewModel.assist.declineCoachChange(change) }) {
                    Text(str(R.string.decline), color = ErrorRed, maxLines = 1)
                }
            }
        } else {
            Text(
                text = when (change.status) {
                    RoutineChangeStatus.ACCEPTED -> str(R.string.change_accepted)
                    RoutineChangeStatus.COPIED -> str(R.string.change_saved_as_new)
                    RoutineChangeStatus.SUPERSEDED -> str(R.string.change_superseded)
                    else -> str(R.string.change_declined)
                },
                color = Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ChatBubble(viewModel: LiftTrackerViewModel, message: AiChatMessage, onRetry: (() -> Unit)?) {
    if (message.isUser) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                shape = RoundedCornerShape(14.dp, 4.dp, 14.dp, 14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.widthIn(max = 320.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = message.text,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
        }
        return
    }
    val clipboard = LocalClipboardManager.current
    AssistantBubble {
        if (message.text.isNotBlank()) {
            SelectionContainer { MarkdownText(message.text) }
        }
        if (message.savedNotes.isNotEmpty()) SavedNotes(viewModel, message.savedNotes)
        message.routineChanges.forEach { RoutineChangeCard(viewModel, it) }
        message.error?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            message.model?.let {
                Text(
                    text = it,
                    color = Muted.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } ?: Spacer(Modifier.weight(1f))
            if (message.text.isNotBlank()) {
                Text(
                    text = str(R.string.copy),
                    color = Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { clipboard.setText(AnnotatedString(message.text)) },
                )
            }
            if (onRetry != null) {
                Text(
                    text = str(R.string.retry),
                    color = Accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onRetry() },
                )
            }
        }
    }
}

// ============================================================================
// Workout detail → AI analysis card
// ============================================================================

@Composable
internal fun WorkoutAiAnalysisCard(viewModel: LiftTrackerViewModel, session: WorkoutSession) {
    val ai = viewModel.ai
    if (!ai.isConfigured) {
        SetUpAiCard(viewModel, str(R.string.add_an_ai_provider_to_get_a_coachs_analysis))
        return
    }
    val saved = ai.analyses[session.id]
    val running = ai.analyzingSessionId == session.id
    val busyElsewhere = ai.analyzingSessionId != null && !running

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppIcons.Sparkles(modifier = Modifier.size(18.dp), tint = Accent)
                Text(str(R.string.ai_coach_analysis), color = Accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
            when {
                running -> {
                    if (ai.analysisStreamingText.isEmpty()) {
                        Text(str(R.string.reading_your_workout), color = Muted, fontSize = 13.sp)
                    } else {
                        MarkdownText(ai.analysisStreamingText)
                    }
                    OutlinedButton(onClick = { ai.stopAnalysis() }) {
                        Text(str(R.string.stop), color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                saved != null -> {
                    if (saved.output.isNotBlank()) {
                        SelectionContainer { MarkdownText(saved.output) }
                    }
                    saved.error?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }
                    Text(
                        text = saved.model + " · " +
                            SimpleDateFormat(str(R.string.mmm_d_yyyy_hh_mm), L10n.locale).format(Date(saved.createdEpochMs)),
                        color = Muted.copy(alpha = 0.7f),
                        fontSize = 10.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busyElsewhere,
                            onClick = { ai.analyzeWorkout(session) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(str(R.string.analyze_again), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (saved.output.isNotBlank()) {
                            OutlinedButton(
                                enabled = !ai.isChatStreaming,
                                onClick = { if (ai.discussAnalysis(session)) viewModel.openCoachTab() },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(str(R.string.discuss_in_chat), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        text = str(R.string.compares_this_session_with_your_previous_per),
                        color = Muted,
                        fontSize = 12.sp,
                    )
                    Button(enabled = !busyElsewhere, onClick = { ai.analyzeWorkout(session) }) {
                        Text(str(R.string.analyze_this_workout), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
