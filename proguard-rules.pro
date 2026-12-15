-keep class com.caprinelogic.talebound.MainKt {
    public static void main(java.lang.String[]);
}
-keepattributes SourceFile,LineNumberTable,*Annotation*,InnerClasses,EnclosingMethod,Signature

-keep class org.eclipse.swt.** { *; }
-dontwarn org.eclipse.swt.**
