# -------------------------------------------------------------------------
# R8/ProGuard 混淆配置文件
# -------------------------------------------------------------------------

# 基础全局设置 ---
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,*Annotation*

# 依赖注入 (Koin) ---
# 本项目使用 Koin 编译器插件（org.koin.plugin.module.dsl + @KoinApplication），
# 仅保留 @Module 类与注解构造函数并允许混淆以利 R8 裁剪。
-keep,allowobfuscation @org.koin.core.annotation.Module class * { *; }

-keepclassmembers,allowobfuscation class * {
    @org.koin.core.annotation.Single <init>(...);
    @org.koin.core.annotation.Factory <init>(...);
    @org.koin.core.annotation.KoinViewModel <init>(...);
    @org.koin.core.annotation.Named <init>(...);
}

# WebView JavascriptInterface ---
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# 网络库 (Ktor) ---
-dontwarn io.ktor.**

# 移除 Android 系统调试日志 (v/d/i/w) ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Wire Protobuf ---
# kotlinx.serialization 的 @Serializable / $$serializer 规则已由
# kotlinx-serialization-core-jvm consumer proguard 规则完整覆盖。
-keep,allowobfuscation class * implements com.squareup.wire.Message {
    <fields>;
    <methods>;
}
-keep,allowobfuscation class * implements com.squareup.wire.WireEnum { *; }
-keepclassmembers,allowobfuscation class * implements com.squareup.wire.Message {
    public static *** ADAPTER;
}
-keep,allowobfuscation class * extends com.squareup.wire.ProtoAdapter { *; }

# 数据库 ---
# Room / androidx.sqlite / ViewModel / AppWidgetProvider / WorkManager
# 均由各自 AAR 的 consumer proguard 规则或 Manifest 规则覆盖。
-dontwarn androidx.sqlite.**

# 支付宝 App 支付 SDK ---
-keep class com.alipay.android.app.IAlixPay { *; }
-keep class com.alipay.android.app.IAlixPay$Stub { *; }
-keep class com.alipay.android.app.IRemoteServiceCallback { *; }
-keep class com.alipay.android.app.IRemoteServiceCallback$Stub { *; }
-keep class com.alipay.sdk.app.PayTask { public *; }
-keep class com.alipay.sdk.app.AuthTask { public *; }
-keep class com.alipay.sdk.app.H5PayCallback { <fields>; <methods>; }
-keep class com.alipay.android.phone.mrpc.core.** { *; }
-keep class com.alipay.apmobilesecuritysdk.** { *; }
-keep class com.alipay.mobile.framework.service.annotation.** { *; }
-keep class com.alipay.mobilesecuritysdk.face.** { *; }
-keep class com.alipay.tscenter.biz.rpc.** { *; }
-keep class org.json.alipay.** { *; }
-keep class com.alipay.tscenter.** { *; }
-keep class com.ta.utdid2.** { *; }
-keep class com.ut.device.** { *; }
-dontwarn com.alipay.**
-dontwarn com.ta.utdid2.**
-dontwarn com.ut.device.**
