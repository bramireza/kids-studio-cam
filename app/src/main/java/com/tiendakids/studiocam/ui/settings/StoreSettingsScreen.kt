package com.tiendakids.studiocam.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.StoreConfigError
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.domain.update.ReleaseInfo
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.UpdateUiState
import com.tiendakids.studiocam.ui.about.TopBarUpdateAndInfoActions
import com.tiendakids.studiocam.ui.about.TopBarUpdateCallbacks
import com.tiendakids.studiocam.ui.theme.LocalStudioColors

data class SettingsCallbacks(
    val onBack: () -> Unit,
    val onOpenAbout: () -> Unit,
)

@Composable
fun StoreSettingsScreen(
    viewModel: StudioViewModel,
    callbacks: SettingsCallbacks,
) {
    val savedConfig by viewModel.storeConfig.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current

    var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        draft = draft.copy(logoUri = uri.toString())
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = studioColors.softInputFill,
        unfocusedContainerColor = studioColors.softInputFill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopBarUpdateAndInfoActions(
                    callbacks = TopBarUpdateCallbacks(
                        updateState = updateState,
                        onInstallUpdate = { release ->
                            viewModel.downloadAndInstallUpdate(release) { intent ->
                                context.startActivity(intent)
                            }
                        },
                        onRetryCheck = { viewModel.checkForUpdates(isStartup = false) },
                        onOpenAbout = callbacks.onOpenAbout,
                    ),
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextField(
                    value = draft.storeName,
                    onValueChange = { draft = draft.copy(storeName = it) },
                    label = { Text(stringResource(R.string.settings_store_name)) },
                    placeholder = { Text(stringResource(R.string.settings_store_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                TextField(
                    value = draft.storeSubtitle,
                    onValueChange = { draft = draft.copy(storeSubtitle = it) },
                    label = { Text(stringResource(R.string.settings_store_subtitle)) },
                    placeholder = { Text(stringResource(R.string.settings_store_subtitle_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                TextField(
                    value = draft.defaultBadge,
                    onValueChange = { draft = draft.copy(defaultBadge = it) },
                    label = { Text(stringResource(R.string.settings_default_badge)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { logoPicker.launch(arrayOf("image/*")) },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.softInputFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (draft.logoUri == null) R.string.settings_logo_add else R.string.settings_logo_change,
                            ),
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (draft.logoUri != null) {
                        Button(
                            onClick = { draft = draft.copy(logoUri = null) },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_logo_remove),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.settings_default_style),
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PresetCatalog.all().forEach { preset ->
                        SettingsPill(
                            label = preset.displayName,
                            selected = draft.defaultPreset == preset.id,
                            onClick = { draft = draft.copy(defaultPreset = preset.id) },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.settings_default_format),
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AspectRatioFormat.entries.forEach { format ->
                        SettingsPill(
                            label = format.label,
                            selected = draft.defaultFormat == format,
                            onClick = { draft = draft.copy(defaultFormat = format) },
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                Button(
                    onClick = {
                        viewModel.saveStoreConfig(draft) { result ->
                            when (result) {
                                ValidationResult.Valid -> {
                                    errorText = null
                                    callbacks.onBack()
                                }
                                is ValidationResult.Invalid -> {
                                    errorText = formatValidationErrors(context, result.errors)
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.accentCoral,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.settings_save), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        AppUpdateCard(
            updateState = updateState,
            onCheck = { viewModel.checkForUpdates(isStartup = false) },
            onInstall = { release ->
                viewModel.downloadAndInstallUpdate(release) { installIntent ->
                    context.startActivity(installIntent)
                }
            },
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        color = if (selected) studioColors.actionPrimary else studioColors.softInputFill,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = label,
                color = if (selected) studioColors.onActionPrimary else MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AppUpdateCard(
    updateState: UpdateUiState,
    onCheck: () -> Unit,
    onInstall: (ReleaseInfo) -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.update_section_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (updateState) {
                UpdateUiState.Idle -> Button(
                    onClick = onCheck,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_btn_check),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                UpdateUiState.Checking -> Text(
                    text = stringResource(R.string.update_checking),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                UpdateUiState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date),
                        color = studioColors.whatsappGreen,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                        onClick = onCheck,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.softInputFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_btn_check),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                is UpdateUiState.Available -> {
                    Text(
                        text = stringResource(R.string.update_available, updateState.release.versionName),
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = { onInstall(updateState.release) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.accentCoral,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_btn_install),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                is UpdateUiState.Downloading -> Text(
                    text = stringResource(R.string.update_downloading, updateState.progressPercent),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                UpdateUiState.Error -> {
                    Text(
                        text = stringResource(R.string.update_error),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Button(
                        onClick = onCheck,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.softInputFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_btn_retry),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private fun formatValidationErrors(
    context: android.content.Context,
    errors: List<StoreConfigError>,
): String = errors.joinToString(" ") { error ->
    when (error) {
        StoreConfigError.BLANK_STORE_NAME -> context.getString(R.string.settings_error_blank_name)
        StoreConfigError.STORE_NAME_TOO_LONG -> context.getString(R.string.settings_error_name_long)
        StoreConfigError.SUBTITLE_TOO_LONG -> context.getString(R.string.settings_error_subtitle_long)
        StoreConfigError.BADGE_TOO_LONG -> context.getString(R.string.settings_error_badge_long)
    }
}
