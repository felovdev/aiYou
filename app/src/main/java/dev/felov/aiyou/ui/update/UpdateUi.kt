package dev.felov.aiyou.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.felov.aiyou.R
import dev.felov.aiyou.domain.model.AppUpdateState
import dev.felov.aiyou.domain.model.UpdateFailure

@Composable
fun updateStatusText(state: AppUpdateState): String = when (state) {
    AppUpdateState.Unknown, AppUpdateState.Checking ->
        stringResource(R.string.update_checking)
    AppUpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
    AppUpdateState.Disabled -> stringResource(R.string.update_disabled_debug)
    is AppUpdateState.Available ->
        stringResource(R.string.update_available, state.versionName)
    is AppUpdateState.Downloading ->
        stringResource(R.string.update_downloading, state.versionName, state.progress)
    is AppUpdateState.ReadyToInstall ->
        stringResource(R.string.update_ready, state.versionName)
    is AppUpdateState.Failed -> when (state.reason) {
        UpdateFailure.CHECK_FAILED -> stringResource(R.string.update_check_failed)
        UpdateFailure.NO_APK_ASSET -> stringResource(R.string.update_no_asset)
        UpdateFailure.DOWNLOAD_FAILED -> stringResource(R.string.update_download_failed)
        UpdateFailure.HASH_MISMATCH -> stringResource(R.string.update_hash_failed)
    }
}

/**
 * Компактный баннер над перепиской, когда доступно обновление.
 */
@Composable
fun UpdateBanner(
    state: AppUpdateState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text: String
    val actionLabel: String?
    val action: (() -> Unit)?
    when (state) {
        is AppUpdateState.Available -> {
            text = stringResource(R.string.update_banner_available, state.versionName)
            actionLabel = stringResource(R.string.update_download)
            action = onDownload
        }

        is AppUpdateState.Downloading -> {
            text = stringResource(R.string.update_banner_downloading, state.progress)
            actionLabel = null
            action = null
        }

        is AppUpdateState.ReadyToInstall -> {
            text = stringResource(R.string.update_banner_ready, state.versionName)
            actionLabel = stringResource(R.string.update_install)
            action = onInstall
        }

        else -> return
    }

    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.secondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && action != null) {
                TextButton(
                    onClick = action,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colors.onSecondaryContainer,
                    ),
                ) {
                    Text(actionLabel)
                }
            } else {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                    color = colors.onSecondaryContainer,
                )
            }
        }
    }
}

/**
 * Строка «Обновления приложения» в настройках.
 */
@Composable
fun UpdateSettingsRow(
    state: AppUpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    text = updateStatusText(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            when (state) {
                AppUpdateState.Checking, is AppUpdateState.Downloading -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .size(22.dp),
                        strokeWidth = 2.dp,
                    )
                }

                is AppUpdateState.Available -> {
                    TextButton(onClick = onDownload) {
                        Text(stringResource(R.string.update_download))
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    TextButton(onClick = onInstall) {
                        Text(stringResource(R.string.update_install))
                    }
                }

                AppUpdateState.Disabled -> Unit

                else -> {
                    TextButton(onClick = onCheck) {
                        Text(stringResource(R.string.update_check))
                    }
                }
            }
        }
        if (state is AppUpdateState.ReadyToInstall && state.needsPermission) {
            Spacer(Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.update_permission_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
