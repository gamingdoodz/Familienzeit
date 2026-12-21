# Regeln für R8 (verkleinerte Release-App).

# WorkManager (Abgleich und Nachsehen im Hintergrund) legt seine Room-Datenbank per Reflexion an.
# Ohne diese Regel stürzt die Release-App beim Start ab (NoSuchMethodException WorkDatabase_Impl.<init>).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
# Hintergrund-Arbeiten werden über ihren Klassennamen gestartet
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Widgets: Glance startet Tipp-Aktionen (Blättern, Abhaken) über den Klassennamen
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }

# Spracherkennung ohne Google (Vosk): spricht die Bibliothek über JNA an, das Klassen und Felder per Name sucht
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-dontwarn java.awt.**
-dontwarn com.sun.jna.**

# Texterkennung (ONNX Runtime): der native Teil sucht Java-Klassen und Felder per Name
-keep class ai.onnxruntime.** { *; }
