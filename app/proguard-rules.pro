-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-keep class com.example.sonicdialer.data.local.** { *; }
-keep class com.example.sonicdialer.telecom.** { *; }
-dontwarn android.telecom.**
