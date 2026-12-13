# LibretroDroid 0.13.2 accesses these Kotlin members by name from its native library.
-keepclassmembers class com.swordfish.libretrodroid.GLRetroView {
    void refreshAspectRatio();
    void sendRumbleEvent(int,float,float);
}
-keep class com.swordfish.libretrodroid.GLRetroShader { <fields>; }
-keep class com.swordfish.libretrodroid.RetroException { <init>(int); }
-keep class com.swordfish.libretrodroid.Controller { <init>(); <fields>; }
-keep class com.swordfish.libretrodroid.Variable { <init>(); <fields>; }
-keepclassmembers class com.swordfish.libretrodroid.ImmersiveMode { <fields>; }
-keep class com.swordfish.libretrodroid.DetachedVirtualFile {
    java.lang.String getVirtualPath();
    int getFileDescriptor();
}

# Anotaciones estáticas opcionales del analizador Error Prone usadas en Tink.
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-keep class dev.lockemon.game.SwitchService { native <methods>; }
-keep class dev.lockemon.game.SwitchGraphics { native <methods>; }
