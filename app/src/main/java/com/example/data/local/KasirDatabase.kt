package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        CustomerEntity::class,
        ProductEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        CashFlowEntity::class,
        StoreSettingsEntity::class,
        SupplierEntity::class,
        StockMovementEntity::class,
        StockOpnameEntity::class,
        ProductDiscountEntity::class,
        ActivityLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class KasirDatabase : RoomDatabase() {
    abstract fun kasirDao(): KasirDao

    companion object {
        @Volatile
        private var INSTANCE: KasirDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE store_settings ADD COLUMN serviceFeeEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN serviceFeeName TEXT NOT NULL DEFAULT 'Biaya Layanan'")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN serviceFeeType TEXT NOT NULL DEFAULT 'NOMINAL'")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN serviceFeeValue INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN taxEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN taxName TEXT NOT NULL DEFAULT 'Pajak'")
                db.execSQL("ALTER TABLE store_settings ADD COLUMN taxPercent REAL NOT NULL DEFAULT 0.0")
            }
        }

        fun getInstance(context: Context): KasirDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasirDatabase::class.java,
                    "kasir_ku_cache.db"
                ).addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
