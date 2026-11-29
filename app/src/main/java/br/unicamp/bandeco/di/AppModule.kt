package br.unicamp.bandeco.di

import android.content.Context
import androidx.room.Room
import br.unicamp.bandeco.core.security.CredencialStore
import br.unicamp.bandeco.data.local.BandecoDatabase
import br.unicamp.bandeco.data.local.CardapioDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BandecoDatabase =
        Room.databaseBuilder(context, BandecoDatabase::class.java, "bandeco.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideCardapioDao(database: BandecoDatabase): CardapioDao = database.cardapioDao()

    @Provides
    @Singleton
    fun provideCredencialStore(@ApplicationContext context: Context): CredencialStore =
        CredencialStore(context)
}
