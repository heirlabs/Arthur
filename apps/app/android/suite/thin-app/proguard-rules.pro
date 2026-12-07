-keep class es.heir.phone.thinapp.** { *; }
-keep class es.heir.phone.runtime.** { *; }
-keep class es.heir.phone.ipc.** { *; }
-keepclassmembers class * extends com.getcapacitor.Plugin {
    @com.getcapacitor.PluginMethod <methods>;
}
