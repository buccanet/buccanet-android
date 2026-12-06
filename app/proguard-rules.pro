# R8 rules of the release build, beside proguard-android-optimize.txt.

# The core's Kotlin bindings (app/src/main/generated, made by UniFFI) reach the Rust library through JNA. JNA binds
# each native function to the method of the same name, reads each Structure's fields in the order its FieldOrder
# annotation gives, and calls the callback interfaces back from Rust. Its native dispatch library finds JNA's own
# classes by name.
-keep class com.sun.jna.** { *; }
-keep class uniffi.buccanet_ffi.** { *; }
-keepattributes RuntimeVisibleAnnotations

# JNA names desktop classes Android lacks, on paths the app never takes.
-dontwarn java.awt.**
