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
        ActivityLogEntity::class,
        TutupKasirEntity::class,
        PromoVoucherEntity::class,
        SalesReturnEntity::class,
        CustomItemHistoryEntity::class
    ],
    version = 9,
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

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN expiredDate TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tutup_kasir` (
                        `id` TEXT NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `waktu` TEXT NOT NULL,
                        `kasir` TEXT NOT NULL,
                        `modalAwal` INTEGER NOT NULL DEFAULT 0,
                        `penjualanTunai` INTEGER NOT NULL DEFAULT 0,
                        `penjualanNonTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasMasukTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasKeluarTunai` INTEGER NOT NULL DEFAULT 0,
                        `kasSeharusnya` INTEGER NOT NULL DEFAULT 0,
                        `kasFisik` INTEGER NOT NULL DEFAULT 0,
                        `selisih` INTEGER NOT NULL DEFAULT 0,
                        `totalTransaksi` INTEGER NOT NULL DEFAULT 0,
                        `catatan` TEXT NOT NULL DEFAULT '',
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tutup_kasir_tanggal` ON `tutup_kasir` (`tanggal`)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE customers ADD COLUMN loyaltyPoints INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE customers ADD COLUMN creditBalance INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE customers ADD COLUMN tierOverride TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `promo_vouchers` (
                        `id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `discountType` TEXT NOT NULL DEFAULT 'PERCENT',
                        `discountValue` INTEGER NOT NULL DEFAULT 0,
                        `minPurchase` INTEGER NOT NULL DEFAULT 0,
                        `maxDiscount` INTEGER NOT NULL DEFAULT 0,
                        `quota` INTEGER NOT NULL DEFAULT 0,
                        `usedCount` INTEGER NOT NULL DEFAULT 0,
                        `expiryDate` TEXT NOT NULL DEFAULT '',
                        `minTier` TEXT NOT NULL DEFAULT 'REGULER',
                        `active` INTEGER NOT NULL DEFAULT 1,
                        `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_promo_vouchers_code` ON `promo_vouchers` (`code`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_returns` (
                        `id` TEXT NOT NULL,
                        `transactionId` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerName` TEXT NOT NULL DEFAULT '',
                        `customerPhone` TEXT NOT NULL DEFAULT '',
                        `tanggal` TEXT NOT NULL,
                        `waktu` TEXT NOT NULL,
                        `kasir` TEXT NOT NULL,
                        `resolutionMode` TEXT NOT NULL DEFAULT 'REFUND_CASH',
                        `paymentMethod` TEXT NOT NULL DEFAULT 'Tunai',
                        `alasan` TEXT NOT NULL DEFAULT '',
                        `catatan` TEXT NOT NULL DEFAULT '',
                        `returnedItemsJson` TEXT NOT NULL DEFAULT '[]',
                        `exchangeItemsJson` TEXT NOT NULL DEFAULT '[]',
                        `totalReturnValue` INTEGER NOT NULL DEFAULT 0,
                        `totalExchangeValue` INTEGER NOT NULL DEFAULT 0,
                        `netAdjustmentAmount` INTEGER NOT NULL DEFAULT 0,
                        `stockRestoredCount` INTEGER NOT NULL DEFAULT 0,
                        `createdAtMs` INTEGER NOT NULL DEFAULT 0,
                        `updatedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_transactionId` ON `sales_returns` (`transactionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_tanggal` ON `sales_returns` (`tanggal`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN noTelepon TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_items_history` (
                        `id` TEXT NOT NULL,
                        `namaProduk` TEXT NOT NULL,
                        `satuan` TEXT NOT NULL DEFAULT 'pcs',
                        `hargaTerakhir` INTEGER NOT NULL DEFAULT 0,
                        `usageCount` INTEGER NOT NULL DEFAULT 1,
                        `lastUsedAtMs` INTEGER NOT NULL DEFAULT 0,
                        `pendingSync` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_items_history_namaProduk` ON `custom_items_history` (`namaProduk`)")
            }
        }

        fun getInstance(context: Context): KasirDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasirDatabase::class.java,
                    "kasir_ku_cache.db"
                ).addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
