# PJSIP (SWIG). O código nativo só entra no Java por:
#  - pjsua2JNI (métodos nativos + SwigDirector_* chamados pelo C++ por nome);
#  - PjCamera*/PjCameraInfo* (procurados por nome no android_dev.c).
# O resto é Java comum: o R8 remove o que o app não usa.
-keep class org.pjsip.pjsua2.pjsua2JNI { *; }
-keep class org.pjsip.PjCamera* { *; }
-keepclasseswithmembernames,includedescriptorclasses class org.pjsip.** { native <methods>; }
-keepclassmembers class org.pjsip.pjsua2.** { long swigCPtr; boolean swigCMemOwn; protected void swigDirectorDisconnect(); }
# Directors do SWIG: o C++ verifica por NOME/ASSINATURA quais callbacks Java existem
# (Endpoint.onNat*, Account.onRegState, Call.onCallState, LogWriter.write...).
-keepclassmembers,includedescriptorclasses class org.pjsip.pjsua2.** {
    public *** on*(...);
    public *** write(...);
    public *** execute(...);
    public *** match(...);
}
-dontwarn org.pjsip.**

# Motor PJSIP é carregado por reflexão (só existe quando a biblioteca foi compilada).
-keep class br.com.accesscontrol.sip.pjsip.PjsipEngine { <init>(...); }

# Logs de depuração/informação removidos do release (nunca vazam dados sensíveis).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
