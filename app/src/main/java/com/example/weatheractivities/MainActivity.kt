package com.example.weatheractivities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.weatheractivities.presentation.WeatherActivitiesApp
import com.example.weatheractivities.presentation.theme.WeatherActivitiesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeatherActivitiesTheme {
                WeatherActivitiesApp(container = (application as WeatherActivitiesApplication).container)
            }
        }
    }
}
