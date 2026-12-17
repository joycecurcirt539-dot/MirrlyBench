package com.mirrly.bench.core

object NativeBenchBridge {
    @Volatile
    private var loaded: Boolean = false

    @Volatile
    var loadError: String? = null
        private set

    init {
        try {
            System.loadLibrary("mirrlybench_jni")
            loaded = true
        } catch (t: Throwable) {
            loadError = t.message ?: t.javaClass.simpleName
            loaded = false
        }
    }

    fun isAvailable(): Boolean = loaded

    fun inspectBinary(path: String): String {
        if (!loaded) return """{"ok":false,"error":"JNI not loaded"}"""
        return nativeInspectBinary(path)
    }

    fun extractEnginesFromApk(apkPath: String, outDir: String, abi: String = "arm64-v8a"): String {
        if (!loaded) return """{"ok":false,"error":"JNI not loaded"}"""
        return nativeExtractEnginesFromApk(apkPath, outDir, abi)
    }

    fun readHardwareSnapshot(): String {
        if (!loaded) return "{}"
        return nativeReadHardwareSnapshot()
    }

    fun getCoreInfo(): String {
        if (!loaded) return "{}"
        return nativeGetCoreInfo()
    }

    fun probeCliHelp(path: String): String {
        if (!loaded) return """{"ok":false,"exit_code":-1,"output":"JNI not loaded"}"""
        return nativeProbeCliHelp(path)
    }

    private external fun nativeInspectBinary(path: String): String
    private external fun nativeExtractEnginesFromApk(apkPath: String, outDir: String, abi: String): String
    private external fun nativeReadHardwareSnapshot(): String
    private external fun nativeGetCoreInfo(): String
    private external fun nativeProbeCliHelp(path: String): String
}
