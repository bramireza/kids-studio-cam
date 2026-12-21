package com.tiendakids.studiocam.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.StoreConfigError
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.UpdateUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSettingsScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
) {
    val savedConfig by viewModel.storeConfig.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = draft.storeName,
                onValueChange = { draft = draft.copy(storeName = it) },
                label = { Text(stringResource(R.string.settings_store_name)) },
                placeholder = { Text(stringResource(R.string.settings_store_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.storeSubtitle,
                onValueChange = { draft = draft.copy(storeSubtitle = it) },
                label = { Text(stringResource(R.string.settings_store_subtitle)) },
                placeholder = { Text(stringResource(R.string.settings_store_subtitle_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.defaultBadge,
                onValueChange = { draft = draft.copy(defaultBadge = it) },
                label = { Text(stringResource(R.string.settings_default_badge)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { logoPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.height(50.dp),
                ) {
                    Text(
                        stringResource(
                            if (draft.logoUri == null) R.string.settings_logo_add else R.string.settings_logo_change,
                        ),
                    )
                }
                if (draft.logoUri != null) {
                    OutlinedButton(
                        onClick = { draft = draft.copy(logoUri = null) },
                        modifier = Modifier.height(50.dp),
                    ) {
                        Text(stringResource(R.string.settings_logo_remove))
                    }
                }
            }

            Text(
                text = stringResource(R.string.settings_default_style),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetCatalog.all().forEach { preset ->
                    FilterChip(
                        selected = draft.defaultPreset == preset.id,
                        onClick = { draft = draft.copy(defaultPreset = preset.id) },
                        label = { Text(preset.displayName) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.settings_default_format),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AspectRatioFormat.entries.forEach { format ->
                    FilterChip(
                        selected = draft.defaultFormat == format,
                        onClick = { draft = draft.copy(defaultFormat = format) },
                        label = { Text(format.label) },
                    )
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Button(
                onClick = {
                    viewModel.saveStoreConfig(draft) { result ->
                        when (result) {
                            ValidationResult.Valid -> {
                                errorText = null
                                onBack()
                            }
                            is ValidationResult.Invalid -> {
                                errorText = formatValidationErrors(context, result.errors)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(stringResource(R.string.settings_save), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            AppUpdateCard(
                updateState = updateState,
                onCheck = { viewModel.checkForUpdates() },
                onInstall = { release ->
                    viewModel.downloadAndInstallUpdate(release) { installIntent ->
                        context.startActivity(installIntent)
                    }
                },
            )
        }
    }
}

@Composable
private fun AppUpdateCard(
    updateState: UpdateUiState,
    onCheck: () -> Unit,
    onInstall: (com.tiendakids.studiocam.domain.update.ReleaseInfo) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.update_section_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
            )
            when (updateState) {
                UpdateUiState.Idle -> OutlinedButton(onClick = onCheck, modifier = Modifier.height(50.dp)) {
                    Text(stringResource(R.string.update_btn_check))
                }
                UpdateUiState.Checking -> Text(stringResource(R.string.update_checking))
                UpdateUiState.UpToDate -> {
                    Text(stringResource(R.string.update_up_to_date))
                    OutlinedButton(onClick = onCheck, modifier = Modifier.height(50.dp)) {
                        Text(stringResource(R.string.update_btn_check))
                    }
                }
                is UpdateUiState.Available -> {
                    Text(
                        text = stringResource(R.string.update_available, updateState.release.versionName),
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = { onInstall(updateState.release) },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text(stringResource(R.string.update_btn_install), fontSize = 16.sp)
                    }
                }
                UpdateUiState.Downloading -> Text(stringResource(R.string.update_downloading))
                UpdateUiState.Error -> {
                    Text(
                        text = stringResource(R.string.update_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                    OutlinedButton(onClick = onCheck, modifier = Modifier.height(50.dp)) {
                        Text(stringResource(R.string.update_btn_check))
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
