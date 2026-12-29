@file:OptIn(ExperimentalLayoutApi::class)

package dev.felov.aiyou.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.ApiProfile
import dev.felov.aiyou.domain.util.EndpointUrl
import java.util.UUID

@Composable
internal fun ApiProfilesSection(
    profiles: List<ApiProfile>,
    activeProfileId: String?,
    autoSwitchOnLimit: Boolean,
    onSelectProfile: (String) -> Unit,
    onSaveProfile: (ApiProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onAutoSwitchChange: (Boolean) -> Unit,
) {
    var editingProfile by remember { mutableStateOf<ApiProfile?>(null) }
    var addingProfile by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<ApiProfile?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (profiles.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.no_api_profiles),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.no_api_profiles_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            profiles.forEach { profile ->
                ProfileCard(
                    profile = profile,
                    selected = profile.id == activeProfileId,
                    onSelect = { onSelectProfile(profile.id) },
                    onEdit = { editingProfile = profile },
                    onDelete = { deletingProfile = profile },
                )
            }
        }

        FilledTonalButton(
            onClick = { addingProfile = true },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_api))
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 2.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.auto_switch_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.auto_switch_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Checkbox(
                checked = autoSwitchOnLimit,
                onCheckedChange = onAutoSwitchChange,
            )
        }
    }

    if (addingProfile || editingProfile != null) {
        ProfileEditorDialog(
            initial = editingProfile,
            onDismiss = {
                addingProfile = false
                editingProfile = null
            },
            onSave = { profile ->
                onSaveProfile(profile)
                addingProfile = false
                editingProfile = null
            },
        )
    }

    deletingProfile?.let { profile ->
        DeleteProfileDialog(
            profile = profile,
            onDismiss = { deletingProfile = null },
            onConfirm = {
                onDeleteProfile(profile.id)
                deletingProfile = null
            },
        )
    }
}

@Composable
private fun ProfileCard(
    profile: ApiProfile,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val keyStatus = if (profile.apiKey.isBlank()) {
        stringResource(R.string.profile_no_key)
    } else {
        "${stringResource(R.string.profile_api_key_label)} ••••"
    }
    val displayName = profile.name.ifBlank { profile.baseUrl }

    Surface(
        shape = shape,
        color = colors.surfaceContainerLowest,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.35f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 2.dp, top = 6.dp, bottom = 2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = selected,
                    onClick = onSelect,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (profile.baseUrl.isNotBlank()) {
                        Text(
                            text = profile.baseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (profile.model.isNotBlank()) {
                        Text(
                            text = "${profile.model} · $keyStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit_profile),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_profile),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    initial: ApiProfile?,
    onDismiss: () -> Unit,
    onSave: (ApiProfile) -> Unit,
) {
    val profileId = remember(initial?.id) { initial?.id ?: UUID.randomUUID().toString() }
    var name by rememberSaveable(profileId) { mutableStateOf(initial?.name.orEmpty()) }
    var baseUrl by rememberSaveable(profileId) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var model by rememberSaveable(profileId) { mutableStateOf(initial?.model.orEmpty()) }
    var apiKey by rememberSaveable(profileId) { mutableStateOf(initial?.apiKey.orEmpty()) }
    var keyVisible by rememberSaveable(profileId) { mutableStateOf(false) }
    var attemptedSave by rememberSaveable(profileId) { mutableStateOf(false) }

    val nameError = name.isBlank()
    val baseUrlError = !EndpointUrl.isValidHttpUrl(baseUrl.trim())
    val modelError = model.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initial == null) {
                        R.string.profile_editor_add_title
                    } else {
                        R.string.profile_editor_edit_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.profile_name_placeholder)) },
                    isError = attemptedSave && nameError,
                    supportingText = if (attemptedSave && nameError) {
                        { Text(stringResource(R.string.error_profile_name_required)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.profile_base_url_label)) },
                    placeholder = { Text(stringResource(R.string.profile_base_url_placeholder)) },
                    isError = attemptedSave && baseUrlError,
                    supportingText = if (attemptedSave && baseUrlError) {
                        { Text(stringResource(R.string.error_profile_base_url_invalid)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next,
                    ),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.profile_model_label)) },
                    placeholder = { Text(stringResource(R.string.profile_model_placeholder)) },
                    isError = attemptedSave && modelError,
                    supportingText = if (attemptedSave && modelError) {
                        { Text(stringResource(R.string.error_profile_model_required)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(stringResource(R.string.profile_api_key_label)) },
                    placeholder = { Text(stringResource(R.string.profile_api_key_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                imageVector = if (keyVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = stringResource(
                                    if (keyVisible) {
                                        R.string.profile_hide_key
                                    } else {
                                        R.string.profile_show_key
                                    },
                                ),
                            )
                        }
                    },
                    visualTransformation = if (keyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    attemptedSave = true
                    if (!nameError && !baseUrlError && !modelError) {
                        onSave(
                            ApiProfile(
                                id = profileId,
                                name = name.trim(),
                                baseUrl = baseUrl.trim(),
                                model = model.trim(),
                                apiKey = apiKey.trim(),
                            ),
                        )
                    }
                },
            ) {
                Text(stringResource(R.string.save_api))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun DeleteProfileDialog(
    profile: ApiProfile,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.delete_profile_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.delete_profile_message,
                    profile.name.ifBlank { profile.baseUrl },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
