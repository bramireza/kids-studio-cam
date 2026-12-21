package com.tiendakids.studiocam.ui.saved

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.FolderCatalogRules
import com.tiendakids.studiocam.domain.model.PhotoFolder
import com.tiendakids.studiocam.ui.components.SeniorActionDialog
import com.tiendakids.studiocam.ui.components.SeniorActionTone
import com.tiendakids.studiocam.ui.components.SeniorDialogAction
import com.tiendakids.studiocam.ui.theme.LocalStudioColors

@Composable
fun FolderNameDialog(
    title: String,
    confirmLabel: String,
    initialValue: String,
    existingFolders: List<PhotoFolder>,
    ignoreFolderId: String? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    var name by remember(initialValue) { mutableStateOf(initialValue) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = studioColors.softInputFill,
        unfocusedContainerColor = studioColors.softInputFill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                TextField(
                    value = name,
                    onValueChange = {
                        name = it.take(FolderCatalogRules.MAX_NAME_LENGTH)
                        errorRes = null
                    },
                    placeholder = { Text(stringResource(R.string.folder_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                val err = errorRes
                if (err != null) {
                    Text(
                        text = stringResource(err),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Button(
                    onClick = {
                        val clean = FolderCatalogRules.sanitizeName(name)
                        when {
                            clean.isEmpty() -> errorRes = R.string.folder_error_empty
                            FolderCatalogRules.isDuplicateName(clean, existingFolders, ignoreFolderId) ->
                                errorRes = R.string.folder_error_duplicate
                            else -> onConfirm(clean)
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.accentCoral,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(
                        text = confirmLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.saved_delete_confirm_no),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun MoveToFolderDialog(
    photoCount: Int,
    folders: List<PhotoFolder>,
    onSelectFolder: (String?) -> Unit,
    onCreateNewAndMove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = if (photoCount == 1) {
        stringResource(R.string.folder_move_single_title)
    } else {
        stringResource(R.string.folder_move_bulk_title, photoCount)
    }

    val actions = buildList {
        add(
            SeniorDialogAction(
                label = stringResource(R.string.folder_unfiled),
                tone = SeniorActionTone.NEUTRAL,
                onClick = { onSelectFolder(null) },
            ),
        )
        folders.forEach { folder ->
            add(
                SeniorDialogAction(
                    label = "📁 ${folder.name}",
                    tone = SeniorActionTone.NEUTRAL,
                    onClick = { onSelectFolder(folder.id) },
                ),
            )
        }
        add(
            SeniorDialogAction(
                label = stringResource(R.string.folder_create_and_move),
                tone = SeniorActionTone.PRIMARY_CORAL,
                onClick = onCreateNewAndMove,
            ),
        )
        add(
            SeniorDialogAction(
                label = stringResource(R.string.saved_delete_confirm_no),
                tone = SeniorActionTone.NEUTRAL,
                onClick = onDismiss,
            ),
        )
    }

    SeniorActionDialog(
        title = title,
        body = stringResource(R.string.folder_move_body),
        actions = actions,
        onDismiss = onDismiss,
    )
}
