# Keep kotlinx.serialization & Supabase DTO models for future R8 release minification
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class edu.shoolini.ysaicds.vault.core.model.**$$serializer { *; }
-keepclassmembers class edu.shoolini.ysaicds.vault.core.model.** {
    *** Companion;
}
