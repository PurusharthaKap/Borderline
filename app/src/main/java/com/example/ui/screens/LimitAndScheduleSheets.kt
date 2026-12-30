package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLimitGroupEntity
import com.example.data.DaysMask
import com.example.data.GuardedAppEntity
import com.example.data.InstalledAppInfo
import com.example.data.SCHEDULE_TEMPLATES
import com.example.data.ScheduleEntity
import com.example.data.buildMonogram
import com.example.data.formatMinutesCompact
import com.example.data.formatTimeOfDay
import com.example.ui.components.ThresholdDarkMonogram
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.GatekeeperAiBubble
import com.example.ui.theme.GatekeeperAiText
import com.example.ui.theme.GatekeeperBgMid
import com.example.ui.theme.GatekeeperHoldAccent
import com.example.ui.theme.GatekeeperInputBg
import com.example.ui.theme.GatekeeperInputBorder
import com.example.ui.theme.GatekeeperMutedText
import com.example.ui.theme.GatekeeperSageBubble
import com.example.ui.theme.GatekeeperSageInk
import com.example.ui.theme.ThresholdGold
import com.example.ui.theme.ThresholdGoldDark
import com.example.ui.theme.ThresholdGoldMuted

@Composable
internal fun borderlineSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = GatekeeperSageInk,
    checkedTrackColor = GatekeeperSageBubble,
    uncheckedThumbColor = GatekeeperMutedText,
    uncheckedTrackColor = Color(0xFF283029),
    uncheckedBorderColor = GatekeeperInputBorder,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LimitEditorSheet(
    existing: AppLimitGroupEntity?,
    guardedApps: List<GuardedAppEntity>,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        label: String,
        selectedApps: List<InstalledAppInfo>,
        limitMinutes: Int,
        isShared: Boolean,
        daysMask: Int,
        isEnabled: Boolean,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenCheckIn: ((String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allChoices = remember(installedApps, guardedApps) {
        mergeAppChoices(installedApps, guardedApps)
    }

    val initialPackages = remember(existing?.id) { existing?.packages().orEmpty() }
    val selectedPackageKeys = androidx.compose.runtime.saveable.rememberSaveable(
        existing?.id,
        saver = androidx.compose.runtime.saveable.listSaver(
            save = { it.toList() },
            restore = { mutableStateListOf<String>().apply { addAll(it) } },
        ),
    ) {
        mutableStateListOf<String>().apply { addAll(initialPackages) }
    }
    val selectedApps = remember(existing?.id) {
        mutableStateListOf<InstalledAppInfo>().apply {
            selectedPackageKeys.forEach { pkg ->
                val match = allChoices.firstOrNull { it.packageName == pkg }
                    ?: guardedApps.firstOrNull { it.packageName == pkg }?.let {
                        InstalledAppInfo(it.packageName, it.displayName, it.monogram, it.accentHex)
                    }
                    ?: InstalledAppInfo(
                        packageName = pkg,
                        displayName = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                        monogram = buildMonogram(pkg.substringAfterLast('.')),
                        accentHex = 0xFF1A544E,
                    )
                add(match)
            }
        }
    }
    // B3: Update display metadata when allChoices refreshes asynchronously without wiping user selections.
    androidx.compose.runtime.LaunchedEffect(allChoices) {
        val lookup = allChoices.associateBy { it.packageName }
        for (i in selectedApps.indices) {
            val current = selectedApps[i]
            val refreshed = lookup[current.packageName]
            if (refreshed != null && refreshed != current) {
                selectedApps[i] = refreshed
            }
        }
    }

    val presets = remember {
        listOf(
            0 to "Always",
            15 to "15m",
            20 to "20m",
            30 to "30m",
            45 to "45m",
            60 to "1h",
            90 to "1h 30m",
            120 to "2h",
        )
    }

    var selectedMinutes by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableIntStateOf(existing?.limitMinutes ?: 45) }
    var customMinutesInput by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) {
        val m = existing?.limitMinutes ?: 45
        mutableStateOf(if (m > 0 && presets.none { it.first == m }) m.toString() else "")
    }
    var isShared by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableStateOf(existing?.isShared ?: false) }
    var daysMask by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableIntStateOf(existing?.daysMask ?: DaysMask.EVERY_DAY) }
    var isEnabled by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableStateOf(existing?.isEnabled ?: true) }
    var showAppPicker by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (existing == null) "New limit" else "Edit limit",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                    )
                    Text(
                        text = "One app or a group sharing a daily allowance",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
                if (existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onDelete(existing.id) },
                            modifier = Modifier.testTag("delete_limit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete limit",
                                tint = GatekeeperHoldAccent,
                            )
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { isEnabled = it },
                            colors = borderlineSwitchColors(),
                        )
                    }
                }
            }

            // Apps section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel("APPS", count = "${selectedApps.size}")
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        selectedApps.forEachIndexed { idx, app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ThresholdDarkMonogram(
                                    monogram = app.monogram,
                                    size = 32.dp,
                                    cornerRadius = 9.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = GatekeeperAiText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (onOpenCheckIn != null && existing != null) {
                                    TextButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenCheckIn(app.packageName)
                                        },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text(
                                            text = "Check in",
                                            color = ThresholdGold,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        selectedPackageKeys.remove(app.packageName)
                                        selectedApps.removeAt(idx)
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove ${app.displayName}",
                                        tint = GatekeeperMutedText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = GatekeeperInputBorder,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAppPicker = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("limit_add_apps_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(ThresholdGoldMuted),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = ThresholdGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = if (selectedApps.isEmpty()) "Choose apps" else "Add or change apps",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = ThresholdGold,
                            )
                        }
                    }
                }
            }

            // Per app vs Shared toggle (only meaningful when grouping 2+ apps)
            if (selectedApps.size >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetSectionLabel("ALLOWANCE MODE")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GatekeeperInputBg,
                        border = BorderStroke(1.dp, GatekeeperInputBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ModeSegmentChip(
                                title = "Per app",
                                selected = !isShared,
                                onClick = { isShared = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("limit_mode_per_app"),
                            )
                            ModeSegmentChip(
                                title = "Shared",
                                selected = isShared,
                                onClick = { isShared = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("limit_mode_shared"),
                            )
                        }
                    }
                    Text(
                        text = if (isShared) {
                            "One combined ${if (selectedMinutes <= 0) "check-in" else formatMinutesCompact(selectedMinutes)} pool shared across all ${selectedApps.size} apps."
                        } else {
                            "Each app gets its own ${if (selectedMinutes <= 0) "always-ask rule" else formatMinutesCompact(selectedMinutes)} allowance."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
            }

            // Daily Duration Presets + Custom Input
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetSectionLabel("DAILY LIMIT")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (mins, label) ->
                        val active = customMinutesInput.isBlank() && selectedMinutes == mins
                        Surface(
                            onClick = {
                                customMinutesInput = ""
                                selectedMinutes = mins
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) ThresholdGold else GatekeeperAiBubble,
                            border = BorderStroke(
                                1.dp,
                                if (active) ThresholdGold else GatekeeperInputBorder,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("limit_preset_$mins"),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (active) ThresholdGoldDark else GatekeeperAiText,
                                )
                            }
                        }
                    }
                }

                val parsedCustomMinutes = customMinutesInput.toIntOrNull()
                val isCustomMinutesError = customMinutesInput.isNotBlank() &&
                    (parsedCustomMinutes == null || parsedCustomMinutes !in 1..360)

                OutlinedTextField(
                    value = customMinutesInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        customMinutesInput = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null && parsed in 1..360) {
                            selectedMinutes = parsed
                        }
                    },
                    label = { Text("Custom minutes (1–360)", color = GatekeeperMutedText) },
                    placeholder = { Text("e.g. 45", color = GatekeeperMutedText.copy(alpha = 0.55f)) },
                    isError = isCustomMinutesError,
                    supportingText = if (isCustomMinutesError) {
                        { Text("Enter a number between 1 and 360.", color = GatekeeperHoldAccent) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    colors = borderlineFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_limit_input"),
                )
            }

            // Days recurrence
            DaySelectorSection(
                daysMask = daysMask,
                onChange = { daysMask = it },
            )

            val canSaveLimit = selectedApps.isNotEmpty() && (
                customMinutesInput.isBlank() ||
                    (customMinutesInput.toIntOrNull()?.let { it in 1..360 } == true)
                )

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Cancel", color = GatekeeperMutedText)
                }
                Button(
                    onClick = {
                        val effectiveMinutes = if (customMinutesInput.isNotBlank()) {
                            customMinutesInput.toIntOrNull()?.coerceIn(1, 360) ?: return@Button
                        } else {
                            selectedMinutes.coerceIn(0, 360)
                        }
                        onSave(
                            existing?.id ?: 0L,
                            "",
                            selectedApps.toList(),
                            effectiveMinutes,
                            isShared && selectedApps.size > 1,
                            daysMask.takeIf { it != 0 } ?: DaysMask.EVERY_DAY,
                            isEnabled,
                        )
                    },
                    enabled = canSaveLimit,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                        disabledContainerColor = GatekeeperInputBorder,
                        disabledContentColor = GatekeeperMutedText,
                    ),
                    modifier = Modifier
                        .weight(1.7f)
                        .height(50.dp)
                        .testTag("save_limit_button"),
                ) {
                    Text(
                        text = if (existing == null) "Save limit" else "Update limit",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        MultiAppPickerDialog(
            allApps = allChoices,
            initialSelectedPackages = selectedApps.map { it.packageName }.toSet(),
            onDismiss = { showAppPicker = false },
            onConfirm = { picked ->
                selectedPackageKeys.clear()
                selectedPackageKeys.addAll(picked.map { it.packageName })
                selectedApps.clear()
                selectedApps.addAll(picked)
                showAppPicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorSheet(
    existing: ScheduleEntity?,
    guardedApps: List<GuardedAppEntity>,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        startMinutes: Int,
        endMinutes: Int,
        daysMask: Int,
        selectedApps: List<InstalledAppInfo>,
        isEnabled: Boolean,
        templateKey: String,
    ) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allChoices = remember(installedApps, guardedApps) {
        mergeAppChoices(installedApps, guardedApps)
    }

    var name by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "Mornings") }
    var templateKey by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableStateOf(existing?.templateKey ?: "morning") }
    var startMinutes by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableIntStateOf(existing?.startMinutes ?: (6 * 60 + 30)) }
    var endMinutes by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableIntStateOf(existing?.endMinutes ?: (9 * 60)) }
    var daysMask by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableIntStateOf(existing?.daysMask ?: DaysMask.EVERY_DAY) }
    var isEnabled by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) { mutableStateOf(existing?.isEnabled ?: true) }
    var applyToAllGuarded by androidx.compose.runtime.saveable.rememberSaveable(existing?.id) {
        mutableStateOf(existing == null || existing.packages().isEmpty())
    }
    val initialSchedulePackages = remember(existing?.id) { existing?.packages().orEmpty() }
    val selectedPackageKeys = androidx.compose.runtime.saveable.rememberSaveable(
        existing?.id,
        saver = androidx.compose.runtime.saveable.listSaver(
            save = { it.toList() },
            restore = { mutableStateListOf<String>().apply { addAll(it) } },
        ),
    ) {
        mutableStateListOf<String>().apply { addAll(initialSchedulePackages) }
    }
    val selectedApps = remember(existing?.id) {
        mutableStateListOf<InstalledAppInfo>().apply {
            selectedPackageKeys.forEach { pkg ->
                val match = allChoices.firstOrNull { it.packageName == pkg }
                    ?: guardedApps.firstOrNull { it.packageName == pkg }?.let {
                        InstalledAppInfo(it.packageName, it.displayName, it.monogram, it.accentHex)
                    }
                    ?: InstalledAppInfo(
                        packageName = pkg,
                        displayName = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                        monogram = buildMonogram(pkg.substringAfterLast('.')),
                        accentHex = 0xFF1A544E,
                    )
                add(match)
            }
        }
    }
    // B3: Update display metadata when allChoices refreshes asynchronously without wiping user selections.
    androidx.compose.runtime.LaunchedEffect(allChoices) {
        val lookup = allChoices.associateBy { it.packageName }
        for (i in selectedApps.indices) {
            val current = selectedApps[i]
            val refreshed = lookup[current.packageName]
            if (refreshed != null && refreshed != current) {
                selectedApps[i] = refreshed
            }
        }
    }

    var showStartTimePicker by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showEndTimePicker by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showAppPicker by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GatekeeperBgMid,
        contentColor = GatekeeperAiText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (existing == null) "New schedule" else "Edit schedule",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = FrauncesFontFamily,
                            fontWeight = FontWeight.Normal,
                        ),
                        color = GatekeeperAiText,
                    )
                    Text(
                        text = "Keep Gatekeeper active during hours that matter",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
                if (existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onDelete(existing.id) },
                            modifier = Modifier.testTag("delete_schedule_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete schedule",
                                tint = GatekeeperHoldAccent,
                            )
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { isEnabled = it },
                            colors = borderlineSwitchColors(),
                        )
                    }
                }
            }

            // Quick templates (Mornings, Work, Winding down)
            if (existing == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetSectionLabel("PRESETS")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SCHEDULE_TEMPLATES.forEach { tpl ->
                            val selected = templateKey == tpl.key
                            Surface(
                                onClick = {
                                    templateKey = tpl.key
                                    name = tpl.name
                                    startMinutes = tpl.startMinutes
                                    endMinutes = tpl.endMinutes
                                    daysMask = tpl.daysMask
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) ThresholdGold else GatekeeperAiBubble,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ThresholdGold else GatekeeperInputBorder,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("schedule_template_${tpl.key}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = scheduleIconFor(tpl.key),
                                        contentDescription = null,
                                        tint = if (selected) ThresholdGoldDark else ThresholdGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) ThresholdGoldDark else GatekeeperAiText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36) },
                label = { Text("Schedule name", color = GatekeeperMutedText) },
                placeholder = { Text("e.g. Study block", color = GatekeeperMutedText.copy(alpha = 0.55f)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = borderlineFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_name_input"),
            )

            // Start & End Time Pickers
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel("HOURS")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TimeBoxButton(
                        label = "STARTS",
                        timeText = formatTimeOfDay(startMinutes),
                        onClick = { showStartTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("schedule_start_time_button"),
                    )
                    TimeBoxButton(
                        label = "ENDS",
                        timeText = formatTimeOfDay(endMinutes),
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("schedule_end_time_button"),
                    )
                }
                if (endMinutes < startMinutes) {
                    Text(
                        text = "Overnight window — stays active past midnight until ${formatTimeOfDay(endMinutes)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                } else if (endMinutes == startMinutes) {
                    Text(
                        text = "Active all day (24 hours).",
                        style = MaterialTheme.typography.bodySmall,
                        color = GatekeeperMutedText,
                    )
                }
            }

            // Days recurrence
            DaySelectorSection(
                daysMask = daysMask,
                onChange = { daysMask = it },
            )

            // App scope
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetSectionLabel("APPS")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GatekeeperAiBubble,
                    border = BorderStroke(1.dp, GatekeeperInputBorder),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "All guarded apps",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = GatekeeperAiText,
                                )
                                Text(
                                    text = "Ask Gatekeeper on any app in your Limits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GatekeeperMutedText,
                                )
                            }
                            Switch(
                                checked = applyToAllGuarded,
                                onCheckedChange = { applyToAllGuarded = it },
                                colors = borderlineSwitchColors(),
                            )
                        }
                        if (!applyToAllGuarded) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = GatekeeperInputBorder,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAppPicker = true }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (selectedApps.isEmpty()) {
                                        "Choose specific apps"
                                    } else {
                                        selectedApps.joinToString(", ") { it.displayName }
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = ThresholdGold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Choose apps",
                                    tint = ThresholdGold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Cancel", color = GatekeeperMutedText)
                }
                Button(
                    onClick = {
                        onSave(
                            existing?.id ?: 0L,
                            name.trim().ifBlank { "Schedule" },
                            startMinutes,
                            endMinutes,
                            daysMask.takeIf { it != 0 } ?: DaysMask.EVERY_DAY,
                            if (applyToAllGuarded) emptyList() else selectedApps.toList(),
                            isEnabled,
                            templateKey,
                        )
                    },
                    enabled = applyToAllGuarded || selectedApps.isNotEmpty(),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GatekeeperSageBubble,
                        contentColor = GatekeeperSageInk,
                        disabledContainerColor = GatekeeperInputBorder,
                        disabledContentColor = GatekeeperMutedText,
                    ),
                    modifier = Modifier
                        .weight(1.7f)
                        .height(50.dp)
                        .testTag("save_schedule_button"),
                ) {
                    Text(
                        text = if (existing == null) "Save schedule" else "Update schedule",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (showStartTimePicker) {
        TimePickerModal(
            title = "Start time",
            initialMinutes = startMinutes,
            onDismiss = { showStartTimePicker = false },
            onConfirm = {
                startMinutes = it
                showStartTimePicker = false
            },
        )
    }
    if (showEndTimePicker) {
        TimePickerModal(
            title = "End time",
            initialMinutes = endMinutes,
            onDismiss = { showEndTimePicker = false },
            onConfirm = {
                endMinutes = it
                showEndTimePicker = false
            },
        )
    }
    if (showAppPicker) {
        MultiAppPickerDialog(
            allApps = allChoices,
            initialSelectedPackages = selectedApps.map { it.packageName }.toSet(),
            onDismiss = { showAppPicker = false },
            onConfirm = { picked ->
                selectedPackageKeys.clear()
                selectedPackageKeys.addAll(picked.map { it.packageName })
                selectedApps.clear()
                selectedApps.addAll(picked)
                showAppPicker = false
            },
        )
    }
}

@Composable
internal fun scheduleIconFor(templateKey: String) = when (templateKey) {
    "morning" -> Icons.Outlined.WbTwilight
    "work" -> Icons.Outlined.LaptopMac
    "wind_down" -> Icons.Outlined.Bedtime
    else -> Icons.Outlined.Schedule
}

@Composable
private fun SheetSectionLabel(text: String, count: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                fontSize = 11.sp,
            ),
            color = GatekeeperMutedText,
        )
        if (count != null) {
            Text(
                text = count,
                style = MaterialTheme.typography.labelSmall,
                color = GatekeeperMutedText,
            )
        }
    }
}

@Composable
private fun ModeSegmentChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) GatekeeperAiBubble else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, GatekeeperInputBorder) else null,
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (selected) GatekeeperAiText else GatekeeperMutedText,
            )
        }
    }
}

@Composable
private fun TimeBoxButton(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = GatekeeperAiBubble,
        border = BorderStroke(1.dp, GatekeeperInputBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontSize = 10.sp,
                ),
                color = GatekeeperMutedText,
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Normal,
                ),
                color = GatekeeperAiText,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaySelectorSection(
    daysMask: Int,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SheetSectionLabel("DAYS")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                DaysMask.EVERY_DAY to "Every day",
                DaysMask.WEEKDAYS to "Weekdays",
                DaysMask.WEEKENDS to "Weekends",
            ).forEach { (mask, label) ->
                val selected = daysMask == mask
                Surface(
                    onClick = { onChange(mask) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) GatekeeperSageBubble else GatekeeperAiBubble,
                    border = BorderStroke(
                        1.dp,
                        if (selected) GatekeeperSageBubble else GatekeeperInputBorder,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) GatekeeperSageInk else GatekeeperAiText,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DaysMask.orderedLabels.forEach { (bit, letter) ->
                val active = (daysMask and bit) != 0
                Surface(
                    onClick = {
                        val toggled = if (active) daysMask and bit.inv() else daysMask or bit
                        if (toggled != 0) onChange(toggled)
                    },
                    shape = CircleShape,
                    color = if (active) ThresholdGoldMuted else GatekeeperAiBubble,
                    border = BorderStroke(
                        1.dp,
                        if (active) ThresholdGold.copy(alpha = 0.7f) else GatekeeperInputBorder,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (active) ThresholdGold else GatekeeperMutedText,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerModal(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val safe = ((initialMinutes % 1440) + 1440) % 1440
    val state = rememberTimePickerState(
        initialHour = safe / 60,
        initialMinute = safe % 60,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GatekeeperBgMid,
        titleContentColor = GatekeeperAiText,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FrauncesFontFamily),
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = GatekeeperAiBubble,
                        selectorColor = ThresholdGold,
                        containerColor = GatekeeperBgMid,
                        periodSelectorSelectedContainerColor = ThresholdGoldMuted,
                        periodSelectorSelectedContentColor = ThresholdGold,
                        periodSelectorUnselectedContentColor = GatekeeperMutedText,
                        timeSelectorSelectedContainerColor = ThresholdGoldMuted,
                        timeSelectorSelectedContentColor = ThresholdGold,
                        timeSelectorUnselectedContainerColor = GatekeeperAiBubble,
                        timeSelectorUnselectedContentColor = GatekeeperAiText,
                        clockDialSelectedContentColor = ThresholdGoldDark,
                        clockDialUnselectedContentColor = GatekeeperAiText,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GatekeeperMutedText)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Done", color = ThresholdGold, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun MultiAppPickerDialog(
    allApps: List<InstalledAppInfo>,
    initialSelectedPackages: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<InstalledAppInfo>) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var customMode by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customPkg by remember { mutableStateOf("") }
    val selectedPkgs = remember {
        mutableStateListOf<String>().apply { addAll(initialSelectedPackages) }
    }
    val extraCustomApps = remember { mutableStateListOf<InstalledAppInfo>() }

    val mergedList = remember(allApps, extraCustomApps, search) {
        (extraCustomApps + allApps)
            .distinctBy { it.packageName }
            .filter {
                search.isBlank() ||
                    it.displayName.contains(search, ignoreCase = true) ||
                    it.packageName.contains(search, ignoreCase = true)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GatekeeperBgMid,
        titleContentColor = GatekeeperAiText,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (customMode) "Add custom app" else "Choose apps",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FrauncesFontFamily),
                )
                TextButton(onClick = { customMode = !customMode }) {
                    Text(
                        text = if (customMode) "Installed" else "Custom",
                        color = ThresholdGold,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (customMode) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("App name", color = GatekeeperMutedText) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = borderlineFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = customPkg,
                        onValueChange = { customPkg = it },
                        label = { Text("Package (optional)", color = GatekeeperMutedText) },
                        placeholder = { Text("com.example.app", color = GatekeeperMutedText.copy(alpha = 0.55f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = borderlineFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val cleanName = customName.trim()
                            if (cleanName.isNotBlank()) {
                                val pkg = customPkg.trim().ifBlank {
                                    "custom.${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
                                }
                                val entry = InstalledAppInfo(pkg, cleanName, buildMonogram(cleanName), 0xFF1A544E)
                                extraCustomApps.add(0, entry)
                                if (pkg !in selectedPkgs) selectedPkgs.add(pkg)
                                customName = ""
                                customPkg = ""
                                customMode = false
                            }
                        },
                        enabled = customName.trim().isNotBlank(),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GatekeeperSageBubble,
                            contentColor = GatekeeperSageInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text("Add & select", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = GatekeeperMutedText)
                        },
                        placeholder = { Text("Search apps", color = GatekeeperMutedText.copy(alpha = 0.6f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = borderlineFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(mergedList, key = { it.packageName }) { info ->
                            val checked = info.packageName in selectedPkgs
                            Surface(
                                onClick = {
                                    if (checked) selectedPkgs.remove(info.packageName)
                                    else selectedPkgs.add(info.packageName)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (checked) ThresholdGoldMuted else GatekeeperAiBubble,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) ThresholdGold.copy(alpha = 0.6f) else GatekeeperInputBorder,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ThresholdDarkMonogram(
                                        monogram = info.monogram,
                                        size = 32.dp,
                                        cornerRadius = 9.dp,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = info.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GatekeeperAiText,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = ThresholdGold,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GatekeeperMutedText)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val lookup = (extraCustomApps + allApps).associateBy { it.packageName }
                    val picked = selectedPkgs.mapNotNull { lookup[it] }
                    onConfirm(picked)
                },
            ) {
                Text(
                    text = if (selectedPkgs.isEmpty()) "Done" else "Done (${selectedPkgs.size})",
                    color = ThresholdGold,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@Composable
private fun borderlineFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = GatekeeperInputBg,
    unfocusedContainerColor = GatekeeperInputBg,
    focusedBorderColor = ThresholdGold,
    unfocusedBorderColor = GatekeeperInputBorder,
    focusedTextColor = GatekeeperAiText,
    unfocusedTextColor = GatekeeperAiText,
    cursorColor = ThresholdGold,
)

private fun mergeAppChoices(
    installedApps: List<InstalledAppInfo>,
    guardedApps: List<GuardedAppEntity>,
): List<InstalledAppInfo> {
    val fromGuarded = guardedApps.map {
        InstalledAppInfo(
            packageName = it.packageName,
            displayName = it.displayName,
            monogram = it.monogram,
            accentHex = it.accentHex,
        )
    }
    return (fromGuarded + installedApps).distinctBy { it.packageName }.sortedBy { it.displayName.lowercase() }
}
