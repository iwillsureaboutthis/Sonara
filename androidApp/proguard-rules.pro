# Preserve retrace and source-context metadata. Libraries provide their own
# consumer rules; app code is referenced directly or rooted by the manifest.
-keepattributes SourceFile,LineNumberTable

# Keep real class and method names so user-submitted crash reports are readable
# without the private R8 mapping. Shrinking and optimization stay enabled.
-dontobfuscate

# Ktor's optional IntelliJ debugger detector references desktop-only JMX APIs.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean

# Ktor 3.6.0's unused named-module loader and receive(KClass) overload.
# Keep this list narrow so new reflection helper classes fail the release build.
-dontwarn kotlin.reflect.full.KCallables
-dontwarn kotlin.reflect.full.KClasses
-dontwarn kotlin.reflect.full.KClassifiers
-dontwarn kotlin.reflect.jvm.ReflectJvmMapping

# ScrobbleManager uses coroutine lambdas that R8 may strip as unreachable.
-keep class com.sonara.shared.scrobble.ScrobbleManager$** { *; }

# PrivilegedInstaller reaches Shizuku's private newProcess through reflection.
# Shizuku is a standard-flavor dependency, so the foss release has neither class:
# dontwarn both the kept class and the return type named in its member descriptor,
# or foss R8 fails on the missing ShizukuRemoteProcess. In standard both are present,
# so the dontwarns are no-ops and the keep stops shrinking removing newProcess.
-dontwarn rikka.shizuku.Shizuku
-dontwarn rikka.shizuku.ShizukuRemoteProcess
-keepclassmembers class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}

# Listen Together protobuf-lite messages resolve generated fields reflectively.
# The generated package is com.metrolist.music.listentogether.proto (the metroproto
# schema's java_package; MessageCodec imports Listentogether from there) — it is not
# rebranded to com.sonara. Also shipped as a consumer rule in the listenTogetherProto
# jar; repeated here so the Android release keep does not depend on jar rule extraction.
-keepclassmembers class com.metrolist.music.listentogether.proto.** extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

# BeatWeave's own ONNX backend stays unused; Mix runs MixBeatModel instead.
-dontwarn ai.onnxruntime.**

# Inlined into toCanonicalHost, OkHttp's IDNA table lookup crashes in ART's JIT code on some phones
# while a URL is parsed. Keeping the class whole leaves the lookup in methods of its own.
-keep,allowshrinking,allowobfuscation class okhttp3.internal.idn.** { *; }
