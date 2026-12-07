package za.co.stratatrace.mobile.data.remote.weather

import com.google.gson.annotations.SerializedName

data class WeatherResponseDto(
    val latitude: Double,
    val longitude: Double,
    val current: CurrentWeatherDto?
)

data class CurrentWeatherDto(
    val time: String,

    @SerializedName("temperature_2m")
    val temperatureC: Double,

    @SerializedName("relative_humidity_2m")
    val relativeHumidity: Int,

    @SerializedName("apparent_temperature")
    val apparentTemperatureC: Double,

    @SerializedName("weather_code")
    val weatherCode: Int,

    @SerializedName("wind_speed_10m")
    val windSpeedKmh: Double
)