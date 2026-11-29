# JNI 绑定的类与方法名不能改
-keep class com.wangzhenhua.pbvault.Vault { *; }
# 清单里声明的组件不能改
-keep class com.wangzhenhua.pbvault.MainActivity { *; }
-keepattributes *Annotation*
-dontwarn **
-allowaccessmodification
-repackageclasses ''
# 去掉调试信息与行号
-renamesourcefileattribute PB
