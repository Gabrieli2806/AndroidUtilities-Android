# Kadb reaches these by name: the platform's Conscrypt (TLS key export) and Bouncy Castle's algorithms.
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn com.android.org.conscrypt.**
-dontwarn org.apache.harmony.xnet.provider.jsse.**
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-dontwarn javax.naming.**
-dontwarn org.bouncycastle.**

# Shizuku loads it by name in a process of its own.
-keep class com.g2806.androidutilities.local.ShellService { *; }
