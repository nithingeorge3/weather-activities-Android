package com.example.weatheractivities.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.weatheractivities.di.AppContainer
import com.example.weatheractivities.domain.model.City
import com.example.weatheractivities.presentation.citysearch.CitySearchRoute
import com.example.weatheractivities.presentation.recommendations.ActivityRecommendationsRoute
import com.example.weatheractivities.presentation.recommendations.RecommendationsDestination
import kotlinx.serialization.Serializable

@Serializable
private data object CitySearchDestination

@Composable
fun WeatherActivitiesApp(
    container: AppContainer,
    modifier: Modifier = Modifier,
    onCitySelected: (City) -> Unit = {},
) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = CitySearchDestination, modifier = modifier.fillMaxSize()) {
        composable<CitySearchDestination> {
            Scaffold { padding ->
                CitySearchRoute(
                    searchCities = container.searchCities,
                    modifier = Modifier.padding(padding),
                    onCitySelected = { city ->
                        onCitySelected(city)
                        navController.navigate(RecommendationsDestination.from(city)) { launchSingleTop = true }
                    },
                )
            }
        }
        composable<RecommendationsDestination> { entry ->
            ActivityRecommendationsRoute(
                city = entry.toRoute<RecommendationsDestination>().toCity(),
                useCase = container.getActivityRecommendations,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
