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
