package ir.smsguard.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ir.smsguard.core.common.ApplicationScope
import ir.smsguard.core.common.DefaultDispatcher
import ir.smsguard.core.common.IoDispatcher
import ir.smsguard.core.common.SystemTimeProvider
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.database.DatabaseMigrations
import ir.smsguard.core.database.SmsGuardDatabase
import ir.smsguard.core.datastore.SettingsDataStore
import ir.smsguard.data.repositories.MessageRepositoryImpl
import ir.smsguard.data.repositories.RuleRepositoryImpl
import ir.smsguard.data.repositories.SenderRepositoryImpl
import ir.smsguard.data.repositories.StatisticsRepositoryImpl
import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.repositories.StatisticsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataProvidesModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): SmsGuardDatabase =
        Room.databaseBuilder(context, SmsGuardDatabase::class.java, SmsGuardDatabase.NAME)
            .addMigrations(*DatabaseMigrations.ALL)
            .build()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context, @IoDispatcher io: CoroutineDispatcher): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(io + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile("settings") },
        )

    @Provides
    @Singleton
    fun engine(): SpamDetectionEngine = SpamDetectionEngine()

    @Provides
    @Singleton
    fun timeProvider(): TimeProvider = SystemTimeProvider()

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    @ApplicationScope
    fun appScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcher)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindsModule {
    @Binds abstract fun settings(impl: SettingsDataStore): SettingsRepository
    @Binds abstract fun messages(impl: MessageRepositoryImpl): MessageRepository
    @Binds abstract fun senders(impl: SenderRepositoryImpl): SenderRepository
    @Binds abstract fun rules(impl: RuleRepositoryImpl): RuleRepository
    @Binds abstract fun statistics(impl: StatisticsRepositoryImpl): StatisticsRepository
}
