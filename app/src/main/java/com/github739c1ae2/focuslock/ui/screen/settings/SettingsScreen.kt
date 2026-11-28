package com.github739c1ae2.focuslock.ui.screen.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.github739c1ae2.focuslock.R
import com.github739c1ae2.focuslock.notification.PauseNotificationAvailability
import com.github739c1ae2.focuslock.ui.navigation.AppRoute
import com.github739c1ae2.focuslock.util.listContentPadding
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    selectedRoute: AppRoute.SettingsDetail?,
    onNavigateTo: (AppRoute) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val notificationAvailability by viewModel.notificationAvailability.collectAsStateWithLifecycle()
    val notificationPermissionRequested by viewModel.notificationPermissionRequested.collectAsStateWithLifecycle()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshNotifications() }
    val requestOverlayLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            viewModel.toggleUseApplicationOverlay(true, emitRequest = false)
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshNotifications() }

    var showWriteSecureSettingsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is SettingsUiEvent.RequestSystemAlertWindowPermission -> {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        "package:${context.packageName}".toUri()
                    )
                    requestOverlayLauncher.launch(intent)
                }

                SettingsUiEvent.RequestWriteSecureSettingsPermission -> {
                    showWriteSecureSettingsDialog = true
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    ) { padding ->
        SettingsList(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(padding),
            contentPadding = padding,
            selectedRoute = selectedRoute,
            state = state,
            notificationAvailability = notificationAvailability,
            onNavigateTo = onNavigateTo,
            onOpenNotificationSettings = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) !=
                    PackageManager.PERMISSION_GRANTED &&
                    (!notificationPermissionRequested ||
                            activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true)
                ) {
                    viewModel.markNotificationPermissionRequested()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.startActivity(viewModel.notificationSettingsIntent())
                }
            },
            onOpenLiveUpdateSettings = {
                try {
                    context.startActivity(viewModel.promotedNotificationSettingsIntent())
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(viewModel.notificationSettingsIntent())
                }
            },
            onToggleUseApplicationOverlay = viewModel::toggleUseApplicationOverlay,
            onToggleHideFromRecents = viewModel::toggleHideFromRecents,
            onToggleAutoEnableAccessibility = viewModel::toggleAutoEnableAccessibility
        )
    }

    if (showWriteSecureSettingsDialog) {
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        val cmd =
            "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
        AlertDialog(
            onDismissRequest = { showWriteSecureSettingsDialog = false },
            title = { Text(stringResource(R.string.write_secure_settings_permission_required)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.write_secure_settings_permission_required_message))

                    Spacer(modifier = Modifier.height(16.dp))

                    IconButton(
                        onClick = {
                            scope.launch {
                                val clipData = ClipData.newPlainText(
                                    "Command",
                                    cmd
                                )
                                clipboard.setClipEntry(
                                    ClipEntry(clipData)
                                )
                            }
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.copy_to_clipboard)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    SelectionContainer {
                        Text(
                            text = cmd,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWriteSecureSettingsDialog = false
                        viewModel.toggleAutoEnableAccessibility(true, emitRequest = false)
                    }
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}

@Composable
private fun SettingsList(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    selectedRoute: AppRoute.SettingsDetail?,
    state: SettingsUiState,
    notificationAvailability: PauseNotificationAvailability,
    onNavigateTo: (AppRoute) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onToggleUseApplicationOverlay: (Boolean) -> Unit,
    onToggleHideFromRecents: (Boolean) -> Unit,
    onToggleAutoEnableAccessibility: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding + listContentPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SettingsSection(title = stringResource(R.string.settings_section_general)) {
                SettingSwitchItem(
                    icon = Icons.Outlined.Window,
                    title = stringResource(R.string.settings_use_application_overlay_title),
                    summary = stringResource(R.string.settings_use_application_overlay_summary),
                    checked = state.useApplicationOverlay,
                    onCheckedChange = onToggleUseApplicationOverlay
                )

            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_section_notifications)) {
                SettingClickableItem(
                    icon = Icons.Outlined.Notifications,
                    title = stringResource(R.string.settings_pause_notifications_title),
                    summary = stringResource(
                        if (notificationAvailability.notificationsEnabled) {
                            R.string.settings_pause_notifications_enabled
                        } else {
                            R.string.settings_pause_notifications_disabled
                        }
                    ),
                    openInNew = true,
                    onClick = onOpenNotificationSettings
                )
                if (Build.VERSION.SDK_INT >= 36 && notificationAvailability.notificationsEnabled) {
                    SettingClickableItem(
                        icon = Icons.Outlined.Timer,
                        title = stringResource(R.string.settings_pause_live_updates_title),
                        summary = stringResource(
                            if (notificationAvailability.promotedEnabled) {
                                R.string.settings_pause_live_updates_enabled
                            } else {
                                R.string.settings_pause_live_updates_disabled
                            }
                        ),
                        openInNew = true,
                        onClick = onOpenLiveUpdateSettings
                    )
                }
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_section_app_lifecycle)) {
                SettingSwitchItem(
                    icon = Icons.Outlined.VisibilityOff,
                    title = stringResource(R.string.settings_hide_from_recents_title),
                    summary = stringResource(R.string.settings_hide_from_recents_summary),
                    checked = state.hideFromRecents,
                    onCheckedChange = onToggleHideFromRecents
                )
                SettingSwitchItem(
                    icon = Icons.Outlined.AccessibilityNew,
                    title = stringResource(R.string.settings_auto_enable_accessibility_title),
                    summary = stringResource(R.string.settings_auto_enable_accessibility_summary),
                    checked = state.autoEnableAccessibility,
                    isExperimental = true,
                    onCheckedChange = onToggleAutoEnableAccessibility
                )
            }
        }
        item {
            SettingsSection(title = stringResource(R.string.settings_section_about)) {
                SettingClickableItem(
                    icon = Icons.AutoMirrored.Outlined.LibraryBooks,
                    title = stringResource(R.string.settings_licenses_title),
                    summary = stringResource(R.string.settings_licenses_summary),
                    selected = selectedRoute is AppRoute.Licenses,
                    onClick = { onNavigateTo(AppRoute.Licenses) }
                )
            }
        }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector?,
    title: String,
    summary: String? = null,
    selected: Boolean = false,
    isExperimental: Boolean = false,
    onClick: () -> Unit,
    trailingContent: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = if (selected) {
        scheme.secondaryContainer
    } else {
        scheme.surfaceContainerHigh
    }
    val defaultContentColor = contentColorFor(containerColor)

    Surface(
        modifier = Modifier.clickable(onClick = dropUnlessResumed { onClick() }),
        color = containerColor,
        contentColor = defaultContentColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (summary != null) 72.dp else 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Leading Icon
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }

            // Texts
            Column(
                modifier = Modifier.weight(1f)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = defaultContentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isExperimental) {
                        ExperimentalBadge()
                    }
                }
                if (summary != null) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = defaultContentColor.copy(alpha = 0.8f),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Trailing Content
            if (trailingContent != null) {
                CompositionLocalProvider(LocalContentColor provides defaultContentColor) {
                    Box(modifier = Modifier.padding(start = 16.dp)) {
                        trailingContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(
                start = 16.dp,
                bottom = 8.dp
            )
        )
        Card(
            modifier = modifier.fillMaxWidth()
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun SettingClickableItem(
    icon: ImageVector?,
    title: String,
    summary: String? = null,
    selected: Boolean = false,
    openInNew: Boolean = false,
    isExperimental: Boolean = false,
    onClick: () -> Unit,
) {
    SettingsItem(
        icon = icon,
        title = title,
        summary = summary,
        selected = selected,
        isExperimental = isExperimental,
        onClick = onClick
    ) {
        Icon(
            imageVector = if (openInNew) {
                Icons.AutoMirrored.Filled.OpenInNew
            } else {
                Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = null
        )
    }
}

@Composable
private fun SettingSwitchItem(
    icon: ImageVector?,
    title: String,
    summary: String? = null,
    checked: Boolean,
    isExperimental: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsItem(
        icon = icon,
        title = title,
        summary = summary,
        isExperimental = isExperimental,
        onClick = { onCheckedChange(!checked) }
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
fun ExperimentalBadge() {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = stringResource(R.string.experimental_badge),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(
                horizontal = 6.dp,
                vertical = 2.dp
            )
        )
    }
}
