package app.gamenative.ui.component.dialog

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.gamenative.R
import app.gamenative.ai.CustomAiReportHelper
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.util.SnackbarManager
import kotlinx.coroutines.launch

@Composable
fun CustomAiReportResultDialog(
    visible: Boolean,
    title: String,
    initialReply: String,
    contextPrompt: String,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var transcript by remember(initialReply, contextPrompt) { mutableStateOf(initialReply) }
    var followUp by remember(initialReply, contextPrompt) { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(scrollState),
            ) {
                SelectionContainer {
                    Text(
                        text = transcript,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                errorText?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (isSending) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PluviaTheme.progressColor,
                        )
                        Text(
                            text = stringResource(R.string.settings_custom_ai_loading),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = followUp,
                    onValueChange = { followUp = it },
                    enabled = !isSending,
                    label = { Text(text = stringResource(R.string.settings_custom_ai_prompt_hint)) },
                    minLines = 1,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = !isSending && followUp.isNotBlank(),
                    onClick = {
                        val question = followUp.trim()
                        followUp = ""
                        isSending = true
                        errorText = null
                        val combined = buildString {
                            appendLine(contextPrompt)
                            appendLine()
                            appendLine("=== Previous assistant reply ===")
                            appendLine(transcript.takeLast(6_000))
                            appendLine()
                            appendLine("=== Follow-up question ===")
                            appendLine(question)
                        }
                        scope.launch {
                            val result = CustomAiReportHelper.analyzeReport(combined)
                            isSending = false
                            result
                                .onSuccess { reply ->
                                    transcript = "$transcript\n\n---\n\n**You:** $question\n\n$reply"
                                }
                                .onFailure { err ->
                                    errorText = err.message ?: err.javaClass.simpleName
                                }
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.settings_custom_ai_send))
                }
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("GameNative AI Analysis", transcript))
                        SnackbarManager.show(context.getString(R.string.settings_custom_ai_copied))
                    },
                ) {
                    Text(text = stringResource(R.string.settings_custom_ai_copy))
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSending, onClick = onDismiss) {
                Text(text = stringResource(R.string.close))
            }
        },
    )
}
