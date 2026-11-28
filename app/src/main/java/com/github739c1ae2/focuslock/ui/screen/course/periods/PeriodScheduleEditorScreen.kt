package com.github739c1ae2.focuslock.ui.screen.course.periods

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.dropUnlessResumed
import com.github739c1ae2.focuslock.R
import com.github739c1ae2.focuslock.ui.components.SimpleDatePickerDialog
import com.github739c1ae2.focuslock.ui.components.TimeOfDayPickerDialog
import com.github739c1ae2.focuslock.util.ValidationResult
import com.github739c1ae2.focuslock.util.applyImeInsetsAndConsumeScaffoldPadding
import com.github739c1ae2.focuslock.util.calculateImeAwareScaffoldInsets
import com.github739c1ae2.focuslock.util.listContentPadding
import com.github739c1ae2.focuslock.util.minutesToClockString
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import java.time.LocalDate

private enum class DateTarget { START, END }

@Composable
fun PeriodScheduleEditorScreen(
    periodScheduleId: Long,
    isSinglePane: Boolean,
    onBack: () -> Unit,
    onDirtyChange: (Boolean) -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: PeriodScheduleEditorViewModel = hiltViewModel<PeriodScheduleEditorViewModel, PeriodScheduleEditorViewModel.Factory> { factory ->
        factory.create(periodScheduleId)
    }
) {
    val state by viewModel.state.collectAsState()

    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDirty) {
        onDirtyChange(state.isDirty)
    }

    LaunchedEffect(viewModel.eventFlow) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is PeriodScheduleEditorEvent.Saved -> onSaved()
                is PeriodScheduleEditorEvent.Deleted -> onDeleted()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.period_schedules),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (isSinglePane) {
                        IconButton(onClick = dropUnlessResumed { onBack() }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(android.R.string.cancel)
                            )
                        }
                    }
                },
                actions = {
                    val loaded = state as? PeriodScheduleEditorState.Loaded
                    if (loaded?.draft?.isBase == false) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    TextButton(
                        onClick = viewModel::load,
                        enabled = state.isDirty
                    ) {
                        Text(stringResource(R.string.reset))
                    }
                    TextButton(
                        onClick = viewModel::save,
                        enabled = state.isDirty && (loaded?.validation?.hasErrors == false)
                    ) {
                        Text(
                            if (state.isDirty) stringResource(R.string.save) else stringResource(R.string.saved)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val state = state) {
            is PeriodScheduleEditorState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is PeriodScheduleEditorState.Failed -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.failed_to_load_schedule))
                }
            }

            is PeriodScheduleEditorState.Loaded -> {
                PeriodScheduleForm(
                    draft = state.draft,
                    validation = state.validation,
                    innerPadding = innerPadding,
                    onNameChange = { name ->
                        viewModel.updateDraft { it.copy(name = name) }
                    },
                    onDateChange = { target, epochDay ->
                        when (target) {
                            DateTarget.START -> viewModel.updateStartEpochDay(epochDay)
                            DateTarget.END -> viewModel.updateEndEpochDay(epochDay)
                        }
                    },
                    onAddSlot = viewModel::addSlot,
                    onRemoveSlot = viewModel::removeSlot,
                    onUpdateSlot = { key, transform ->
                        viewModel.updateSlot(key, transform)
                    }
                )
            }
        }
    }


    if (showDeleteConfirm) {
        val name = (state as? PeriodScheduleEditorState.Loaded)?.draft?.name ?: ""
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.delete_seasonal_confirm_fmt, name)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.delete()
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

}

@Composable
private fun PeriodScheduleForm(
    draft: PeriodScheduleDraft,
    validation: ValidationResult<PeriodScheduleField>,
    innerPadding: PaddingValues,
    onNameChange: (String) -> Unit,
    onDateChange: (DateTarget, Long) -> Unit,
    onAddSlot: () -> Unit,
    onRemoveSlot: (Long) -> Unit,
    onUpdateSlot: (Long, (TimeSlotDraft) -> TimeSlotDraft) -> Unit,
    modifier: Modifier = Modifier
) {

    var datePickerTarget by remember { mutableStateOf<DateTarget?>(null) }
    val insets = calculateImeAwareScaffoldInsets(innerPadding)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .applyImeInsetsAndConsumeScaffoldPadding(insets),
        contentPadding = insets.contentPadding + listContentPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            OutlinedTextField(
                value = draft.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.period_schedule_name)) },
                isError = validation.hasError(PeriodScheduleField.Name),
                supportingText = {
                    validation.firstError(PeriodScheduleField.Name)?.asString()?.let { Text(it) }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!draft.isBase) {
            item {
                DateField(
                    label = stringResource(R.string.period_schedule_start_date),
                    epochDay = draft.startEpochDay,
                    errorMessage = validation.firstError(PeriodScheduleField.StartDate)?.asString(),
                    onClick = { datePickerTarget = DateTarget.START }
                )
            }
            item {
                DateField(
                    label = stringResource(R.string.period_schedule_end_date),
                    epochDay = draft.endEpochDay,
                    errorMessage = validation.firstError(PeriodScheduleField.EndDate)?.asString(),
                    onClick = { datePickerTarget = DateTarget.END }
                )
            }
        }

        item {
            HorizontalDivider()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.base_time_slots),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = onAddSlot) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.add_time_slot))
                }
            }
        }
        itemsIndexed(items = draft.slots, key = { _, item -> item.key }) { index, slot ->
            Card(modifier =
                Modifier.fillMaxWidth()
                    .animateItem(
                        placementSpec = spring(
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                TimeSlotEditorRow(
                    index = index,
                    slot = slot,
                    errorMessage = validation.firstError(PeriodScheduleField.Slot(slot.key))?.asString(),
                    onUpdate = { transform -> onUpdateSlot(slot.key, transform) },
                    onRemove = { onRemoveSlot(slot.key) }
                )
            }
        }
    }


    datePickerTarget?.let { target ->
        SimpleDatePickerDialog(
            initialEpochDay = when (target) {
                DateTarget.START -> draft.startEpochDay
                DateTarget.END -> draft.endEpochDay
            },
            onConfirm = { epochDay ->
                onDateChange(target, epochDay)
                datePickerTarget = null
            },
            onDismiss = { datePickerTarget = null }
        )
    }

}

@Composable
private fun DateField(
    modifier: Modifier = Modifier,
    label: String,
    epochDay: Long?,
    errorMessage: String?,
    onClick: () -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = epochDay?.let { LocalDate.ofEpochDay(it).toString() }
                ?: stringResource(R.string.not_set),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            isError = errorMessage != null,
            supportingText = { errorMessage?.let { Text(it) } },
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { onClick() }
        )
    }
}

// TODO: 迁移到 TextFieldState
@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
) {
    val colors = TextFieldDefaults.colors()
    val interactionSource = remember {
        MutableInteractionSource()
    }
    val textState = rememberTextFieldState(
        initialText = value
    )
    val currentValue = rememberUpdatedState(value)
    val currentOnValueChange = rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (value != textState.text.toString()) {
            textState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow {
            textState.text.toString()
        }
            .drop(1)
            .distinctUntilChanged()
            .collect { newText ->
                if (newText != currentValue.value) {
                    currentOnValueChange.value(newText)
                }
            }
    }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val textColor = LocalTextStyle.current.color.takeOrElse {
        colors.textColor(
            enabled = true,
            isError = false,
            focused = isFocused,
        )
    }
    val lineLimits = TextFieldLineLimits.SingleLine
    CompositionLocalProvider(
        LocalTextSelectionColors provides colors.textSelectionColors
    ) {
        BasicTextField(
            state = textState,
            modifier = modifier,
            lineLimits = lineLimits,
            textStyle = LocalTextStyle.current.merge(
                TextStyle(color = textColor)
            ),
            cursorBrush = SolidColor(colors.cursorColor),
            interactionSource = interactionSource,
            decorator = TextFieldDefaults.decorator(
                state = textState,
                enabled = true,
                isError = false,
                lineLimits = lineLimits,
                outputTransformation = null,
                interactionSource = interactionSource,
                placeholder = placeholder,
                container = {},
                contentPadding = PaddingValues(0.dp),
                colors = colors,
            )
        )
    }
}

@Composable
private fun TimeSlotEditorRow(
    index: Int,
    slot: TimeSlotDraft,
    errorMessage: String?,
    onUpdate: ((TimeSlotDraft) -> TimeSlotDraft) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlainTextField(
                value = slot.alias,
                onValueChange = { value -> onUpdate { it.copy(alias = value) } },
                placeholder = {
                    Text(
                        text = stringResource(R.string.slot_number_fmt, index + 1)
                    )
                },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimePickerField(
                label = stringResource(R.string.start_time),
                minute = slot.startMinute,
                errorMessage = errorMessage,
                onClick = { showStartPicker = true },
                modifier = Modifier.weight(1f)
            )
            TimePickerField(
                label = stringResource(R.string.end_time),
                minute = slot.endMinute,
                errorMessage = errorMessage,
                onClick = { showEndPicker = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showStartPicker) {
        TimeOfDayPickerDialog(
            initialMinute = slot.startMinute,
            onConfirm = { minute ->
                onUpdate { it.copy(startMinute = minute) }
                showStartPicker = false
            },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        TimeOfDayPickerDialog(
            initialMinute = slot.endMinute,
            onConfirm = { minute ->
                onUpdate { it.copy(endMinute = minute) }
                showEndPicker = false
            },
            onDismiss = { showEndPicker = false }
        )
    }
}

@Composable
private fun TimePickerField(
    label: String,
    minute: Int,
    errorMessage: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = minute.minutesToClockString(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            isError = errorMessage != null,
            supportingText = { errorMessage?.let { Text(it) } },
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { onClick() }
        )
    }
}
