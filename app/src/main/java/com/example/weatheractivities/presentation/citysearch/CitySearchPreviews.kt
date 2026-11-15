package com.example.weatheractivities.presentation.citysearch

import android.content.res.Configuration
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.tooling.preview.Preview
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme

@Preview(name = "Initial - light", showBackground = true)
@Preview(name = "Initial - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun InitialPreview() = SearchPreview(CitySearchUiState())

@Preview(name = "Results - light", showBackground = true)
@Preview(name = "Results - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultsPreview() = SearchPreview(CitySearchUiState(
    query = "London",
    status = CitySearchStatus.Results(listOf(
        CityRowUiModel(City(2643743, "London", "United Kingdom", "England", 51.5085, -0.1257, "Europe/London")),
        CityRowUiModel(City(6058560, "London", "Canada", "Ontario", 42.9849, -81.2453, "America/Toronto")),
    )),
))

@Preview(name = "Empty - light", showBackground = true)
@Preview(name = "Empty - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyPreview() = SearchPreview(CitySearchUiState("UnknownCity", CitySearchStatus.Empty))

@Preview(name = "Error - light", showBackground = true)
@Preview(name = "Error - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorPreview() = SearchPreview(CitySearchUiState("London", CitySearchStatus.Error(null)))

@Composable
private fun SearchPreview(state: CitySearchUiState) {
    WeatherActivitiesTheme {
        Scaffold { padding ->
            CitySearchScreen(state, {}, {}, {}, Modifier.padding(padding))
        }
    }
}
