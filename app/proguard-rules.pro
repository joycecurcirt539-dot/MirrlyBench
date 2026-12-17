-keep class com.mirrly.bench.core.NativeBenchBridge { *; }
-keepclasseswithmembers class * {
    native <methods>;
}
