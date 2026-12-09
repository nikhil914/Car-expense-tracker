@file:OptIn(ExperimentalMaterial3Api::class)

package ae.sayyara.app.ui.screens.history

import ae.sayyara.app.ui.components.CategoryIcon
import ae.sayyara.app.ui.components.TabularMetricText
import ae.sayyara.app.ui.theme.MetricSize
import ae.sayyara.app.ui.theme.color
import ae.sayyara.core.model.YearMonth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import ae.sayyara.app.ui.components.PillBadge
import ae.sayyara.app.ui.components.TintedIcon
import ae.sayyara.app.ui.theme.badgeColor
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.text.style.TextOverflow
import ae.sayyara.app.R
import ae.sayyara.app.ui.appViewModel
import ae.sayyara.app.ui.common.labelRes
import ae.sayyara.app.ui.components.EmptyState
import ae.sayyara.app.ui.format.UiFormatter
import ae.sayyara.app.ui.format.rememberUiFormatter
import ae.sayyara.core.model.FuelGrade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    onEditFill: (String) -> Unit,
    onEditExpense: (String) -> Unit,
    onAddExpense: () -> Unit,
) {
    val vm = appViewModel { HistoryViewModel(it.container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val fmt = rememberUiFormatter()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var searching by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                TopAppBar(
                    title = {
                        if (searching) {
                            SearchField(state.query, vm::setQuery)
                        } else {
                            Text(stringResource(R.string.nav_history))
                        }
                    },
                    actions = {
                        if (state.hasAnyItems) {
                            IconButton(onClick = {
                                if (searching) vm.setQuery("")
                                searching = !searching
                            }) {
                                Icon(
                                    if (searching) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = stringResource(if (searching) R.string.action_close else R.string.history_search),
                                )
                            }
                        }
                    },
                )
                if (state.hasAnyItems) FilterRow(state, vm::setFilter)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (state.hasVehicle) {
                FloatingActionButton(onClick = onAddExpense) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.expense_add_title))
                }
            }
        },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            !state.hasAnyItems -> EmptyState(
                title = stringResource(R.string.history_empty_title),
                body = stringResource(R.string.history_empty_body),
                modifier = Modifier.padding(padding),
            )
            state.items.isEmpty() -> EmptyState(
                title = stringResource(R.string.history_no_match_title),
                body = stringResource(R.string.history_no_match_body),
                actionLabel = stringResource(R.string.history_clear_filters),
                onAction = {
                    vm.setFilter(HistoryFilter.All)
                    vm.setQuery("")
                    searching = false
                },
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                val zone = java.time.ZoneId.of("Asia/Dubai")
                fun localDate(item: TimelineItem) =
                    java.time.Instant.ofEpochMilli(item.timestamp.toEpochMilliseconds()).atZone(zone).toLocalDate()
                val byMonth = state.items.groupBy { java.time.YearMonth.from(localDate(it)) }
                byMonth.forEach { (ym, monthItems) ->
                    item(key = "m-$ym") {
                        MonthHeader(
                            fmt.monthLong(YearMonth(ym.year, ym.monthValue)),
                            fmt.aed(monthItems.sumOf { it.signedAed }),
                            count = monthItems.size,
                        )
                    }
                    // Revolut-style: one header per day, newest first.
                    monthItems.groupBy { localDate(it) }.forEach { (day, dayItems) ->
                        stickyHeader(key = "h-$day") {
                            Text(
                                fmt.date(kotlinx.datetime.LocalDate(day.year, day.monthValue, day.dayOfMonth)).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                            )
                        }
                        items(dayItems, key = { it.key }) { item ->
                            SwipeToDeleteRow(
                                onDelete = {
                                    vm.delete(item)
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        val result = snackbar.showSnackbar(
                                            message = context.getString(R.string.history_deleted),
                                            actionLabel = context.getString(R.string.action_undo),
                                            duration = SnackbarDuration.Long,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) vm.undoDelete(item)
                                    }
                                },
                            ) {
                                when (item) {
                                    is TimelineItem.Fill -> FillRow(item, fmt) { onEditFill(item.event.id) }
                                    is TimelineItem.Cost -> ExpenseRow(item, fmt) { onEditExpense(item.expense.id) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.history_search_hint), maxLines = 1) },
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

@Composable
private fun FilterRow(state: HistoryState, onFilter: (HistoryFilter) -> Unit) {
    val options = buildList {
        add(HistoryFilter.All)
        add(HistoryFilter.Fuel)
        add(HistoryFilter.Costs)
        if (state.hasIncome) add(HistoryFilter.Income)
        state.categories.forEach { add(HistoryFilter.Category(it)) }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        items(options, key = { it.toString() }) { option ->
            FilterChip(
                selected = state.filter == option,
                onClick = { onFilter(if (state.filter == option) HistoryFilter.All else option) },
                label = {
                    Text(
                        when (option) {
                            HistoryFilter.All -> stringResource(R.string.history_filter_all)
                            HistoryFilter.Fuel -> stringResource(R.string.history_filter_fuel)
                            HistoryFilter.Costs -> stringResource(R.string.history_filter_costs)
                            HistoryFilter.Income -> stringResource(R.string.history_filter_income)
                            is HistoryFilter.Category -> stringResource(option.key.labelRes())
                        },
                        maxLines = 1,
                    )
                },
                leadingIcon = (option as? HistoryFilter.Category)?.let { c ->
                    { Box(Modifier.size(8.dp).clip(CircleShape).background(c.key.color())) }
                },
                modifier = Modifier.heightIn(min = 40.dp),
            )
        }
    }
}

@Composable
private fun MonthHeader(month: String, total: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(month, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                pluralStringResource(R.plurals.history_entries, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TabularMetricText(total, size = MetricSize.Small)
    }
}

@Composable
private fun SwipeToDeleteRow(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) onDelete()
    }
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}

@Composable
private fun FillRow(item: TimelineItem.Fill, fmt: UiFormatter, onClick: () -> Unit) {
    val e = item.event
    val electric = e.grade == FuelGrade.ELECTRIC
    val unit = stringResource(if (electric) R.string.unit_kwh else R.string.unit_litres)
    val total = e.totalAed ?: e.unitPriceAed?.let { it * e.amount }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        leadingContent = { TintedIcon(Icons.Filled.LocalGasStation, e.grade.badgeColor(), size = 40.dp) },
        headlineContent = {
            Text(
                stringResource(R.string.history_fill_headline, fmt.number(e.amount, 2), unit, stringResource(e.grade.labelRes())),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column {
                Text(
                    listOfNotNull(
                        stringResource(R.string.history_odometer, fmt.integer(e.odometerKm)),
                        e.stationName,
                    ).joinToString(" · "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                item.kmSincePrevious?.takeIf { it > 0 }?.let {
                    PillBadge(stringResource(R.string.history_km_since, fmt.integer(it)), MaterialTheme.colorScheme.primary, Modifier.padding(top = 4.dp))
                }
                val flags = listOfNotNull(
                    if (!e.isFull) stringResource(R.string.history_partial) else null,
                    if (e.missedPrevious) stringResource(R.string.history_missed) else null,
                )
                if (flags.isNotEmpty()) {
                    Text(flags.joinToString(" · "), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        trailingContent = { if (total != null) Text(fmt.aed(total), style = MaterialTheme.typography.titleMedium, maxLines = 1) },
    )
}

@Composable
private fun ExpenseRow(item: TimelineItem.Cost, fmt: UiFormatter, onClick: () -> Unit) {
    val x = item.expense
    val title = x.title?.takeIf { it.isNotBlank() }
        ?: x.customCategory?.takeIf { it.isNotBlank() }
        ?: stringResource(x.category.labelRes())
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        leadingContent = { CategoryIcon(x.category, size = 40.dp) },
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(stringResource(x.category.labelRes()), maxLines = 1) },
        trailingContent = {
            Text(
                if (x.isIncome) stringResource(R.string.history_income, fmt.aed(x.amountAed)) else fmt.aed(x.amountAed),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                color = if (x.isIncome) ae.sayyara.app.ui.theme.TrendDownGreen else MaterialTheme.colorScheme.onSurface,
            )
        },
    )
}

