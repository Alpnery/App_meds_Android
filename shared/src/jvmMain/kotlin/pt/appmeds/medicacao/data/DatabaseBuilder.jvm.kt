package pt.appmeds.medicacao.data

import androidx.room.Room
import java.io.File

/** Base de dados no disco, para a futura versão desktop (Mac). */
fun createDatabase(): AppDatabase {
    val dir = File(System.getProperty("user.home"), ".appmeds").apply { mkdirs() }
    return Room.databaseBuilder<AppDatabase>(name = File(dir, DATABASE_NAME).absolutePath).buildApp()
}

/** Base de dados em memória, usada nos testes. */
fun createInMemoryDatabase(): AppDatabase =
    Room.inMemoryDatabaseBuilder<AppDatabase>().buildApp()
