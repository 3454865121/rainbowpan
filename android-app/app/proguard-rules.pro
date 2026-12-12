# 保留应用入口
-keep class cn.ju0.rainbowpan.MainActivity { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Kotlin 协程
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# Compose
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# 反射用到的数据类（如果后续加 JSON 自动解析）
-keep class cn.ju0.rainbowpan.data.** { *; }

# 输出 mapping，便于排查线上崩溃
-printmapping build/outputs/mapping/release/mapping.txt