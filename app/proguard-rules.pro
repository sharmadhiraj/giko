# Started by name from the shell, outside the app process.
-keep class com.sharmadhiraj.giko.helper.HelperMain { public static void main(java.lang.String[]); }
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
# Its fields are read by name from native code.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class io.github.muntashirakon.** { *; }
-dontwarn io.github.muntashirakon.**
