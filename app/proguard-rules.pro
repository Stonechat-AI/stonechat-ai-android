# Keep kotlinx.serialization generated serializers for models persisted in Room/DataStore.
-keepclassmembers class com.example.stonechat_ai.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.stonechat_ai.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn org.slf4j.**
