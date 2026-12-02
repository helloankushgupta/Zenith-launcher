-keep class com.example.tvoslauncher.** { *; }
-keepclassmembers class * extends android.app.Activity {
    public void *(android.view.View);
}
