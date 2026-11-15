package com.example.weatheractivities.presentation.citysearch

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.weatheractivities.R
import com.example.weatheractivities.domain.model.City

object CitySearchTags {
    const val SCREEN = "citySearch.screen"
    const val INPUT = "citySearch.input"
    const val SEARCH_BUTTON = "citySearch.searchButton"
    const val RESULTS_LIST = "citySearch.resultsList"
    const val LOADING = "citySearch.loading"
    const val IDLE = "citySearch.idle"
    const val EMPTY = "citySearch.empty"
    const val ERROR = "citySearch.error"
    fun city(id: Int): String = "citySearch.city.$id"
}

@Composable
fun CitySearchScreen(
    state: CitySearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onCitySelected: (City) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val submit = {
        if (state.canSearch) {
            focusManager.clearFocus()
            onSearch()
        }
    }

    // One scroll container keeps both controls and results reachable on short screens or with the IME open.
    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding().clipToBounds().testTag(
            if (state.status is CitySearchStatus.Results) CitySearchTags.RESULTS_LIST else CitySearchTags.SCREEN,
        ),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
    ) {
        item(key = "searchForm") {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.padding(top = 16.dp, bottom = 20.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.fillMaxWidth().testTag(CitySearchTags.INPUT),
                    label = { Text(stringResource(R.string.city_search_label)) },
                    placeholder = { Text(stringResource(R.string.city_search_placeholder)) },
                    supportingText = { Text(stringResource(R.string.city_search_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = submit,
                    enabled = state.canSearch,
                    modifier = Modifier.fillMaxWidth().testTag(CitySearchTags.SEARCH_BUTTON),
                ) {
                    Text(stringResource(R.string.city_search_action))
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        when (val status = state.status) {
            CitySearchStatus.Idle -> item(key = "status") {
                SearchMessage(
                    stringResource(R.string.city_search_idle_title),
                    stringResource(R.string.city_search_idle_message),
                    CitySearchTags.IDLE,
                )
            }
            CitySearchStatus.Loading -> item(key = "status") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                        .testTag(CitySearchTags.LOADING)
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Text(stringResource(R.string.city_search_loading))
                }
            }
            is CitySearchStatus.Results -> {
                // ID plus position also permits duplicate API results without a duplicate-key crash.
                itemsIndexed(status.cities, key = { index, row -> "${row.id}:$index" }) { _, row ->
                    val selectLabel = stringResource(R.string.city_search_select, row.title)
                    ListItem(
                        headlineContent = { Text(row.title) },
                        supportingContent = row.subtitle.takeIf { it.isNotEmpty() }?.let { subtitle ->
                            { Text(subtitle) }
                        },
                        modifier = Modifier.fillMaxWidth()
                            .testTag(CitySearchTags.city(row.id))
                            .clickable(role = Role.Button, onClickLabel = selectLabel) { onCitySelected(row.city) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            CitySearchStatus.Empty -> item(key = "status") {
                SearchMessage(
                    stringResource(R.string.city_search_empty_title),
                    stringResource(R.string.city_search_empty_message),
                    CitySearchTags.EMPTY,
                )
            }
            is CitySearchStatus.Error -> item(key = "status") {
                SearchMessage(
                    stringResource(R.string.city_search_error_title),
                    status.message ?: stringResource(R.string.city_search_error_message),
                    CitySearchTags.ERROR,
                )
            }
        }
    }
}

@Composable
private fun SearchMessage(title: String, message: String, tag: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().testTag(tag)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
