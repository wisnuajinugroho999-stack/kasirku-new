package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionItemEntity
import com.example.data.remote.KasirRepository
import com.example.data.remote.SupabaseSyncClient
import com.example.domain.model.BusinessTemplates
import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.Customer
import com.example.domain.model.DashboardQuickMenu
import com.example.domain.model.Product
import com.example.domain.model.QUICK_CASH_NOMINALS
import com.example.domain.model.RECEIPT_PROMO_FOOTER
import com.example.domain.model.SplitBillCalculationInput
import com.example.domain.model.SplitBillCalculator
import com.example.domain.model.SplitOrderLine
import com.example.domain.model.SplitOrderParticipant
import com.example.domain.model.SplitPaymentMode
import com.example.domain.model.SplitPaymentPart
import com.example.domain.model.StoreSettings
import com.example.domain.model.TransactionRecord
import com.example.domain.model.addQuickCashNominal
import com.example.ui.viewmodel.KasirViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun financialSummaryCalculatesCashAndNonCashCorrectly() {
        val transactions = listOf(
            TransactionRecord("T1", "2026-11-30", "09:00", "Owner", "Bayar Langsung", "Tunai", 50000L, 50000L, 0L, "Selesai", "[]"),
            TransactionRecord("T2", "2026-11-30", "10:00", "Karyawan 1", "Bayar Langsung", "Non-Tunai", 75000L, 75000L, 0L, "Selesai", "[]"),
            TransactionRecord("T3", "2026-11-30", "11:00", "Karyawan 1", "Hutang", "-", 30000L, 0L, 0L, "Hutang", "[]")
        )
        val cashFlows = listOf(
            CashFlowRecord("K1", "2026-11-30", "08:00", "Masuk", "Tunai", 100000L, "Modal awal", "Owner"),
            CashFlowRecord("K2", "2026-11-30", "12:00", "Keluar", "Tunai", 20000L, "Beli es batu", "Karyawan 1")
        )

        val summary = KasirViewModel.computeSummary(transactions, cashFlows)

        assertEquals(125000L, summary.pemasukanPenjualan)
        assertEquals(100000L, summary.kasMasukLain)
        assertEquals(20000L, summary.kasKeluar)
        assertEquals(130000L, summary.saldoTunai)
        assertEquals(75000L, summary.saldoNonTunai)
        assertEquals(205000L, summary.totalSaldo)
        assertEquals(205000L, summary.labaBersih)
        assertEquals(2, summary.totalTransaksiSelesai)
    }

    @Test
    fun unlimitedStockDisplaysAndExcludedFromWarehouseTotals() {
        val unlimitedProduct = Product(
            id = "PRD-UNLIM",
            kodeBarcode = "899999",
            namaProduk = "Jasa Tambah Es",
            kategori = "Tambahan",
            hargaBeli = 500L,
            hargaJual = 2000L,
            stok = Product.UNLIMITED_STOCK,
            satuan = "porsi"
        )
        val finiteProduct = Product(
            id = "PRD-FIN",
            kodeBarcode = "899888",
            namaProduk = "Roti",
            kategori = "Makanan",
            hargaBeli = 5000L,
            hargaJual = 10000L,
            stok = 4,
            satuan = "pcs"
        )

        assertTrue(unlimitedProduct.isUnlimitedStock)
        assertFalse(finiteProduct.isUnlimitedStock)
        assertEquals("Tak Terbatas", unlimitedProduct.displayStock())
        assertEquals("4 pcs", finiteProduct.displayStock())
        assertEquals("4", finiteProduct.displayStock(includeUnit = false))

        val warehouseSummary = KasirRepository.computeWarehouseSummary(listOf(unlimitedProduct, finiteProduct))
        assertEquals(2, warehouseSummary.totalSku)
        assertEquals(4, warehouseSummary.totalUnit)
        assertEquals(20000L, warehouseSummary.totalAssetModal)
        assertEquals(0, warehouseSummary.outOfStockCount)
        assertEquals(1, warehouseSummary.lowStockCount)
    }

    @Test
    fun businessTemplatesCoverAll8Categories() {
        assertEquals(8, BusinessTemplates.all.size)
    }

    @Test
    fun whatsAppPhoneNormalizationConvertsIndonesianNumbers() {
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("0812-3456-7890"))
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("+62 812 3456 7890"))
        assertEquals("6281234567890", com.example.util.WhatsAppManager.normalizePhoneNumber("81234567890"))
    }

    @Test
    fun customerEntityRoundTripPreservesFieldsAndPendingFlag() {
        val customer = Customer(
            id = "CST-001",
            nama = "Budi Santoso",
            noTelepon = "08123456789",
            alamat = "Jl. Merdeka No. 10",
            catatan = "Pelanggan tetap",
            totalTransaksi = 4,
            totalBelanja = 240000L,
            totalHutang = 25000L,
            pendingSync = true
        )
        val entity = CustomerEntity.fromDomain(customer)
        val mappedBack = entity.toDomain()

        assertEquals(customer.id, mappedBack.id)
        assertEquals(customer.nama, mappedBack.nama)
        assertEquals(customer.noTelepon, mappedBack.noTelepon)
        assertEquals(customer.alamat, mappedBack.alamat)
        assertEquals(customer.catatan, mappedBack.catatan)
        assertEquals(customer.totalTransaksi, mappedBack.totalTransaksi)
        assertEquals(customer.totalBelanja, mappedBack.totalBelanja)
        assertEquals(customer.totalHutang, mappedBack.totalHutang)
        assertTrue(mappedBack.pendingSync)
    }

    @Test
    fun productAndTransactionEntitiesMapCorrectly() {
        val product = Product(
            id = "PRD-001",
            kodeBarcode = "8991234567890",
            namaProduk = "Kopi Susu Gula Aren",
            kategori = "Minuman",
            hargaBeli = 9000L,
            hargaJual = 18000L,
            stok = 40,
            satuan = "cup",
            fotoUrl = ""
        )
        val productEntity = ProductEntity.fromDomain(product, pendingSync = true)
        assertTrue(productEntity.pendingSync)
        assertEquals(product, productEntity.toDomain())

        val cartItem = CartItem(
            productId = product.id,
            kodeBarcode = product.kodeBarcode,
            namaProduk = product.namaProduk,
            hargaJual = product.hargaJual,
            qty = 3,
            satuan = product.satuan
        )
        val itemEntity = TransactionItemEntity.fromCartItem("TRX-100", cartItem)
        assertEquals("TRX-100", itemEntity.transactionId)
        assertEquals(54000L, itemEntity.subtotal)
        assertEquals(cartItem, itemEntity.toDomain())

        val trx = TransactionRecord(
            idTransaksi = "TRX-100",
            tanggal = "2026-11-30",
            waktu = "14:20",
            kasir = "Owner",
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 54000L,
            bayar = 60000L,
            kembalian = 6000L,
            status = "Selesai",
            detailItemJson = "[]",
            customerId = "CST-001"
        )
        val trxEntity = TransactionEntity.fromDomain(trx, pendingSync = true)
        assertTrue(trxEntity.pendingSync)
        assertEquals(trx, trxEntity.toDomain())
    }

    @Test
    fun demoModeProvidesFullUnrestrictedAccess() {
        val products = (1..10).map { idx ->
            Product("PRD-$idx", "10$idx", "Produk $idx", "Kategori $idx", 5000L, 10000L, 10, "pcs")
        }

        assertNull(KasirRepository.validateDemoProductSave(products, null, "Kategori Baru"))
        assertNull(KasirRepository.validateDemoBatchProducts(products, products))
        assertEquals(10, KasirRepository.MAX_DEMO_TRANSACTIONS)
        assertNull(KasirRepository.validateDemoNewTransaction(9))
        org.junit.Assert.assertNotNull(KasirRepository.validateDemoNewTransaction(10))
    }

    @Test
    fun supabaseQuickHelpersValidateTokensAndUrls() {
        assertTrue(SupabaseSyncClient.isManagementToken("sbp_1234567890abcdef"))
        assertEquals(
            "https://rbcpjgppwyohfnsawpxi.supabase.co",
            SupabaseSyncClient.extractSupabaseUrl("https://rbcpjgppwyohfnsawpxi.supabase.co/rest/v1")
        )
        assertEquals("", SupabaseSyncClient.normalizeAnonKey("sb_publishable_••••••"))
        val errMsg = SupabaseSyncClient.extractReadableError(
            IllegalStateException("""{"message":"relation \"public.products\" does not exist"}""")
        )
        assertTrue(errMsg.contains("does not exist"))
    }

    @Test
    fun splitBillCalculatorSupportsPatunganProportionalSharesAndRoundingParity() {
        val saya = SplitOrderParticipant(id = "P1", name = "Saya", method = "Tunai", paidAmount = 20000L)
        val teman = SplitOrderParticipant(id = "P2", name = "Teman", method = "QRIS", paidAmount = 0L)

        val sharedCoffee = SplitOrderLine(
            lineId = "L1",
            productId = "PRD-KOPI",
            kodeBarcode = "89901",
            namaProduk = "Es Kopi Susu",
            satuan = "cup",
            unitPrice = 18000L,
            originalPrice = 20000L,
            discountPerUnit = 2000L,
            maxStock = 10,
            totalUnits = 1,
            shares = mapOf("P1" to 0.5, "P2" to 0.5)
        )
        val temanBread = SplitOrderLine(
            lineId = "L2",
            productId = "PRD-ROTI",
            kodeBarcode = "89902",
            namaProduk = "Roti Bakar",
            satuan = "pcs",
            unitPrice = 15000L,
            maxStock = 5,
            totalUnits = 1,
            shares = mapOf("P2" to 1.0)
        )

        val result = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(saya, teman),
                lines = listOf(sharedCoffee, temanBread),
                paymentMode = SplitPaymentMode.MULTI,
                orderDiscount = 3000L,
                serviceFee = 1500L,
                taxPercent = 11.0,
                productStockById = mapOf("PRD-KOPI" to 10, "PRD-ROTI" to 5)
            )
        ).getOrThrow()

        assertEquals(33000L, result.itemsSubtotal)
        assertEquals(2000L, result.productDiscountTotal)
        assertEquals(3000L, result.orderDiscount)
        assertEquals(1500L, result.serviceFee)
        // Tax base = 33000 - 3000 + 1500 = 31500 -> 11% = 3465 -> Grand Total = 34965
        assertEquals(3465L, result.taxAmount)
        assertEquals(34965L, result.grandTotal)
        assertEquals(result.grandTotal, result.allocations.sumOf { it.finalTotal })

        val sayaAlloc = result.allocations[0]
        val temanAlloc = result.allocations[1]
        assertEquals(9000L, sayaAlloc.itemsSubtotal)
        assertEquals(24000L, temanAlloc.itemsSubtotal)
        assertEquals("0.5 cup", sayaAlloc.items[0].shareLabel)
        assertEquals("Tunai", sayaAlloc.paymentMethod)
        assertEquals("QRIS", temanAlloc.paymentMethod)
        assertEquals(temanAlloc.finalTotal, temanAlloc.paidAmount)
        assertEquals((20000L - sayaAlloc.finalTotal).coerceAtLeast(0L), sayaAlloc.changeAmount)

        // Stock deduction consolidation remains exact whole units
        val coffeeStockItem = result.consolidatedCartItems.first { it.productId == "PRD-KOPI" }
        assertEquals(1, coffeeStockItem.qty)
    }

    @Test
    fun splitBillCalculatorHandlesThreeWayEvenSplitWithoutPennyDrift() {
        val allocated = SplitBillCalculator.allocateProportionally(10000L, listOf(1L, 1L, 1L))
        assertEquals(3, allocated.size)
        assertEquals(10000L, allocated.sum())
        assertEquals(listOf(3334L, 3333L, 3333L), allocated)
    }

    @Test
    fun splitBillCalculatorRejectsInvalidStockAndPortionMismatch() {
        val p1 = SplitOrderParticipant(id = "P1", name = "Andi", method = "Tunai", paidAmount = 50000L)
        val p2 = SplitOrderParticipant(id = "P2", name = "Budi", method = "QRIS", paidAmount = 0L)

        // Over stock check (stock 2, ordered 3 across two lines)
        val overStockResult = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1, p2),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 2, shares = mapOf("P1" to 2.0)),
                    SplitOrderLine("L2", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P2" to 1.0))
                ),
                productStockById = mapOf("PRD-1" to 2)
            )
        )
        assertTrue(overStockResult.isFailure)
        assertTrue(overStockResult.exceptionOrNull()?.message.orEmpty().contains("Stok"))

        // Portion mismatch check (0.5 allocated out of 1 unit)
        val mismatchResult = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P1" to 0.5))
                )
            )
        )
        assertTrue(mismatchResult.isFailure)
        assertTrue(mismatchResult.exceptionOrNull()?.message.orEmpty().contains("Pembagian porsi"))

        // Single payment Tunai insufficient check
        val underpaidSingle = SplitBillCalculator.calculate(
            SplitBillCalculationInput(
                participants = listOf(p1),
                lines = listOf(
                    SplitOrderLine("L1", "PRD-1", "001", "Snack", "pcs", 10000L, totalUnits = 1, shares = mapOf("P1" to 1.0))
                ),
                paymentMode = SplitPaymentMode.SINGLE,
                singlePaymentMethod = "Tunai",
                singlePaidAmount = 5000L
            )
        )
        assertTrue(underpaidSingle.isFailure)
    }

    @Test
    fun splitBillDefaultsAndPaymentMethodsMatchRequirements() {
        assertEquals(listOf("Tunai", "Non-Tunai"), SplitBillCalculator.SUPPORTED_PAYMENT_METHODS)
        val defaultInput = SplitBillCalculationInput(
            participants = listOf(SplitOrderParticipant("P1", "Pemesan 1")),
            lines = emptyList()
        )
        assertEquals(SplitPaymentMode.SINGLE, defaultInput.paymentMode)
        assertEquals(listOf(10_000L, 20_000L, 50_000L, 100_000L), QUICK_CASH_NOMINALS)
        assertTrue(RECEIPT_PROMO_FOOTER.contains("Aplikasi Kasir KU, Minat?"))
        assertTrue(RECEIPT_PROMO_FOOTER.contains("WA: 0856-9277-7761"))
    }

    @Test
    fun addQuickCashNominalAccumulatesRepeatedTaps() {
        var cashText = ""
        cashText = addQuickCashNominal(cashText, 10_000L)
        assertEquals("10000", cashText)
        cashText = addQuickCashNominal(cashText, 10_000L)
        assertEquals("20000", cashText)
        cashText = addQuickCashNominal(cashText, 50_000L)
        assertEquals("70000", cashText)
        cashText = addQuickCashNominal(cashText, 100_000L)
        assertEquals("170000", cashText)
    }

    @Test
    fun storeSettingsComputeOrderAdjustmentsSupportsNominalAndPercentServiceAndTax() {
        val nominalSettings = StoreSettings(
            serviceFeeEnabled = true,
            serviceFeeName = "Biaya Kemasan",
            serviceFeeType = "NOMINAL",
            serviceFeeValue = 2500L,
            taxEnabled = true,
            taxName = "PB1",
            taxPercent = 10.0
        )
        val summary1 = nominalSettings.computeOrderAdjustments(50_000L)
        assertEquals(2500L, summary1.serviceFee)
        assertEquals("Biaya Kemasan", summary1.serviceLabel)
        // Tax base = 50000 + 2500 = 52500; 10% = 5250 -> grandTotal = 57750
        assertEquals(5250L, summary1.taxAmount)
        assertEquals("PB1", summary1.taxLabel)
        assertEquals(57_750L, summary1.grandTotal)

        val percentSettings = nominalSettings.copy(
            serviceFeeType = "PERCENT",
            serviceFeeValue = 5L
        )
        val summary2 = percentSettings.computeOrderAdjustments(100_000L)
        assertEquals(5000L, summary2.serviceFee)
        // Tax base = 105000; 10% = 10500 -> grandTotal = 115500
        assertEquals(10_500L, summary2.taxAmount)
        assertEquals(115_500L, summary2.grandTotal)
    }

    @Test
    fun dashboardQuickMenuNormalizesMaxFourAndFallbackDefaults() {
        assertEquals(4, DashboardQuickMenu.MAX_QUICK_ACCESS_MENUS)
        val normalized = DashboardQuickMenu.normalizeIds(
            listOf("POS", "LAYANAN", "PRODUK", "AI_PRODUK", "RIWAYAT", "POS", "INVALID")
        )
        assertEquals(listOf("POS", "LAYANAN", "PRODUK", "AI_PRODUK"), normalized)
        assertEquals(DashboardQuickMenu.DEFAULT_IDS, DashboardQuickMenu.normalizeIds(emptyList()))
    }

    @Test
    fun supabaseHelpersDetectJwtAndMissingColumnName() {
        assertTrue(SupabaseSyncClient.isJwtToken("eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.sig123"))
        assertFalse(SupabaseSyncClient.isJwtToken("sb_publishable_12345_abcde"))
        val pgrstMsg = """{"code":"PGRST204","message":"Could not find the 'service_fee_enabled' column of 'store_settings' in the schema cache"}"""
        assertEquals("service_fee_enabled", SupabaseSyncClient.extractMissingColumnName(pgrstMsg))
    }
}
