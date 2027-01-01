package com.swordfish.lemuroid.app.mobile.feature.library

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.mobile.feature.look.LookPanel
import com.swordfish.lemuroid.app.shared.backup.SaveBackup
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@Composable
fun LookDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.look_title)) },
        text = { LookPanel(ConsoleKind.entries, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
fun BackupDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var lastBackup by remember { mutableStateOf(SaveBackup.lastBackupAt(context)) }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busy = true
            scope.launch {
                message =
                    try {
                        val count = SaveBackup.restore(context, uri)
                        context.getString(
                            if (count > 0) R.string.backup_restored else R.string.backup_restore_empty,
                            count,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.e(e, "Could not restore saves")
                        context.getString(R.string.backup_restore_failed)
                    }
                busy = false
            }
        }

    var copy by remember { mutableStateOf(SaveBackup.copy(context)) }
    val copyPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busy = true
            scope.launch {
                SaveBackup.setCopyTarget(context, uri)
                SaveBackup.run(context, force = true)
                lastBackup = SaveBackup.lastBackupAt(context)
                copy = SaveBackup.copy(context)
                busy = false
            }
        }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.backup_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.backup_description))
                Text(
                    if (lastBackup == 0L) {
                        stringResource(R.string.backup_never)
                    } else {
                        stringResource(
                            R.string.backup_last,
                            DateUtils.getRelativeTimeSpanString(
                                lastBackup,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            ),
                        )
                    },
                )
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val before = lastBackup
                            val success = SaveBackup.run(context, force = true)
                            lastBackup = SaveBackup.lastBackupAt(context)
                            copy = SaveBackup.copy(context)
                            message =
                                context.getString(
                                    when {
                                        !success -> R.string.backup_failed
                                        lastBackup == before -> R.string.backup_nothing
                                        else -> R.string.backup_done
                                    },
                                )
                            busy = false
                        }
                    },
                ) { Text(stringResource(R.string.backup_now)) }
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream")) },
                ) { Text(stringResource(R.string.backup_restore)) }
                message?.let { Text(it) }
                HorizontalDivider()
                Text(stringResource(R.string.backup_copy_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    copy.let {
                        when {
                            it == null -> stringResource(R.string.backup_copy_description)
                            it.failed -> stringResource(R.string.backup_copy_failed)
                            it.lastAt == 0L -> stringResource(R.string.backup_copy_waiting)
                            else ->
                                stringResource(
                                    R.string.backup_copy_last,
                                    DateUtils.getRelativeTimeSpanString(
                                        it.lastAt,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS,
                                    ),
                                )
                        }
                    },
                )
                FilledTonalButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    onClick = { copyPicker.launch(SaveBackup.COPY_NAME) },
                ) {
                    Text(stringResource(if (copy == null) R.string.backup_copy_choose else R.string.backup_copy_change))
                }
                if (copy != null) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            SaveBackup.setCopyTarget(context, null)
                            copy = null
                        },
                    ) { Text(stringResource(R.string.backup_copy_stop)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.close)) }
        },
    )
}

/** For the games the tables do not know, like translations and hacks. Left empty, the table decides again. */
@Composable
fun YearDialog(
    game: Game,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    LaunchedEffect(game.id) {
        val typed = ReleaseDates.typedYears(context).first()
        text = withContext(Dispatchers.Default) { ReleaseDates.find(context, game, typed)?.let { it / 100 } }?.toString().orEmpty()
    }
    val year = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_year)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { value -> text = value.filter(Char::isDigit).take(4) },
                singleLine = true,
                label = { Text(game.titleWithoutTags) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(
                enabled = text.isEmpty() || year in 1980..2100,
                onClick = {
                    ReleaseDates.setYear(context, game, year)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
