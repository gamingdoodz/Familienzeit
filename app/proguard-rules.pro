# Regeln für R8 (verkleinerte Release-App).

# WorkManager (Abgleich und Nachsehen im Hintergrund) legt seine Room-Datenbank per Reflexion an.
# Ohne diese Regel stürzt die Release-App beim Start ab (NoSuchMethodException WorkDatabase_Impl.<init>).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
# Hintergrund-Arbeiten werden über ihren Klassennamen gestartet
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
