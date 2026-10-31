package com.bipul.fintrack.di

import android.content.Context
import androidx.room.Room
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.repository.BudgetRepository
import com.bipul.fintrack.data.repository.CategoryRepository
import com.bipul.fintrack.data.repository.TransactionRepository
import com.bipul.fintrack.data.repository.UserRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import com.bipul.fintrack.data.local.database.MIGRATION_4_5
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFinTrackDatabase(
        @ApplicationContext context: Context
    ): FinTrackDatabase {
        return Room.databaseBuilder(
            context,
            FinTrackDatabase::class.java,
            "fintrack_database"
        )
            .addMigrations(MIGRATION_4_5)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideTransactionDao(
        database: FinTrackDatabase
    ): TransactionDao {
        return database.transactionDao()
    }

    @Provides
    fun provideCategoryDao(
        database: FinTrackDatabase
    ): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    fun provideBudgetDao(
        database: FinTrackDatabase
    ): BudgetDao {
        return database.budgetDao()
    }

    @Provides
    fun provideUserDao(
        database: FinTrackDatabase
    ): UserDao {
        return database.userDao()
    }

    @Provides
    fun provideTransactionRepository(
        transactionDao: TransactionDao
    ): TransactionRepository {
        return TransactionRepository(transactionDao)
    }

    @Provides
    fun provideCategoryRepository(
        categoryDao: CategoryDao
    ): CategoryRepository {
        return CategoryRepository(categoryDao)
    }

    @Provides
    fun provideBudgetRepository(
        budgetDao: BudgetDao
    ): BudgetRepository {
        return BudgetRepository(budgetDao)
    }

    @Provides
    fun provideUserRepository(
        userDao: UserDao
    ): UserRepository {
        return UserRepository(userDao)
    }
}