package com.example.weatheractivities.presentation.recommendations

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.weatheractivities.R

object RecommendationsTags {
    const val SCREEN = "activityRecommendations.screen"
    const val BACK = "activityRecommendations.backButton"
    const val REFRESH = "activityRecommendations.refreshButton"
    const val RETRY = "activityRecommendations.retryButton"
    const val LIST = "activityRecommendations.list"
    const val LOADING = "activityRecommendations.loading"
    const val REFRESHING = "activityRecommendations.refreshing"
    const val EMPTY = "activityRecommendations.empty"
    const val ERROR = "activityRecommendations.error"
    const val REFRESH_ERROR = "activityRecommendations.refreshError"
    const val DISMISS_ERROR = "activityRecommendations.dismissRefreshError"
    fun row(id: String): String = "activityRecommendations.row.$id"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityRecommendationsScreen(
    state: ActivityRecommendationsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onDismissRefreshError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize().testTag(RecommendationsTags.SCREEN),
        topBar = {
            TopAppBar(
                title = {
                    Text(state.city.name, modifier = Modifier.semantics { heading() },
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    TextButton(onClick = onBack, modifier = Modifier.testTag(RecommendationsTags.BACK)) {
                        Text(stringResource(R.string.recommendations_back))
                    }
                },
                actions = {
                    if (state.status is ActivityRecommendationsStatus.Results) {
                        TextButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing,
                            modifier = Modifier.testTag(RecommendationsTags.REFRESH),
                        ) { Text(stringResource(R.string.recommendations_refresh)) }
                    }
                },
            )
        },
    ) { padding ->
        when (val status = state.status) {
            ActivityRecommendationsStatus.Idle, ActivityRecommendationsStatus.Loading -> Column(
                Modifier.fillMaxSize().padding(padding).testTag(RecommendationsTags.LOADING)
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.recommendations_loading))
            }
            is ActivityRecommendationsStatus.Results -> {
                val pullState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = onRefresh,
                    state = pullState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullState,
                            isRefreshing = state.isRefreshing,
                            modifier = Modifier.align(Alignment.TopCenter).testTag(RecommendationsTags.REFRESHING),
                        )
                    },
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag(RecommendationsTags.LIST),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(status.rows, key = { it.id }) { RecommendationRow(it) }
                    }
                }
            }
            ActivityRecommendationsStatus.Empty -> RecommendationMessage(
                stringResource(R.string.recommendations_empty), null, RecommendationsTags.EMPTY, onRetry,
                Modifier.padding(padding),
            )
            is ActivityRecommendationsStatus.Error -> RecommendationMessage(
                stringResource(R.string.recommendations_error),
                status.message ?: stringResource(R.string.recommendations_error_message),
                RecommendationsTags.ERROR, onRetry, Modifier.padding(padding),
            )
        }
    }
    if (state.showRefreshError) {
        AlertDialog(
            onDismissRequest = onDismissRefreshError,
            modifier = Modifier.testTag(RecommendationsTags.REFRESH_ERROR),
            title = { Text(stringResource(R.string.recommendations_refresh_error)) },
            text = { Text(stringResource(R.string.recommendations_refresh_error_message)) },
            confirmButton = {
                TextButton(onClick = onDismissRefreshError, modifier = Modifier.testTag(RecommendationsTags.DISMISS_ERROR)) {
                    Text(stringResource(R.string.recommendations_ok))
                }
            },
        )
    }
}

@Composable
private fun RecommendationRow(row: ActivityRecommendationRowUiModel) {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEE d MMM") }
    val day = row.formattedDay(locale, pattern) ?: stringResource(R.string.recommendations_day_unavailable)
    Card(modifier = Modifier.fillMaxWidth().testTag(RecommendationsTags.row(row.id))
        .semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(row.titleRes), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.recommendations_score, row.recommendation.score),
                    style = MaterialTheme.typography.titleLarge)
            }
            Text(row.recommendation.explanation, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.recommendations_best_day, day), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecommendationMessage(
    title: String,
    message: String?,
    tag: String,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(24.dp).testTag(tag)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        item { Text(title, style = MaterialTheme.typography.titleLarge) }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        item {
            TextButton(onClick = onRetry, modifier = Modifier.testTag(RecommendationsTags.RETRY)) {
                Text(stringResource(R.string.recommendations_retry))
            }
        }
    }
}
