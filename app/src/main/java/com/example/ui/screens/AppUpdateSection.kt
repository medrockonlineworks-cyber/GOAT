package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.localization.LocalStrings
import com.example.ui.theme.LocalBirrTapColors
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateStatus
import com.example.update.UpdateErrorCode

@Composable
fun AppUpdateSettingsCard(
    savedRepoSlug: String,
    autoCheckUpdates: Boolean,
    updateStatus: AppUpdateStatus,
    onSaveRepoSlug: (String) -> Boolean,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current
    val context = LocalContext.current

    var repoInput by remember(savedRepoSlug) { mutableStateOf(savedRepoSlug) }
    var repoError by remember { mutableStateOf<String?>(null) }
    var repoJustSaved by remember { mutableStateOf(false) }

    LaunchedEffect(savedRepoSlug) {
        repoInput = savedRepoSlug
    }

    val isUpdateReady = updateStatus is AppUpdateStatus.UpdateAvailable
    val releasesPageUrl = remember(savedRepoSlug) {
        AppUpdateChecker.buildReleasesPageUrl(savedRepoSlug)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = BorderStroke(
            width = if (isUpdateReady) 1.5.dp else 1.dp,
            color = if (isUpdateReady) extended.gold else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header row with installed version & update badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = extended.gold,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.currentVersionLabel(
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = strings.updateBrowserNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (updateStatus is AppUpdateStatus.UpdateAvailable) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extended.gold,
                    ) {
                        Text(
                            text = strings.updateAvailableBadge(updateStatus.latestVersion),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A1200),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // GitHub repo slug configuration row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = repoInput,
                    onValueChange = {
                        repoInput = it
                        repoError = null
                        repoJustSaved = false
                    },
                    label = { Text(strings.githubRepoLabel) },
                    placeholder = { Text(strings.githubRepoPlaceholder) },
                    singleLine = true,
                    isError = repoError != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("update_repo_input"),
                )
                Button(
                    onClick = {
                        val valid = onSaveRepoSlug(repoInput)
                        if (valid) {
                            repoError = null
                            repoJustSaved = repoInput.isNotBlank()
                        } else {
                            repoError = strings.githubRepoInvalidError
                            repoJustSaved = false
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.gold,
                        contentColor = Color(0xFF1A1200),
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("save_update_repo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = strings.saveCta,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (repoError != null) {
                Text(
                    text = repoError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (repoJustSaved && updateStatus is AppUpdateStatus.Checking) {
                Text(
                    text = strings.githubRepoSavedNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.emerald,
                )
            }

            // Auto-check toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.NewReleases,
                    contentDescription = null,
                    tint = extended.emerald,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.autoCheckUpdatesLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = strings.autoCheckUpdatesSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoCheckUpdates,
                    onCheckedChange = onToggleAutoCheckUpdates,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1A1200),
                        checkedTrackColor = extended.gold,
                    ),
                    modifier = Modifier.testTag("auto_check_updates_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Live status feedback banner
            when (updateStatus) {
                AppUpdateStatus.Idle -> {
                    if (savedRepoSlug.isBlank()) {
                        Text(
                            text = strings.updateNoRepoHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                AppUpdateStatus.NoRepoConfigured -> {
                    Text(
                        text = strings.updateNoRepoHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AppUpdateStatus.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = extended.gold,
                        )
                        Text(
                            text = strings.checkingUpdatesLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is AppUpdateStatus.UpToDate -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extended.emeraldContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.emerald,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = strings.updateUpToDateBanner(updateStatus.currentVersion),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                is AppUpdateStatus.UpdateAvailable -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extended.gold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, extended.gold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = strings.updateDialogVersionLine(
                                    updateStatus.currentVersion,
                                    updateStatus.latestVersion,
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = extended.gold,
                            )
                            Text(
                                text = updateStatus.releaseNotes.ifBlank { strings.updateDialogDefaultNotes },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Button(
                                onClick = {
                                    AppUpdateChecker.openSafeUpdateUrl(context, updateStatus.downloadUrl)
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extended.gold,
                                    contentColor = Color(0xFF1A1200),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_download_update_apk_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.downloadUpdateApkCta,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

                is AppUpdateStatus.Error -> {
                    val msg = when (updateStatus.code) {
                        UpdateErrorCode.INVALID_REPO -> strings.githubRepoInvalidError
                        UpdateErrorCode.NO_RELEASE_FOUND -> strings.updateNoReleaseError
                        UpdateErrorCode.RATE_LIMITED -> strings.updateRateLimitedError
                        UpdateErrorCode.NETWORK_ERROR -> strings.updateNetworkError
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            // Action Buttons: Check for Updates + Open GitHub Releases
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (repoInput.trim() != savedRepoSlug && repoInput.isNotBlank()) {
                            val ok = onSaveRepoSlug(repoInput)
                            if (!ok) {
                                repoError = strings.githubRepoInvalidError
                            }
                        } else {
                            onCheckForUpdates()
                        }
                    },
                    enabled = updateStatus !is AppUpdateStatus.Checking,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, extended.gold),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("check_updates_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = extended.gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.checkUpdatesCta,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extended.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (releasesPageUrl != null) {
                    OutlinedButton(
                        onClick = {
                            AppUpdateChecker.openSafeUpdateUrl(context, releasesPageUrl)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extended.emerald),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_releases_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = strings.openReleasesCta,
                            tint = extended.emerald,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdatePromptDialog(
    update: AppUpdateStatus.UpdateAvailable,
    onDismissLater: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val extended = LocalBirrTapColors.current

    AlertDialog(
        onDismissRequest = onDismissLater,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = extended.gold,
                modifier = Modifier.size(32.dp),
            )
        },
        title = {
            Text(
                text = strings.updateDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.gold.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = strings.updateDialogVersionLine(
                            update.currentVersion,
                            update.latestVersion,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extended.gold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = update.releaseNotes.ifBlank { strings.updateDialogDefaultNotes },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.updateBrowserNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismissLater,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("update_dialog_later_button"),
            ) {
                Text(strings.updateLaterCta)
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = extended.gold,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("update_dialog_download_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.downloadUpdateApkCta,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    )
}
