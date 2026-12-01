# Launcher widgets and notification PendingIntents can retain serialized enums across upgrades.
-keep,allowoptimization enum de.jeisfeld.randomimage.widgets.GenericWidget$UpdateType { *; }
-keep,allowoptimization enum de.jeisfeld.randomimage.notifications.NotificationUtil$NotificationType { *; }

# Samsung firmware provides this class. SystemUtil.hasSamsungApi() gates S Pen setup.
-dontwarn com.samsung.android.feature.SemFloatingFeature

# PreferenceActivity loads header fragments by name and calls their public no-arg constructors.
-keep,allowoptimization class de.jeisfeld.randomimage.notifications.NotificationConfigurationFragment { public <init>(); }
-keep,allowoptimization class de.jeisfeld.randomimage.widgets.MiniWidgetConfigurationFragment { public <init>(); }
-keep,allowoptimization class de.jeisfeld.randomimage.widgets.ImageWidgetConfigurationFragment { public <init>(); }
-keep,allowoptimization class de.jeisfeld.randomimage.widgets.StackedImageWidgetConfigurationFragment { public <init>(); }
