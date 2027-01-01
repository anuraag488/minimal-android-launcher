# Add project specific ProGuard/R8 rules here.

# Preserve source file names and line numbers so exported crash & error logs stay readable.
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod

# Keep launcher entry points and system-bound services/receivers.
-keep class com.anu.launcher.MinimalLauncherApp { *; }
-keep class com.anu.launcher.MainActivity { *; }
-keep class com.anu.launcher.LauncherSettingsActivity { *; }
-keep class com.anu.launcher.service.LauncherNotificationListenerService { *; }
-keep class com.anu.launcher.service.LauncherAccessibilityService { *; }

# Keep custom AppWidgetHostView instantiated dynamically via AppWidgetHost.onCreateView.
-keep class com.anu.launcher.widget.LauncherAppWidgetHostView { *; }

