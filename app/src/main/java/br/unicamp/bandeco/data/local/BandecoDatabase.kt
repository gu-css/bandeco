package br.unicamp.bandeco.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RefeicaoEntity::class, InfoCardapioEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class BandecoDatabase : RoomDatabase() {
    abstract fun cardapioDao(): CardapioDao
}
