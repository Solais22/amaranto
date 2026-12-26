package com.amaranto.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.amaranto.data.documents.ContentStore
import com.amaranto.data.documents.DocumentRepository
import com.amaranto.data.documents.StoredDocumentRepository
import com.amaranto.data.documents.UserTemplates
import com.amaranto.data.documents.db.AmarantoDatabase
import com.amaranto.data.documents.db.RoomDocumentIndex
import com.amaranto.data.preferences.DataStorePreferencesRepository
import com.amaranto.data.preferences.PreferencesRepository
import com.amaranto.data.update.UpdateChecker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { context.preferencesDataStoreFile("ajustes") },
        )

    @Provides
    @Singleton
    fun provideUpdateChecker(): UpdateChecker = UpdateChecker()

    @Provides
    @Singleton
    fun providePreferencesRepository(store: DataStore<Preferences>): PreferencesRepository =
        DataStorePreferencesRepository(store)

    @Provides
    @Singleton
    fun provideUserTemplates(@ApplicationContext context: Context): UserTemplates =
        UserTemplates(File(context.filesDir, "plantillas"))

    @Provides
    @Singleton
    fun provideDocumentRepository(@ApplicationContext context: Context): DocumentRepository {
        val file = context.getDatabasePath("documentos.db")
        // El controlador de Android no crea la carpeta de las bases de datos.
        file.parentFile?.mkdirs()
        val database = Room.databaseBuilder<AmarantoDatabase>(context, file.absolutePath)
            .setDriver(AndroidSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        return StoredDocumentRepository(
            index = RoomDocumentIndex(database.documents()),
            store = ContentStore(File(context.filesDir, "documentos")),
        )
    }
}
