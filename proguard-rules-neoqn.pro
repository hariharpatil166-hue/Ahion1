# Keep QuickNovel / NeoQN host shim classes so unmodified NeoQN_Providers.apk
# can resolve them via PathClassLoader in release builds.
-keep class com.lagradost.quicknovel.** { *; }
-keep class com.lagradost.nicehttp.** { *; }
-keep class com.fasterxml.jackson.** { *; }
