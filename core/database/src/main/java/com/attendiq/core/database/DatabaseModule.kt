package com.attendiq.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AttendIQDatabase =
        Room.databaseBuilder(
            context,
            AttendIQDatabase::class.java,
            AttendIQDatabase.DB_NAME
        )
            .addMigrations(
                AttendIQDatabase.MIGRATION_1_2,
                AttendIQDatabase.MIGRATION_2_3,
                AttendIQDatabase.MIGRATION_3_4
            )
            .build()

    @Provides fun provideProfileDao(db: AttendIQDatabase): ProfileDao = db.profileDao()
    @Provides fun provideCatalogDao(db: AttendIQDatabase): CatalogDao = db.catalogDao()
    @Provides fun provideLectureDao(db: AttendIQDatabase): LectureDao = db.lectureDao()
    @Provides fun provideNotesDao(db: AttendIQDatabase): NotesDao = db.notesDao()
    @Provides fun provideProductivityDao(db: AttendIQDatabase): ProductivityDao = db.productivityDao()
    @Provides fun provideCommunityNotesDao(db: AttendIQDatabase): CommunityNotesDao = db.communityNotesDao()
    @Provides fun provideAdvancedFeaturesDao(db: AttendIQDatabase): AdvancedFeaturesDao = db.advancedFeaturesDao()
}
