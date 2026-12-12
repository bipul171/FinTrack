package com.bipul.fintrack.di

import android.content.Context
import androidx.room.Room
import com.bipul.fintrack.data.local.dao.BudgetDao
import com.bipul.fintrack.data.local.dao.CategoryDao
import com.bipul.fintrack.data.local.dao.RecurringBillDao
import com.bipul.fintrack.data.local.dao.TransactionDao
import com.bipul.fintrack.data.local.dao.UserDao
import com.bipul.fintrack.data.local.database.FinTrackDatabase
import com.bipul.fintrack.data.local.database.MIGRATION_4_5
import com.bipul.fintrack.data.local.database.MIGRATION_5_6
import com.bipul.fintrack.data.local.database.MIGRATION_6_7
import com.bipul.fintrack.data.local.database.MIGRATION_7_8
import com.bipul.fintrack.data.local.database.MIGRATION_8_9
import com.bipul.fintrack.data.local.database.MIGRATION_9_10
import com.bipul.fintrack.data.local.database.MIGRATION_10_11
import com.bipul.fintrack.data.local.database.MIGRATION_11_12
import com.bipul.fintrack.data.local.database.MIGRATION_12_13
import com.bipul.fintrack.data.local.session.SessionManager
import com.bipul.fintrack.data.repository.BudgetRepository
import com.bipul.fintrack.data.repository.CategoryRepository
import com.bipul.fintrack.data.repository.TransactionRepository
import com.bipul.fintrack.data.repository.UserRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    // DATABASE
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
            .addMigrations(
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13
            )
            .build()
    }

    // TRANSACTION DAO
    @Provides
    fun provideTransactionDao(
        database: FinTrackDatabase
    ): TransactionDao {
        return database.transactionDao()
    }

    // CATEGORY DAO
    @Provides
    fun provideCategoryDao(
        database: FinTrackDatabase
    ): CategoryDao {
        return database.categoryDao()
    }

    // BUDGET DAO
    @Provides
    fun provideBudgetDao(
        database: FinTrackDatabase
    ): BudgetDao {
        return database.budgetDao()
    }

    // USER DAO
    @Provides
    fun provideUserDao(
        database: FinTrackDatabase
    ): UserDao {
        return database.userDao()
    }

    // RECURRING BILL DAO
    @Provides
    fun provideRecurringBillDao(
        database: FinTrackDatabase
    ): RecurringBillDao {
        return database.recurringBillDao()
    }

    // TRANSACTION REPOSITORY
    @Provides
    @Singleton
    fun provideTransactionRepository(
        transactionDao: TransactionDao,
        sessionManager: SessionManager
    ): TransactionRepository {
        return TransactionRepository(
            transactionDao,
            sessionManager
        )
    }

    // BUDGET REPOSITORY
    @Provides
    @Singleton
    fun provideBudgetRepository(
        budgetDao: BudgetDao,
        sessionManager: SessionManager
    ): BudgetRepository {
        return BudgetRepository(
            budgetDao,
            sessionManager
        )
    }

    // CATEGORY REPOSITORY
    @Provides
    @Singleton
    fun provideCategoryRepository(
        categoryDao: CategoryDao,
        sessionManager: SessionManager,
        firebaseAuthRepository: com.bipul.fintrack.data.repository.FirebaseAuthRepository,
        @ApplicationContext appContext: Context
    ): CategoryRepository {
        return CategoryRepository(
            categoryDao,
            sessionManager,
            firebaseAuthRepository,
            appContext
        )
    }

    // USER REPOSITORY
    @Provides
    fun provideUserRepository(
        userDao: UserDao
    ): UserRepository {
        return UserRepository(userDao)
    }
}
