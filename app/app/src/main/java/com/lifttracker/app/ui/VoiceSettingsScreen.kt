package com.lifttracker.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.R
import com.lifttracker.app.l10n.AppLanguage
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.l10n.str
import com.lifttracker.app.viewmodel.OfflineSpeechUi
import com.lifttracker.app.viewmodel.VoiceController
import com.lifttracker.app.voice.XAsrModel
import com.lifttracker.app.voice.OfflineSpeech
import com.lifttracker.app.voice.SpeechModels
import com.lifttracker.app.voice.VocabularyPack
import com.lifttracker.app.voice.VoiceEngineChoice
import com.lifttracker.app.voice.VoiceLanguage

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun CardHeading(text: String) = Text(text, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Text(text, color = Muted, fontSize = 12.sp, modifier = modifier)

/** A switch whose whole row can be tapped; [tag] marks it for tests. */
@Composable
private fun ToggleRow(title: String, about: String, checked: Boolean, tag: String, aboutTag: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(about, color = Muted, fontSize = 11.sp, modifier = if (aboutTag != null) Modifier.testTag(aboutTag) else Modifier)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

// ============================================================================
// Language
// ============================================================================

/** Settings › Language. Picking one brings the whole app back in it. */
@Composable
internal fun LanguageSettingsSubScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val current = remember(context) { L10n.current(context) }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { SubScreenHeader(title = str(R.string.language_title), subtitle = str(R.string.language_subtitle), onBack = onBack) }
        item {
            SettingsCard {
                AppLanguage.entries.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(language == current, role = Role.RadioButton) { activity?.let { L10n.set(it, language) } }
                            .padding(vertical = 6.dp)
                            .testTag("language_${language.name}"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = language == current, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text(language.shownName, color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (language == AppLanguage.SYSTEM) Note(str(R.string.language_system_about))
                        }
                    }
                }
            }
        }
        item { Note(str(R.string.language_note)) }
        item { Note(str(R.string.language_watch_note)) }
    }
}

/** Languages are named in themselves, so either one can be found from the other. */
internal val AppLanguage.shownName: String
    get() = str(
        when (this) {
            AppLanguage.SYSTEM -> R.string.language_system
            AppLanguage.ENGLISH -> R.string.language_english
            AppLanguage.CHINESE -> R.string.language_chinese
        },
    )

// ============================================================================
// Voice input
// ============================================================================

/** The recognizer in use, for the Settings hub. */
@Composable
internal fun voiceBadge(voice: VoiceController): String {
    val model = voice.models?.state?.collectAsState()?.value
    val offline = voice.settings.engine == VoiceEngineChoice.XASR && model is SpeechModels.State.Installed
    return str(if (offline) R.string.voice_badge_offline else R.string.voice_badge_phone)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceSettingsSubScreen(voice: VoiceController, onBack: () -> Unit) {
    LaunchedEffect(Unit) { voice.refresh() }
    val models = voice.models
    val model = models?.state?.collectAsState()?.value
    val settings = voice.settings
    LazyColumn(
        state = rememberLazyListState(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.testTag("voice_settings_list"),
    ) {
        item(key = "header") { SubScreenHeader(title = str(R.string.voice_title), subtitle = str(R.string.voice_subtitle), onBack = onBack) }

        item(key = "try") { TryVoiceCard() }

        item(key = "recognizer") {
            SettingsCard {
                CardHeading(str(R.string.voice_recognizer))
                if (!XAsrModel.runsHere) {
                    Note(str(R.string.voice_model_not_here))
                    return@SettingsCard
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceEngineChoice.entries.forEach { engine ->
                        Chip(engine.label, selected = settings.engine == engine, modifier = Modifier.testTag("voice_engine_${engine.name}")) {
                            voice.update { it.copy(engine = engine) }
                        }
                    }
                }
                HorizontalDivider(color = Outline)
                if (models != null && model != null) SpeechModelSection(models, model, usedNow = settings.engine == VoiceEngineChoice.XASR)
            }
        }

        if (settings.engine == VoiceEngineChoice.PHONE || model !is SpeechModels.State.Installed) {
            item(key = "phone") { PhoneRecognizerCard(voice) }
        }

        item(key = "vocabulary") { VocabularyCard(voice) }
    }
}

@Composable
private fun TryVoiceCard() {
    var trial by rememberSaveable { mutableStateOf("") }
    SettingsCard {
        CardHeading(str(R.string.voice_try))
        VoiceTextField(
            trial, { trial = it },
            voiceTag = "voice_try_mic",
            placeholder = { Text(str(R.string.voice_try_hint), fontSize = 13.sp) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("voice_try"),
        )
    }
}

@Composable
private fun megabytes(bytes: Long): String = if (bytes < 1_000_000) str(R.string.voice_under_one_mb) else "${bytes / 1_000_000} MB"

/** The X-ASR model: what it is, and downloading, cancelling or deleting it. */
@Composable
private fun ColumnScope.SpeechModelSection(models: SpeechModels, model: SpeechModels.State, usedNow: Boolean) {
    var confirmDelete by remember { mutableStateOf<Long?>(null) }
    val size = models.sizeText
    val status = Modifier.testTag("xasr_status")
    Text(str(R.string.voice_model_title), color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Note(str(R.string.voice_model_about))
    when (model) {
        is SpeechModels.State.Missing -> {
            val part = model.partBytes
            Text(
                if (part > 0) str(R.string.voice_model_missing_part, size, megabytes(part)) else str(R.string.voice_model_missing, size),
                color = OnSurface, fontSize = 12.sp, modifier = status,
            )
            model.error?.let { Text(it, color = ErrorRed, fontSize = 12.sp, modifier = Modifier.testTag("xasr_error")) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = models::download, modifier = Modifier.testTag("xasr_download")) {
                    Text(str(if (part > 0) R.string.voice_model_resume else R.string.voice_model_download), fontWeight = FontWeight.Bold)
                }
                if (part > 0) TextButton(onClick = models::delete, modifier = Modifier.testTag("xasr_discard")) { Text(str(R.string.voice_model_discard)) }
            }
        }
        is SpeechModels.State.Downloading -> {
            LinearProgressIndicator(progress = { if (model.total > 0) model.bytes.toFloat() / model.total else 0f }, modifier = Modifier.fillMaxWidth())
            CancelRow(str(R.string.voice_model_downloading, model.bytes / 1_000_000, model.total / 1_000_000), models::cancel)
        }
        SpeechModels.State.Checking, SpeechModels.State.Unpacking -> {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            CancelRow(str(if (model == SpeechModels.State.Checking) R.string.voice_model_checking else R.string.voice_model_unpacking), models::cancel)
        }
        is SpeechModels.State.Installed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                str(if (usedNow) R.string.voice_model_in_use else R.string.voice_model_not_in_use, megabytes(model.bytes)),
                color = OnSurface, fontSize = 12.sp, modifier = Modifier.weight(1f).then(status),
            )
            TextButton(onClick = { confirmDelete = model.bytes }, modifier = Modifier.testTag("xasr_delete")) { Text(str(R.string.voice_delete), color = ErrorRed) }
        }
        SpeechModels.State.Deleting -> Text(str(R.string.voice_model_deleting), color = OnSurface, fontSize = 12.sp, modifier = status)
    }
    if (usedNow && model !is SpeechModels.State.Installed) Note(str(R.string.voice_model_until_then))
    Text(str(R.string.voice_model_credits), color = Muted.copy(alpha = 0.8f), fontSize = 10.sp)

    confirmDelete?.let { bytes ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(str(R.string.voice_model_delete_title)) },
            text = { Text(str(R.string.voice_model_delete_text, megabytes(bytes), size)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = null; models.delete() }, modifier = Modifier.testTag("xasr_delete_confirm")) {
                    Text(str(R.string.voice_delete), color = ErrorRed)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(str(R.string.voice_keep)) } },
        )
    }
}

@Composable
private fun CancelRow(text: String, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = OnSurface, fontSize = 12.sp, modifier = Modifier.weight(1f).testTag("xasr_status"))
        TextButton(onClick = onCancel, modifier = Modifier.testTag("xasr_cancel")) { Text(str(R.string.voice_cancel)) }
    }
}

/** Language and offline languages of the phone's own recognizer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhoneRecognizerCard(voice: VoiceController) {
    val language = voice.settings.language
    SettingsCard {
        CardHeading(str(R.string.voice_phone_language))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            VoiceLanguage.entries.forEach { choice ->
                Chip(choice.label, selected = language == choice, modifier = Modifier.testTag("voice_lang_${choice.name}")) {
                    voice.update { it.copy(language = choice) }
                }
            }
        }
        Note(language.description)
        HorizontalDivider(color = Outline)
        Text(str(R.string.voice_offline_speech), color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        when (val offline = voice.offlineSpeech) {
            OfflineSpeechUi.Checking -> Note(str(R.string.voice_offline_checking))
            OfflineSpeechUi.NotReported -> Note(str(R.string.voice_offline_not_reported), Modifier.testTag("voice_offline_unknown"))
            is OfflineSpeechUi.Known -> offline.states.forEach { (tag, state) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        str(R.string.voice_offline_state, OfflineSpeech.languageName(tag), state.label),
                        color = OnSurface, fontSize = 13.sp, modifier = Modifier.weight(1f).testTag("voice_offline_$tag"),
                    )
                    if (state == OfflineSpeech.State.AVAILABLE || state == OfflineSpeech.State.UNKNOWN) {
                        TextButton(onClick = { voice.downloadOfflineSpeech(tag) }, enabled = !voice.isDownloadingSpeech, modifier = Modifier.testTag("voice_download_$tag")) {
                            Text(str(R.string.voice_model_download))
                        }
                    }
                }
            }
        }
        voice.speechDownloadNote?.let { Note(it) }
    }
}

/** The words voice input should know, and fixing misheard ones. */
@Composable
private fun VocabularyCard(voice: VoiceController) {
    val settings = voice.settings
    SettingsCard {
        CardHeading(str(R.string.voice_dictionary))
        Note(
            voice.dictionarySize?.let { str(R.string.voice_dictionary_size, it) } ?: str(R.string.voice_dictionary_counting),
            Modifier.testTag("voice_dictionary_size"),
        )
        VocabularyPack.entries.forEach { pack ->
            ToggleRow(pack.label, pack.examples, pack in settings.packs, tag = "voice_pack_${pack.name}") { on ->
                voice.update { it.copy(packs = if (on) it.packs + pack else it.packs - pack) }
            }
        }
        ToggleRow(str(R.string.voice_use_library), str(R.string.voice_use_library_about), settings.useLibrary, tag = "voice_use_library") { on ->
            voice.update { it.copy(useLibrary = on) }
        }
        HorizontalDivider(color = Outline)
        ToggleRow(str(R.string.voice_autocorrect), str(R.string.voice_autocorrect_about), settings.autoCorrect, tag = "voice_autocorrect") { on ->
            voice.update { it.copy(autoCorrect = on) }
        }
        HorizontalDivider(color = Outline)
        var words by rememberSaveable(settings.extraWords) { mutableStateOf(settings.extraWords) }
        OutlinedTextField(
            words, { words = it },
            label = { Text(str(R.string.voice_words)) },
            placeholder = { Text(str(R.string.voice_words_hint)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("voice_words"),
        )
        TextButton(
            onClick = { voice.update { it.copy(extraWords = words.trim()) } },
            enabled = words.trim() != settings.extraWords.trim(),
            modifier = Modifier.testTag("voice_words_save"),
        ) { Text(str(R.string.voice_words_save)) }
    }
}
