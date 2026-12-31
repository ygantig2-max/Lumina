# ProGuard / R8 rules for Lumina EPUB Reader
-keep class com.lumina.reader.epub.model.** { *; }

# Keep enums parsed via valueOf() from DataStore / Room
-keepclassmembers enum com.lumina.reader.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Jsoup safe rules
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
