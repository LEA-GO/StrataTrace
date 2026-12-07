# Retrofit model metadata
-keepattributes Signature
-keepattributes *Annotation*

# Keep domain DTO field names when Gson is used.
-keep class za.co.stratatrace.mobile.data.remote.dto.** { *; }

# Keep Open-Meteo weather API interface and response models for Retrofit/Gson.
-keep class za.co.stratatrace.mobile.data.remote.weather.** { *; }
