package app.gamenative.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ai.CustomAiClient
import app.gamenative.ai.CustomAiProvider
import app.gamenative.ui.component.settings.SettingsListDropdown
import app.gamenative.ui.component.settings.SettingsMenuLink
import app.gamenative.ui.component.settings.SettingsSwitch
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.theme.settingsTileColorsAlt
import app.gamenative.ui.util.SnackbarManager
import com.alorma.compose.settings.ui.SettingsGroup
import kotlinx.coroutines.launch

@Composable
fun SettingsGroupCustomAi() {
    val providers = remember { CustomAiProvider.entries }
    val providerLabels = remember(providers) { providers.map { it.displayName } }
    val scope = rememberCoroutineScope()

    var enabled by rememberSaveable { mutableStateOf(PrefManager.customAiEnabled) }
    var selectedProviderIndex by rememberSaveable {
        mutableIntStateOf(
            providers.indexOf(CustomAiProvider.fromId(PrefManager.customAiProvider)).coerceAtLeast(0),
        )
    }
    val selectedProvider = providers[selectedProviderIndex]

    var apiKey by remember(selectedProvider) {
        mutableStateOf(PrefManager.getCustomAiApiKey(selectedProvider.id))
    }
    var modelName by remember(selectedProvider) {
        mutableStateOf(
            PrefManager.getCustomAiModel(selectedProvider.id).ifBlank { selectedProvider.defaultModel },
        )
    }

    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showAskDialog by remember { mutableStateOf(false) }

    val configuredLabel = stringResource(R.string.settings_custom_ai_key_configured)
    val notConfiguredLabel = stringResource(R.string.settings_custom_ai_key_not_configured)
    val keySavedMsg = stringResource(R.string.settings_custom_ai_key_saved, selectedProvider.displayName)
    val missingKeyMsg = stringResource(R.string.settings_custom_ai_missing_key, selectedProvider.displayName)

    SettingsGroup(modifier = Modifier.background(Color.Transparent)) {
        SettingsSwitch(
            colors = settingsTileColorsAlt(),
            title = { Text(text = stringResource(R.string.settings_custom_ai_enable_title)) },
            subtitle = { Text(text = stringResource(R.string.settings_custom_ai_enable_subtitle)) },
            state = enabled,
            onCheckedChange = {
                enabled = it
                PrefManager.customAiEnabled = it
            },
        )

        if (enabled) {
            SettingsListDropdown(
                title = { Text(text = stringResource(R.string.settings_custom_ai_provider_title)) },
                items = providerLabels,
                value = selectedProviderIndex,
                onItemSelected = { index ->
                    selectedProviderIndex = index
                    PrefManager.customAiProvider = providers[index].id
                },
                colors = settingsTileColorsAlt(),
            )

            SettingsMenuLink(
                colors = settingsTileColorsAlt(),
                title = { Text(text = stringResource(R.string.settings_custom_ai_api_key_title)) },
                subtitle = {
                    val keyPreview = if (apiKey.isBlank()) {
                        notConfiguredLabel
                    } else {
                        "$configuredLabel (${selectedProvider.displayName})"
                    }
                    Text(text = keyPreview)
                },
                onClick = { showApiKeyDialog = true },
            )

            SettingsMenuLink(
                colors = settingsTileColorsAlt(),
                title = { Text(text = stringResource(R.string.settings_custom_ai_model_title)) },
                subtitle = { Text(text = modelName.ifBlank { selectedProvider.defaultModel }) },
                onClick = { showModelDialog = true },
            )

            SettingsMenuLink(
                colors = settingsTileColorsAlt(),
                title = { Text(text = stringResource(R.string.settings_custom_ai_ask_title)) },
                subtitle = {
                    Text(
                        text = stringResource(
                            R.string.settings_custom_ai_ask_subtitle,
                            selectedProvider.displayName,
                        ),
                    )
                },
                onClick = {
                    if (apiKey.isBlank()) {
                        SnackbarManager.show(missingKeyMsg)
                        showApiKeyDialog = true
                    } else {
                        showAskDialog = true
                    }
                },
            )
        }
    }

    if (showApiKeyDialog) {
        var draftKey by remember(selectedProvider) { mutableStateOf(apiKey) }
        var keyVisible by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            title = {
                Text(
                    text = stringResource(
                        R.string.settings_custom_ai_api_key_dialog_title,
                        selectedProvider.displayName,
                    ),
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = draftKey,
                        onValueChange = { draftKey = it },
                        singleLine = true,
                        label = { Text(text = stringResource(R.string.settings_custom_ai_api_key_title)) },
                        placeholder = { Text(text = selectedProvider.keyHint) },
                        visualTransformation = if (keyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) {
                                        Icons.Default.VisibilityOff
                                    } else {
                                        Icons.Default.Visibility
                                    },
                                    contentDescription = null,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_custom_ai_key_local_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = draftKey.trim()
                        apiKey = trimmed
                        PrefManager.setCustomAiApiKey(selectedProvider.id, trimmed)
                        showApiKeyDialog = false
                        SnackbarManager.show(keySavedMsg)
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showApiKeyDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showModelDialog) {
        var draftModel by remember(selectedProvider) {
            mutableStateOf(modelName.ifBlank { selectedProvider.defaultModel })
        }

        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            title = {
                Text(
                    text = stringResource(
                        R.string.settings_custom_ai_model_dialog_title,
                        selectedProvider.displayName,
                    ),
                )
            },
            text = {
                OutlinedTextField(
                    value = draftModel,
                    onValueChange = { draftModel = it },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.settings_custom_ai_model_title)) },
                    placeholder = { Text(text = selectedProvider.defaultModel) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val resolved = draftModel.trim().ifEmpty { selectedProvider.defaultModel }
                        modelName = resolved
                        PrefManager.setCustomAiModel(selectedProvider.id, resolved)
                        showModelDialog = false
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showModelDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAskDialog) {
        var prompt by remember { mutableStateOf("") }
        var isLoading by remember { mutableStateOf(false) }
        var replyText by remember { mutableStateOf<String?>(null) }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isLoading) showAskDialog = false },
            title = { Text(text = "${selectedProvider.displayName} · ${modelName.ifBlank { selectedProvider.defaultModel }}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        enabled = !isLoading,
                        label = { Text(text = stringResource(R.string.settings_custom_ai_prompt_hint)) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isLoading) {
                        Spacer(modifier = Modifier.height(12.dp))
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
                    errorText?.let { err ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    replyText?.let { reply ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = reply,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.heightIn(max = 260.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isLoading && prompt.isNotBlank(),
                    onClick = {
                        isLoading = true
                        errorText = null
                        replyText = null
                        scope.launch {
                            val result = CustomAiClient.sendPrompt(
                                provider = selectedProvider,
                                apiKey = apiKey,
                                model = modelName,
                                userPrompt = prompt,
                            )
                            isLoading = false
                            result
                                .onSuccess { replyText = it }
                                .onFailure { errorText = it.message ?: it.javaClass.simpleName }
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.settings_custom_ai_send))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isLoading,
                    onClick = { showAskDialog = false },
                ) {
                    Text(text = stringResource(R.string.close))
                }
            },
        )
    }
}
