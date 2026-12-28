package com.lifttracker.app.ui

import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifttracker.app.backup.AutoBackupFrequency
import com.lifttracker.app.backup.BackupKind
import com.lifttracker.app.backup.WebDavConfig
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import java.util.Locale

@Composable
private fun BackupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardBg),
        border = BorderStroke(1.dp, Outline),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

private fun sizeLabel(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

/** Settings → Backup & Restore: the WebDAV folder, uploading to it and restoring from it. */
@Composable
internal fun WebDavBackupCard(viewModel: LiftTrackerViewModel) {
    val state = viewModel.remoteBackup
    val ready = !viewModel.backupBusy
    var editing by remember { mutableStateOf(false) }
    var url by remember(state.webDavUrl) { mutableStateOf(state.webDavUrl) }
    var user by remember(state.webDavUser) { mutableStateOf(state.webDavUser) }
    var password by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf<BackupKind?>(null) }
    val plainText = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)

    BackupCard {
        if (!state.hasWebDav || editing) {
            Text(
                str(R.string.keep_backups_on_your_own_cloud_or_nas_nextcl),
                color = Muted, fontSize = 12.sp,
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(str(R.string.webdav_address)) },
                placeholder = { Text("https://cloud.example.com/remote.php/dav/files/me") },
                singleLine = true,
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = user,
                onValueChange = { user = it },
                label = { Text(str(R.string.user_name)) },
                singleLine = true,
                keyboardOptions = plainText,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(str(R.string.password_or_app_password)) },
                placeholder = { if (state.hasWebDavPassword) Text(str(R.string.saved_leave_empty_to_keep_it)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = plainText.copy(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            if (url.trim().startsWith("http://")) {
                Text(str(R.string.http_sends_your_password_and_backups_unencry), color = ErrorRed, fontSize = 11.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        viewModel.saveWebDav(url, user, password)
                        password = ""
                        editing = false
                    },
                    enabled = ready && url.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) { Text(str(R.string.save_connect), fontWeight = FontWeight.Bold) }
                if (editing) OutlinedButton(onClick = { editing = false; password = "" }, modifier = Modifier.weight(1f)) { Text(str(R.string.cancel)) }
            }
            Text(str(R.string.the_password_is_encrypted_with_the_android_k), color = Muted, fontSize = 11.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(WebDavConfig(state.webDavUrl, "", "").folderUrl, color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(if (state.webDavUser.isBlank()) str(R.string.no_user_name) else str(R.string.signed_in_as, state.webDavUser), color = Muted, fontSize = 11.sp)
                }
                Chip(str(R.string.edit_2)) { editing = true }
            }
            HorizontalDivider(color = CardHigh)
            Text(str(R.string.back_up_to_webdav_now), color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { asking = BackupKind.DATA }, enabled = ready, modifier = Modifier.weight(1f)) {
                    Text(str(R.string.workouts_data), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { asking = BackupKind.CONFIG }, enabled = ready, modifier = Modifier.weight(1f)) {
                    Text(str(R.string.settings_keys), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = CardHigh)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(str(R.string.restore_from_webdav), color = OnSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Chip(if (viewModel.webDavFiles == null) str(R.string.show_backups) else str(R.string.refresh_2), enabled = ready) { viewModel.loadWebDavFiles() }
            }
            viewModel.webDavFiles?.let { files ->
                if (files.isEmpty()) Text(str(R.string.no_lift_tracker_backups_in_this_folder_yet), color = Muted, fontSize = 12.sp)
                files.take(30).forEach { f ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = ready) { viewModel.restoreFromWebDav(f.name) }
                            .padding(vertical = 4.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, color = OnSurface, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(
                                    if (f.name.contains("-config-")) str(R.string.settings) else str(R.string.data),
                                    if (f.name.contains("-auto-")) str(R.string.automatic) else str(R.string.manual),
                                    sizeLabel(f.sizeBytes),
                                ).filter { it.isNotEmpty() }.joinToString(" · "),
                                color = Muted, fontSize = 11.sp,
                            )
                        }
                        Text(str(R.string.restore), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (files.size > 30) Text(str(R.string.showing_the_newest_30_of, files.size), color = Muted, fontSize = 11.sp)
            }
            TextButton(
                onClick = {
                    viewModel.requestConfirmation(
                        title = str(R.string.remove_webdav_folder),
                        message = str(R.string.the_address_and_password_are_removed_from_th),
                        confirmLabel = str(R.string.remove),
                    ) { viewModel.removeWebDav() }
                },
            ) { Text(str(R.string.remove_webdav_folder_2), color = ErrorRed, fontSize = 12.sp) }
        }
    }

    asking?.let { kind ->
        BackupPasswordDialog(
            title = str(R.string.upload, kind.phrase),
            message = if (kind == BackupKind.CONFIG) {
                str(R.string.this_backup_holds_your_api_keys_so_it_is_enc)
            } else {
                str(R.string.add_a_password_to_encrypt_the_file_before_it)
            },
            passwordRequired = kind == BackupKind.CONFIG,
            confirmTwice = true,
            confirmLabel = str(R.string.upload_2),
            onDismiss = { asking = null },
            onConfirm = { pw ->
                asking = null
                viewModel.backupToWebDav(kind, pw)
            },
        )
    }
}

/** Settings → Backup & Restore: the schedule, destinations and password of the automatic backup. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AutoBackupCard(viewModel: LiftTrackerViewModel) {
    val state = viewModel.remoteBackup
    val ready = !viewModel.backupBusy
    var askingPassword by remember { mutableStateOf(false) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setAutoBackupFolder(uri)
    }

    BackupCard {
        Text(str(R.string.how_often), color = Muted, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AutoBackupFrequency.entries.forEach { f ->
                Chip(f.label, selected = state.frequency == f) { viewModel.updateAutoBackup(frequency = f) }
            }
        }
        Text(
            text = when {
                state.frequency == AutoBackupFrequency.OFF -> str(R.string.automatic_backups_are_off)
                !state.hasDestination -> str(R.string.choose_at_least_one_destination_below_nothin)
                else -> str(R.string.runs_in_the_background_about_also_when_the_a, if (state.frequency == AutoBackupFrequency.DAILY) str(R.string.once_a_day) else str(R.string.once_a_week)) +
                    (if (state.autoToWebDav && state.hasWebDav) str(R.string.or_the_phone_is_offline) else ".")
            },
            color = if (state.frequency != AutoBackupFrequency.OFF && !state.hasDestination) ErrorRed else Muted,
            fontSize = 12.sp,
        )

        HorizontalDivider(color = CardHigh)
        Text(str(R.string.where_to), color = Muted, fontSize = 12.sp)
        SettingToggleRow(
            title = str(R.string.webdav_folder),
            subtitle = if (state.hasWebDav) WebDavConfig(state.webDavUrl, "", "").folderUrl else str(R.string.set_up_the_webdav_folder_above_first),
            checked = state.autoToWebDav && state.hasWebDav,
            onCheckedChange = { if (state.hasWebDav) viewModel.updateAutoBackup(toWebDav = it) },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(str(R.string.folder_on_this_phone), color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(state.autoFolderName ?: str(R.string.not_chosen_pick_one_that_a_sync_app_or_the_c), color = Muted, fontSize = 12.sp)
            }
            if (state.autoFolderUri != null) Chip(str(R.string.stop)) { viewModel.setAutoBackupFolder(null) }
            Chip(if (state.autoFolderUri == null) str(R.string.choose_3) else str(R.string.change)) { pickFolder.launch(null) }
        }

        HorizontalDivider(color = CardHigh)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(str(R.string.backup_password), color = OnSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (state.hasAutoPassword) {
                        str(R.string.set_workouts_data_and_settings_api_keys_are)
                    } else {
                        str(R.string.not_set_only_workouts_data_are_backed_up_as)
                    },
                    color = Muted, fontSize = 12.sp,
                )
            }
            if (state.hasAutoPassword) Chip(str(R.string.remove)) { viewModel.setAutoBackupPassword(null) }
            Chip(if (state.hasAutoPassword) str(R.string.change) else str(R.string.set_5)) { askingPassword = true }
        }

        HorizontalDivider(color = CardHigh)
        Text(str(R.string.keep_the_newest), color = Muted, fontSize = 12.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(3, 7, 14, 30).forEach { n ->
                Chip("$n", selected = state.keepCount == n) { viewModel.updateAutoBackup(keepCount = n) }
            }
        }
        Text(str(R.string.older_automatic_backups_are_deleted_from_eac), color = Muted, fontSize = 11.sp)

        HorizontalDivider(color = CardHigh)
        state.lastRunLabel?.let {
            Text(str(R.string.last_run, it), color = if (state.lastRunOk) Muted else ErrorRed, fontSize = 12.sp)
        }
        Button(onClick = { viewModel.runAutoBackupNow() }, enabled = ready && state.hasDestination, modifier = Modifier.fillMaxWidth()) {
            Text(str(R.string.back_up_now), fontWeight = FontWeight.Bold)
        }
    }

    if (askingPassword) {
        BackupPasswordDialog(
            title = str(R.string.password_for_automatic_backups),
            message = str(R.string.automatic_backups_are_encrypted_with_this_pa),
            passwordRequired = true,
            confirmTwice = true,
            confirmLabel = str(R.string.save_2),
            onDismiss = { askingPassword = false },
            onConfirm = { pw ->
                askingPassword = false
                pw?.let { viewModel.setAutoBackupPassword(it) }
            },
        )
    }
}
