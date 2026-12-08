-keep class com.vivek.recordflow.data.local.** { *; }
-keepattributes *Annotation*

# pdfbox-android optional dependencies not bundled on Android
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn org.apache.commons.logging.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
