package com.tiendakids.studiocam.ui.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.update.ReleaseInfo
import com.tiendakids.studiocam.ui.UpdateUiState

data class TopBarUpdateCallbacks(
    val updateState: UpdateUiState,
    val onInstallUpdate: (ReleaseInfo) -> Unit,
    val onRetryCheck: () -> Unit,
    val onOpenAbout: () -> Unit,
)

@Composable
fun TopBarUpdateAndInfoActions(callbacks: TopBarUpdateCallbacks) {
    when (val st = callbacks.updateState) {
        is UpdateUiState.Available -> {
            TextButton(
                onClick = { callbacks.onInstallUpdate(st.release) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.update_topbar_button),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        is UpdateUiState.Downloading -> {
            Text(
                text = stringResource(R.string.update_topbar_progress, st.progressPercent),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        UpdateUiState.Error -> {
            TextButton(
                onClick = callbacks.onRetryCheck,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.update_btn_retry), color = MaterialTheme.colorScheme.error)
            }
        }
        else -> Unit
    }

    IconButton(
        onClick = callbacks.onOpenAbout,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = stringResource(R.string.about_cd),
        )
    }
}

@Composable
fun StartupUpdateDialog(
    release: ReleaseInfo,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = {
            Text(
                text = stringResource(R.string.update_popup_title, release.versionName),
                fontWeight = FontWeight.Bold,
            )
        },
        text = { Text(stringResource(R.string.update_popup_body), fontSize = 15.sp) },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.update_btn_install), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onLater,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.update_btn_later))
            }
        },
    )
}

@Composable
fun AboutAppDialog(
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (ReleaseInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    val versionLine = stringResource(R.string.about_version_row, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    val packageLine = stringResource(R.string.about_package_row, BuildConfig.APPLICATION_ID)
    val deviceLine = stringResource(R.string.about_device_row, Build.VERSION.SDK_INT, primaryAbi)
    val siteLine = stringResource(R.string.about_site_row, BuildConfig.UPDATE_BASE_URL)
    val copiedMsg = stringResource(R.string.about_copied_toast)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_name), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(versionLine, style = MaterialTheme.typography.bodyMedium)
                Text(packageLine, style = MaterialTheme.typography.bodyMedium)
                Text(deviceLine, style = MaterialTheme.typography.bodyMedium)
                Text(siteLine, style = MaterialTheme.typography.bodyMedium)

                when (updateState) {
                    UpdateUiState.Checking -> Text(
                        text = stringResource(R.string.update_checking),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    UpdateUiState.UpToDate -> Text(
                        text = stringResource(R.string.update_up_to_date),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    is UpdateUiState.Available -> Button(
                        onClick = { onInstallUpdate(updateState.release) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.update_available, updateState.release.versionName))
                    }
                    is UpdateUiState.Downloading -> Text(
                        text = stringResource(R.string.update_downloading, updateState.progressPercent),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    UpdateUiState.Error -> Text(
                        text = stringResource(R.string.update_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                    UpdateUiState.Idle -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val summary = listOf(versionLine, packageLine, deviceLine, siteLine).joinToString("\n")
                            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clip.setPrimaryClip(ClipData.newPlainText("app_info", summary))
                            Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.about_btn_copy), modifier = Modifier.padding(start = 4.dp))
                    }
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.update_btn_check))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.about_btn_close))
            }
        },
    )
}
