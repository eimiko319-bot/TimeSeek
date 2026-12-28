# Keep Compose and Media3 runtime internals safe under R8
-keepattributes Signature, InnerClasses, EnclosingMethod

# Strip debug/verbose Log calls in release builds to avoid leaking any info
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
