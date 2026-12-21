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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.StoreConfigError
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.ui.StudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSettingsScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
) {
    val savedConfig by viewModel.storeConfig.collectAsState()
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
                title = { Text("Marca de la tienda") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
                label = { Text("Nombre de la tienda") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.storeSubtitle,
                onValueChange = { draft = draft.copy(storeSubtitle = it) },
                label = { Text("Subtítulo (ej. KIDS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = draft.defaultBadge,
                onValueChange = { draft = draft.copy(defaultBadge = it) },
                label = { Text("Etiqueta por defecto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { logoPicker.launch(arrayOf("image/*")) }) {
                    Text(if (draft.logoUri == null) "Cargar logo PNG" else "Cambiar logo")
                }
                if (draft.logoUri != null) {
                    OutlinedButton(onClick = { draft = draft.copy(logoUri = null) }) {
                        Text("Quitar logo")
                    }
                }
            }

            Text("Estilo predeterminado", style = MaterialTheme.typography.titleSmall)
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

            Text("Formato predeterminado", style = MaterialTheme.typography.titleSmall)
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
                                errorText = formatValidationErrors(result.errors)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Guardar configuración")
            }
        }
    }
}

private fun formatValidationErrors(errors: List<StoreConfigError>): String {
    val messages = errors.map { error ->
        when (error) {
            StoreConfigError.BLANK_STORE_NAME -> "El nombre de la tienda no puede estar vacío."
            StoreConfigError.STORE_NAME_TOO_LONG -> "El nombre es demasiado largo."
            StoreConfigError.SUBTITLE_TOO_LONG -> "El subtítulo es demasiado largo."
            StoreConfigError.BADGE_TOO_LONG -> "La etiqueta es demasiado larga."
        }
    }
    return messages.joinToString(" ")
}
