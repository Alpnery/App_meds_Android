package pt.appmeds.medicacao.data

import android.content.Context
import androidx.room.Room

fun createDatabase(context: Context): AppDatabase {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AppDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_NAME).absolutePath,
    ).buildApp()
}
