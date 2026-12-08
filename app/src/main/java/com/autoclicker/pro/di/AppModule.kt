package com.autoclicker.pro.di

import android.content.Context
import androidx.room.Room
import com.autoclicker.pro.data.AppDatabase
import com.autoclicker.pro.data.ScriptDao
import com.autoclicker.pro.data.ScriptRepository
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
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "auto_clicker_pro.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideScriptDao(db: AppDatabase): ScriptDao = db.scriptDao()

    @Provides
    @Singleton
    fun provideScriptRepository(dao: ScriptDao, @ApplicationContext context: Context): ScriptRepository =
        ScriptRepository(dao, context)
}
