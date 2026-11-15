# API DTOs — Phase 3

CityDto, CitySearchResponseDto, ForecastResponseDto and DailyForecastDto describe
the iOS/Open-Meteo payload contract. @Serializable generates JSON serializers;
@SerialName maps snake_case API fields to Kotlin names.
Missing/null city results are valid. Daily arrays are required, while individual
weather values are nullable. Serialization annotations stay outside domain.
