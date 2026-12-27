# Keep Jetpack Compose and AndroidX runtime classes safe when minify is enabled
-keepattributes *Annotation*
-dontwarn androidx.compose.**
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}
