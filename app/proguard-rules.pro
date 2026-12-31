# Optional compression codecs referenced by Apache Commons Compress (not bundled)
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.apache.commons.compress.compressors.zstandard.**
-dontwarn org.apache.commons.compress.compressors.brotli.**

# Preserve zip4j & commons-compress archive headers/enums if accessed reflectively
-keep class net.lingala.zip4j.model.** { *; }
-keep class org.apache.commons.compress.archivers.** { *; }

# Keep ArchiveCreator optional Class.forName check quiet
-dontwarn org.tukaani.xz.**

# APK Signer, DEX/Baksmali, Network & Shizuku rules
-dontwarn com.android.apksig.**
-keep class com.android.apksig.** { *; }

-dontwarn com.android.tools.smali.**
-keep class com.android.tools.smali.** { *; }
-dontwarn org.jf.**
-dontwarn com.google.common.**

-dontwarn org.apache.commons.net.**
-keep class org.apache.commons.net.** { *; }

-dontwarn com.jcraft.jsch.**
-keep class com.jcraft.jsch.** { *; }

-dontwarn com.hierynomus.**
-keep class com.hierynomus.** { *; }
-dontwarn org.bouncycastle.**
-keep class org.bouncycastle.jce.provider.** { *; }
-dontwarn javax.naming.**
-dontwarn java.lang.management.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.el.**
-dontwarn net.engio.mbassy.**
-keep class net.engio.mbassy.** { *; }

-dontwarn rikka.shizuku.**
-keep class rikka.shizuku.** { *; }
-dontwarn com.caverock.androidsvg.**
-keep class com.caverock.androidsvg.** { *; }

# Stage 2: Smali assembler (ANTLR), Lottie, Junrar
-dontwarn org.antlr.**
-keep class org.antlr.** { *; }
-dontwarn com.airbnb.lottie.**
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.github.junrar.**
-keep class com.github.junrar.** { *; }
-dontwarn javax.imageio.**
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn org.stringtemplate.v4.gui.**

