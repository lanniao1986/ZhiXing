# 知行 R8 混淆规则（阶段十三 · 发布包启用）
# 保留行号与注解，便于崩溃堆栈还原
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,Exceptions
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room 实体 / 投影数据类（字段名与构造器通过生成的 DAO 代码访问，保守保留）
-keep class com.zhixing.app.core.model.** { *; }

# Hilt / AndroidX / Kotlin 协程由各库自带的 consumer rules 处理，这里不再额外 keep
