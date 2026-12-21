package com.tiendakids.studiocam.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tiendakids.studiocam.ui.theme.LocalStudioColors

object LargeFontPolicy {
    const val COMPACT_ICON_HIDE_THRESHOLD = 1.35f

    fun shouldShowCompactButtonIcon(fontScale: Float): Boolean =
        fontScale < COMPACT_ICON_HIDE_THRESHOLD
}

enum class SeniorActionTone {
    PRIMARY_GREEN,
    PRIMARY_CORAL,
    NEUTRAL,
    DESTRUCTIVE,
}

data class SeniorDialogAction(
    val label: String,
    val tone: SeniorActionTone,
    val onClick: () -> Unit,
)

/**
 * Full-width, vertically scrollable dialog with stacked pill buttons so
 * 150-200% Android system font sizes never clip or squeeze action labels.
 */
@Composable
fun SeniorActionDialog(
    title: String,
    body: String? = null,
    actions: List<SeniorDialogAction>,
    onDismiss: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val studioColors = LocalStudioColors.current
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

                if (!body.isNullOrBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                extraContent?.invoke(this)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    actions.forEach { action ->
                        val (bg, fg) = when (action.tone) {
                            SeniorActionTone.PRIMARY_GREEN -> studioColors.whatsappGreen to Color.White
                            SeniorActionTone.PRIMARY_CORAL -> studioColors.accentCoral to Color.White
                            SeniorActionTone.NEUTRAL -> studioColors.softInputFill to MaterialTheme.colorScheme.onSurface
                            SeniorActionTone.DESTRUCTIVE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        }
                        Button(
                            onClick = action.onClick,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = bg,
                                contentColor = fg,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
