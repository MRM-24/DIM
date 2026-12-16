# Keep Android manifest components & public constructors
-keep class com.dim.android.DimApp { *; }
-keep class com.dim.android.MainActivity { *; }
-keep class com.dim.android.service.** { *; }
-keep class com.dim.android.firewall.service.** { *; }
-keep class com.dim.android.firewall.receiver.** { *; }
-keep class com.dim.android.studio.service.** { *; }
-keep class com.dim.android.studio.model.** { *; }
-keep class com.dim.android.market.model.** { *; }
-keep class com.dim.android.notes.model.** { *; }
-keep class com.dim.android.news.model.** { *; }
-keep class com.dim.android.radar.model.** { *; }
-keep class com.dim.android.freebies.model.** { *; }
-keep class com.dim.android.backup.** { *; }
-keep class com.dim.android.expense.** { *; }
-keep class com.dim.android.handsfree.** { *; }

# Keep @Serializable data classes, serializers, and companions intact under R8
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep,includedescriptorclasses class com.dim.android.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.dim.android.** { *; }
-keep class com.dim.android.data.VoiceTrigger { *; }
-keep class com.dim.android.data.TriggerActionType { *; }
-keep class com.dim.android.data.TriggerMatchMode { *; }
-keep class com.dim.android.data.FrictionResetCycle { *; }
-keep class com.dim.android.data.AppFrictionStats { *; }
-keep class com.dim.android.data.FrictionWellbeingState { *; }
-keep class com.dim.android.data.DailyAppUsageSnapshot { *; }
-keep class com.dim.android.gemini.DiarizedTurn { *; }
-keep class com.dim.android.gemini.DiarizedTranscriptResult { *; }
-keepclassmembers class com.dim.android.** {
    *** Companion;
}
-keepclasseswithmembers class com.dim.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Kotlin Coroutines internal fields used by atomic updaters
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# OkHttp / Okio optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
