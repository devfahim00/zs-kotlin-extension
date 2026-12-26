# Keep exactly the two things the app looks up across the class-loader
# boundary: your entry class and the plugin API interface. Everything else
# may be shrunk by R8.
-keep class com.devfahim00.zskotlin.demo.DemoPlugin { *; }
-keep class com.devfahim00.zerostream.api.** { *; }
-dontobfuscate
-dontwarn
