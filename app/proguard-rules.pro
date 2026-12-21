# Vector finds the entry class by name.
-keep class dev.module.Main { <init>(); }
-dontwarn io.github.libxposed.annotation.**
# Keeps stack traces in the log readable: optimizing merges classes and loses line numbers.
-dontobfuscate
-dontoptimize
-keepattributes SourceFile,LineNumberTable
