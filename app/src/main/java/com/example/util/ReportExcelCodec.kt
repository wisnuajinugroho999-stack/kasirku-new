package com.example.util

import com.example.domain.model.CartItem
import com.example.domain.model.CashFlowRecord
import com.example.domain.model.Product
import com.example.domain.model.ShiftClosingRecord
import com.example.domain.model.StockMovement
import com.example.domain.model.StockOpnameRecord
import com.example.domain.model.TransactionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class ReportExcelType(
    val title: String,
    val templateFileName: String,
    val exportPrefix: String,
    val sheetName: String
) {
    TRANSAKSI_PENJUALAN(
        title = "Transaksi Penjualan",
        templateFileName = "Template_Transaksi_Penjualan_KasirKU.xlsx",
        exportPrefix = "Laporan_Transaksi_Penjualan_KasirKU",
        sheetName = "Transaksi_Penjualan"
    ),
    OMZET_PER_BULAN(
        title = "Omzet Per Bulan",
        templateFileName = "Template_Omzet_Per_Bulan_KasirKU.xlsx",
        exportPrefix = "Laporan_Omzet_Per_Bulan_KasirKU",
        sheetName = "Omzet_Per_Bulan"
    ),
    PRODUK_TERJUAL(
        title = "Produk Terjual",
        templateFileName = "Template_Produk_Terjual_KasirKU.xlsx",
        exportPrefix = "Laporan_Produk_Terjual_KasirKU",
        sheetName = "Produk_Terjual"
    ),
    GUDANG(
        title = "Gudang & Produk",
        templateFileName = "Template_Gudang_Produk_KasirKU.xlsx",
        exportPrefix = "Laporan_Gudang_KasirKU",
        sheetName = "Gudang_Produk"
    ),
    RIWAYAT_STOK(
        title = "Riwayat Stok",
        templateFileName = "Template_Riwayat_Stok_KasirKU.xlsx",
        exportPrefix = "Laporan_Riwayat_Stok_KasirKU",
        sheetName = "Riwayat_Stok"
    ),
    MASA_BERLAKU(
        title = "Masa Berlaku Produk",
        templateFileName = "Template_Masa_Berlaku_KasirKU.xlsx",
        exportPrefix = "Laporan_Masa_Berlaku_KasirKU",
        sheetName = "Masa_Berlaku"
    ),
    ARUS_KAS(
        title = "Arus Kas",
        templateFileName = "Template_Arus_Kas_KasirKU.xlsx",
        exportPrefix = "Laporan_Arus_Kas_KasirKU",
        sheetName = "Arus_Kas"
    ),
    RIWAYAT_TUTUP_KASIR(
        title = "Riwayat Tutup Kasir",
        templateFileName = "Template_Tutup_Kasir_KasirKU.xlsx",
        exportPrefix = "Laporan_Tutup_Kasir_KasirKU",
        sheetName = "Tutup_Kasir"
    ),
    LAPORAN_TOTAL(
        title = "Laporan Total",
        templateFileName = "Template_Laporan_Total_KasirKU.xlsx",
        exportPrefix = "Laporan_Total_KasirKU",
        sheetName = "Laporan_Total"
    )
}

data class FinancialTotalImportBundle(
    val transactions: List<TransactionRecord>,
    val cashFlows: List<CashFlowRecord>
)

data class MonthlyOmzetExportRow(
    val yearMonth: String,
    val txCount: Int,
    val revenue: Long,
    val cogs: Long,
    val avgTicket: Long,
    val grossProfit: Long
)

data class SoldProductExportRow(
    val productCode: String,
    val productName: String,
    val unit: String,
    val qty: Int,
    val transactionCount: Int,
    val revenue: Long,
    val cogs: Long,
    val grossProfit: Long
)

/**
 * Pure Kotlin codec for tabular per-column / per-row report templates, exports, and imports.
 * Every report exports using the exact same column order and row structure as its Template
 * so users can export, edit in Excel/Sheets, and re-import round-trip cleanly.
 */
object ReportExcelCodec {

    val TRANSAKSI_HEADERS = listOf(
        "id_transaksi", "tanggal", "waktu", "kasir", "pelanggan", "no_hp",
        "keterangan", "metode_pesanan", "metode_bayar", "total_harga",
        "bayar", "kembalian", "status", "rincian_barang"
    )

    val OMZET_BULANAN_HEADERS = listOf(
        "bulan", "jumlah_transaksi", "total_omzet", "estimasi_hpp",
        "rata_rata_transaksi", "laba_kotor"
    )

    val PRODUK_TERJUAL_HEADERS = listOf(
        "kode_produk", "nama_produk", "satuan", "qty_terjual",
        "jumlah_transaksi", "omzet_penjualan", "estimasi_hpp", "laba_kotor"
    )

    val GUDANG_HEADERS = listOf(
        "kode_barcode", "nama_produk", "kategori", "harga_beli",
        "harga_jual", "stok", "satuan", "expired_date"
    )

    val RIWAYAT_STOK_HEADERS = listOf(
        "tanggal", "waktu", "nama_produk", "jenis", "perubahan_qty",
        "stok_sebelum", "stok_sesudah", "supplier", "no_referensi",
        "petugas", "catatan"
    )

    val MASA_BERLAKU_HEADERS = listOf(
        "id_produk", "kode_barcode", "nama_produk", "kategori",
        "stok", "satuan", "tanggal_kadaluarsa"
    )

    val ARUS_KAS_HEADERS = listOf(
        "id_kas", "tanggal", "waktu", "jenis_transaksi",
        "metode", "nominal", "keterangan", "input_oleh"
    )

    val TUTUP_KASIR_HEADERS = listOf(
        "id", "tanggal", "waktu", "kasir", "modal_awal",
        "penjualan_tunai", "penjualan_non_tunai", "kas_masuk_tunai",
        "kas_keluar_tunai", "kas_seharusnya", "kas_fisik", "selisih",
        "total_transaksi", "catatan"
    )

    val LAPORAN_TOTAL_HEADERS = listOf(
        "kategori", "id_referensi", "tanggal", "waktu", "kasir_petugas",
        "uraian_pelanggan", "metode", "nominal_masuk", "nominal_keluar",
        "status", "keterangan"
    )

    fun buildTemplateRows(type: ReportExcelType): List<List<String>> = when (type) {
        ReportExcelType.TRANSAKSI_PENJUALAN -> listOf(
            TRANSAKSI_HEADERS,
            listOf(
                "TRX-CONTOH-001", "2026-12-06", "09:30", "Owner", "Budi Santoso",
                "081234567890", "Tanpa gula, antar meja 2", "Bayar Langsung", "Tunai",
                "50000", "50000", "0", "Selesai", "Es Kopi Susu x2 @18000 (cup); Roti Bakar x1 @14000 (pcs)"
            ),
            listOf(
                "TRX-CONTOH-002", "2026-12-06", "11:15", "Kasir 1", "Siti Aminah",
                "085611223344", "Ambil sore", "Buat Pesanan", "Non-Tunai",
                "36000", "0", "0", "Pending", "Matcha Latte x2 @18000 (cup)"
            )
        )
        ReportExcelType.OMZET_PER_BULAN -> listOf(
            OMZET_BULANAN_HEADERS,
            listOf("2026-11", "32", "3200000", "1920000", "100000", "1280000"),
            listOf("2026-12", "45", "4500000", "2700000", "100000", "1800000")
        )
        ReportExcelType.PRODUK_TERJUAL -> listOf(
            PRODUK_TERJUAL_HEADERS,
            listOf("PRD-001", "Es Kopi Susu", "cup", "25", "18", "450000", "225000", "225000"),
            listOf("PRD-002", "Roti Bakar Coklat", "pcs", "15", "12", "225000", "120000", "105000")
        )
        ReportExcelType.GUDANG -> listOf(
            GUDANG_HEADERS,
            listOf("8991001001", "Contoh Produk 1", "Makanan", "5000", "8000", "25", "pcs", "2027-06-30"),
            listOf("8991001002", "Contoh Produk 2", "Minuman", "3000", "5000", "40", "btl", "2027-12-31")
        )
        ReportExcelType.RIWAYAT_STOK -> listOf(
            RIWAYAT_STOK_HEADERS,
            listOf("2026-12-06", "09:00", "Es Kopi Susu", "MASUK", "20", "10", "30", "PT Kopi Jaya", "PO-001", "Owner", "Restock pagi"),
            listOf("2026-12-06", "15:00", "Roti Bakar Coklat", "KELUAR", "-2", "15", "13", "", "ADJ-01", "Kasir 1", "Kemasan rusak")
        )
        ReportExcelType.MASA_BERLAKU -> listOf(
            MASA_BERLAKU_HEADERS,
            listOf("PRD-001", "8991001001", "Susu UHT Full Cream", "Minuman", "24", "btl", "2026-12-25"),
            listOf("PRD-002", "8991001002", "Roti Tawar Kupas", "Roti", "12", "bks", "2026-12-12")
        )
        ReportExcelType.ARUS_KAS -> listOf(
            ARUS_KAS_HEADERS,
            listOf("KAS-CONTOH-001", "2026-12-06", "08:00", "Masuk", "Tunai", "500000", "Modal awal laci", "Owner"),
            listOf("KAS-CONTOH-002", "2026-12-06", "13:30", "Keluar", "Tunai", "35000", "Beli es batu dan plastik", "Kasir 1")
        )
        ReportExcelType.RIWAYAT_TUTUP_KASIR -> listOf(
            TUTUP_KASIR_HEADERS,
            listOf("TK-CONTOH-001", "2026-12-06", "21:30", "Kasir 1", "100000", "450000", "200000", "50000", "25000", "575000", "575000", "0", "18", "Shift tutup aman")
        )
        ReportExcelType.LAPORAN_TOTAL -> listOf(
            LAPORAN_TOTAL_HEADERS,
            listOf("Penjualan", "TRX-CONTOH-001", "2026-12-06", "10:00", "Owner", "Budi Santoso", "Tunai", "75000", "0", "Selesai", "Es Kopi x3 @25000"),
            listOf("Kas Masuk", "KAS-CONTOH-001", "2026-12-06", "08:00", "Owner", "Modal awal laci", "Tunai", "200000", "0", "Selesai", "Modal awal"),
            listOf("Kas Keluar", "KAS-CONTOH-002", "2026-12-06", "14:00", "Kasir 1", "Beli kemasan", "Tunai", "0", "25000", "Selesai", "Operasional toko")
        )
    }

    fun buildTransactionsExportRows(transactions: List<TransactionRecord>): List<List<String>> {
        val rows = mutableListOf(TRANSAKSI_HEADERS)
        transactions.filterNot { it.status.equals("Digabung", true) }.forEach { t ->
            rows.add(
                listOf(
                    t.idTransaksi,
                    t.tanggal,
                    t.waktu,
                    t.kasir,
                    t.parseCustomerName(),
                    t.parseCustomerPhone(),
                    t.parseCustomerNote(),
                    t.metodePesanan,
                    t.metodeBayar,
                    t.totalHarga.toString(),
                    t.bayar.toString(),
                    t.kembalian.toString(),
                    t.status,
                    formatCartItemsSummary(t.parseItems())
                )
            )
        }
        return rows
    }

    fun buildMonthlyOmzetExportRows(stats: List<MonthlyOmzetExportRow>): List<List<String>> {
        val rows = mutableListOf(OMZET_BULANAN_HEADERS)
        stats.forEach { s ->
            rows.add(
                listOf(
                    s.yearMonth,
                    s.txCount.toString(),
                    s.revenue.toString(),
                    s.cogs.toString(),
                    s.avgTicket.toString(),
                    s.grossProfit.toString()
                )
            )
        }
        return rows
    }

    fun buildSoldProductsExportRows(stats: List<SoldProductExportRow>): List<List<String>> {
        val rows = mutableListOf(PRODUK_TERJUAL_HEADERS)
        stats.forEach { s ->
            rows.add(
                listOf(
                    s.productCode,
                    s.productName,
                    s.unit,
                    s.qty.toString(),
                    s.transactionCount.toString(),
                    s.revenue.toString(),
                    s.cogs.toString(),
                    s.grossProfit.toString()
                )
            )
        }
        return rows
    }

    fun buildWarehouseProductsExportRows(products: List<Product>): List<List<String>> {
        val rows = mutableListOf(GUDANG_HEADERS)
        products.forEach { p ->
            rows.add(
                listOf(
                    p.kodeBarcode.ifBlank { p.id },
                    p.namaProduk,
                    p.kategori,
                    p.hargaBeli.toString(),
                    p.hargaJual.toString(),
                    if (p.isUnlimitedStock) "Tak Terbatas" else p.stok.toString(),
                    p.satuan,
                    p.expiredDate
                )
            )
        }
        return rows
    }

    fun buildStockHistoryExportRows(
        movements: List<StockMovement>,
        opnames: List<StockOpnameRecord>
    ): List<List<String>> {
        val rows = mutableListOf(RIWAYAT_STOK_HEADERS)
        val combined = buildList {
            movements.forEach { m ->
                add(
                    listOf(
                        m.tanggal, m.waktu, m.namaProduk, m.jenis.uppercase(),
                        m.qtyPerubahan.toString(), m.stokSebelum.toString(),
                        m.stokSesudah.toString(), m.supplierNama, m.noReferensi,
                        m.petugas, m.catatan
                    )
                )
            }
            opnames.forEach { op ->
                add(
                    listOf(
                        op.tanggal, op.waktu, op.namaProduk, "OPNAME",
                        op.selisih.toString(), op.stokSistem.toString(),
                        op.stokFisik.toString(), "", op.id,
                        op.petugas, op.catatan
                    )
                )
            }
        }.sortedWith(compareByDescending<List<String>> { it[0] }.thenByDescending { it[1] })
        rows.addAll(combined)
        return rows
    }

    fun buildProductExpiryExportRows(products: List<Product>): List<List<String>> {
        val rows = mutableListOf(MASA_BERLAKU_HEADERS)
        products.forEach { p ->
            rows.add(
                listOf(
                    p.id,
                    p.kodeBarcode,
                    p.namaProduk,
                    p.kategori,
                    if (p.isUnlimitedStock) "Tak Terbatas" else p.stok.toString(),
                    p.satuan,
                    p.expiredDate
                )
            )
        }
        return rows
    }

    fun buildCashFlowExportRows(cashFlows: List<CashFlowRecord>): List<List<String>> {
        val rows = mutableListOf(ARUS_KAS_HEADERS)
        cashFlows.forEach { c ->
            rows.add(
                listOf(
                    c.idKas, c.tanggal, c.waktu, c.jenisTransaksi,
                    c.metode, c.nominal.toString(), c.keterangan, c.inputOleh
                )
            )
        }
        return rows
    }

    fun buildShiftClosingExportRows(records: List<ShiftClosingRecord>): List<List<String>> {
        val rows = mutableListOf(TUTUP_KASIR_HEADERS)
        records.forEach { r ->
            rows.add(
                listOf(
                    r.id, r.tanggal, r.waktu, r.kasir,
                    r.modalAwal.toString(), r.penjualanTunai.toString(),
                    r.penjualanNonTunai.toString(), r.kasMasukTunai.toString(),
                    r.kasKeluarTunai.toString(), r.kasSeharusnya.toString(),
                    r.kasFisik.toString(), r.selisih.toString(),
                    r.totalTransaksi.toString(), r.catatan
                )
            )
        }
        return rows
    }

    fun buildFinancialTotalExportRows(
        transactions: List<TransactionRecord>,
        cashFlows: List<CashFlowRecord>
    ): List<List<String>> {
        val rows = mutableListOf(LAPORAN_TOTAL_HEADERS)
        transactions.filterNot { it.status.equals("Digabung", true) }.forEach { t ->
            rows.add(
                listOf(
                    "Penjualan",
                    t.idTransaksi,
                    t.tanggal,
                    t.waktu,
                    t.kasir,
                    t.parseCustomerName().ifBlank { t.metodePesanan },
                    t.metodeBayar,
                    t.totalHarga.toString(),
                    "0",
                    t.status,
                    listOf(t.parseCustomerNote(), formatCartItemsSummary(t.parseItems()))
                        .filter { it.isNotBlank() }
                        .joinToString(" | ")
                )
            )
        }
        cashFlows.forEach { c ->
            val isMasuk = c.jenisTransaksi.equals("Masuk", true)
            rows.add(
                listOf(
                    if (isMasuk) "Kas Masuk" else "Kas Keluar",
                    c.idKas,
                    c.tanggal,
                    c.waktu,
                    c.inputOleh,
                    c.keterangan,
                    c.metode,
                    if (isMasuk) c.nominal.toString() else "0",
                    if (isMasuk) "0" else c.nominal.toString(),
                    "Selesai",
                    c.keterangan
                )
            )
        }
        return rows
    }

    // --- Parsing / Import Codec ---

    fun parseTransactions(rawRows: List<List<String>>): List<TransactionRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("id_transaksi", "tanggal", "pelanggan", "total_harga", "status")
        )
        return dataRows.mapIndexedNotNull { idx, row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val tanggal = normalizeDateCell(col(1, "tanggal", "date")).ifBlank { Formatters.todayDate() }
            val totalHarga = parseLongCell(col(9, "total_harga", "total", "omzet")).coerceAtLeast(0L)
            val rincianRaw = col(13, "rincian_barang", "detail_barang", "items")
            val customerName = col(4, "pelanggan", "customer", "nama_pelanggan")
            val customerPhone = col(5, "no_hp", "telepon", "phone")
            val note = col(6, "keterangan", "catatan", "note")
            val metodePesanan = col(7, "metode_pesanan", "jenis_pesanan").ifBlank { "Bayar Langsung" }
            val metodeBayar = col(8, "metode_bayar", "metode").ifBlank { "Tunai" }
            val statusRaw = col(12, "status").ifBlank { "Selesai" }
            if (totalHarga <= 0L && rincianRaw.isBlank() && customerName.isBlank()) return@mapIndexedNotNull null

            val parsedItems = parseCartItemsSummary(rincianRaw).ifEmpty {
                if (totalHarga > 0L) {
                    listOf(
                        CartItem(
                            productId = "IMP-ITEM-${idx + 1}",
                            kodeBarcode = "",
                            namaProduk = customerName.ifBlank { metodePesanan },
                            hargaJual = totalHarga,
                            qty = 1,
                            satuan = "paket"
                        )
                    )
                } else emptyList()
            }
            val effectiveTotal = if (totalHarga > 0L) totalHarga else parsedItems.sumOf { it.subtotal }
            val bayarRaw = parseLongCell(col(10, "bayar", "dibayar"))
            val effectiveBayar = when {
                bayarRaw > 0L -> bayarRaw
                statusRaw.equals("Selesai", true) || statusRaw.equals("Lunas", true) -> effectiveTotal
                else -> 0L
            }
            val kembalianRaw = parseLongCell(col(11, "kembalian"))
            val effectiveKembalian = if (kembalianRaw > 0L) kembalianRaw else (effectiveBayar - effectiveTotal).coerceAtLeast(0L)
            val id = col(0, "id_transaksi", "id").ifBlank { Formatters.generateId("TRX") }
            val detailJson = TransactionRecord.encodeDetailJson(
                items = parsedItems,
                customerName = customerName,
                customerPhone = customerPhone,
                customerNote = note
            )
            TransactionRecord(
                idTransaksi = id,
                tanggal = tanggal,
                waktu = col(2, "waktu", "jam").ifBlank { Formatters.currentTime() },
                kasir = col(3, "kasir", "petugas").ifBlank { "Owner" },
                metodePesanan = metodePesanan,
                metodeBayar = metodeBayar,
                totalHarga = effectiveTotal,
                bayar = effectiveBayar,
                kembalian = effectiveKembalian,
                status = statusRaw,
                detailItemJson = detailJson
            )
        }
    }

    fun parseMonthlyOmzetAsTransactions(rawRows: List<List<String>>): List<TransactionRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("bulan", "total_omzet", "jumlah_transaksi", "omzet")
        )
        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val month = normalizeMonthCell(col(0, "bulan", "periode", "month"))
            val revenue = parseLongCell(col(2, "total_omzet", "omzet", "pendapatan")).coerceAtLeast(0L)
            if (month.isBlank() || revenue <= 0L) return@mapNotNull null
            val txCount = parseLongCell(col(1, "jumlah_transaksi", "transaksi")).toInt().coerceAtLeast(1)
            val perUnit = (revenue / txCount).coerceAtLeast(1L)
            val item = CartItem(
                productId = "IMP-BLN-$month",
                kodeBarcode = "",
                namaProduk = "Rekap Omzet $month",
                hargaJual = perUnit,
                qty = txCount,
                satuan = "trx",
                customSubtotal = revenue
            )
            TransactionRecord(
                idTransaksi = "IMP-OMZET-$month",
                tanggal = "$month-01",
                waktu = "12:00",
                kasir = "Impor Laporan",
                metodePesanan = "Impor Omzet Per Bulan",
                metodeBayar = "Tunai",
                totalHarga = revenue,
                bayar = revenue,
                kembalian = 0L,
                status = "Selesai",
                detailItemJson = TransactionRecord.encodeDetailJson(
                    items = listOf(item),
                    customerNote = "Impor rekap bulanan ($txCount transaksi)"
                )
            )
        }
    }

    fun parseSoldProductsAsTransaction(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): TransactionRecord? {
        if (rawRows.isEmpty()) return null
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "qty_terjual", "omzet_penjualan", "kode_produk")
        )
        val byCodeOrId = existingProducts.associateBy { it.id.lowercase() } +
            existingProducts.filter { it.kodeBarcode.isNotBlank() }.associateBy { it.kodeBarcode.lowercase() }
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }

        val cartItems = dataRows.mapIndexedNotNull { idx, row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val code = col(0, "kode_produk", "id_produk", "kode")
            val name = col(1, "nama_produk", "produk", "nama")
            if (name.isBlank()) return@mapIndexedNotNull null
            val unit = col(2, "satuan", "unit").ifBlank { "pcs" }
            val qty = parseLongCell(col(3, "qty_terjual", "qty", "jumlah")).toInt().coerceAtLeast(1)
            val revenue = parseLongCell(col(5, "omzet_penjualan", "omzet", "total")).coerceAtLeast(0L)
            val matchedProd = byCodeOrId[code.lowercase()] ?: byName[name.trim().lowercase()]
            val unitPrice = if (revenue > 0L) (revenue / qty).coerceAtLeast(0L) else (matchedProd?.hargaJual ?: 0L)
            val subtotal = if (revenue > 0L) revenue else unitPrice * qty
            CartItem(
                productId = matchedProd?.id ?: code.ifBlank { "IMP-SKU-${idx + 1}" },
                kodeBarcode = matchedProd?.kodeBarcode ?: code,
                namaProduk = name,
                hargaJual = unitPrice,
                qty = qty,
                satuan = unit,
                customSubtotal = subtotal
            )
        }
        if (cartItems.isEmpty()) return null
        val grandTotal = cartItems.sumOf { it.subtotal }
        return TransactionRecord(
            idTransaksi = Formatters.generateId("IMP-SKU"),
            tanggal = Formatters.todayDate(),
            waktu = Formatters.currentTime(),
            kasir = "Impor Laporan",
            metodePesanan = "Impor Produk Terjual",
            metodeBayar = "Tunai",
            totalHarga = grandTotal,
            bayar = grandTotal,
            kembalian = 0L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                items = cartItems,
                customerNote = "Impor ${cartItems.size} SKU terjual"
            )
        )
    }

    fun parseProducts(rawRows: List<List<String>>): List<Product> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "kode_barcode", "harga_jual", "stok")
        )
        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val nama = col(1, "nama_produk", "nama", "produk")
            if (nama.isBlank()) return@mapNotNull null
            val barcode = col(0, "kode_barcode", "barcode", "kode").ifBlank { Formatters.generateBarcodeNumber() }
            val kategori = col(2, "kategori", "category").ifBlank { "Umum" }
            val hargaBeli = parseLongCell(col(3, "harga_beli", "hpp", "modal")).coerceAtLeast(0L)
            val hargaJual = parseLongCell(col(4, "harga_jual", "harga")).coerceAtLeast(0L)
            val stokRaw = col(5, "stok", "stock", "qty")
            val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                Product.UNLIMITED_STOCK
            } else {
                parseLongCell(stokRaw).toInt().coerceAtLeast(0)
            }
            val satuan = col(6, "satuan", "unit").ifBlank { "pcs" }
            val expiredDate = normalizeDateCell(col(7, "expired_date", "tanggal_kadaluarsa", "expired"))
            Product(
                id = Formatters.generateId("PRD"),
                kodeBarcode = barcode,
                namaProduk = nama,
                kategori = kategori,
                hargaBeli = hargaBeli,
                hargaJual = hargaJual,
                stok = stok,
                satuan = satuan,
                fotoUrl = "",
                expiredDate = expiredDate
            )
        }
    }

    fun parseStockMovements(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): List<StockMovement> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("nama_produk", "jenis", "perubahan_qty", "stok_sesudah")
        )
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }
        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val namaProduk = col(2, "nama_produk", "produk")
            if (namaProduk.isBlank()) return@mapNotNull null
            val matched = byName[namaProduk.trim().lowercase()]
            val jenis = col(3, "jenis", "tipe").ifBlank { "MASUK" }.uppercase()
            val qtyDelta = parseSignedIntCell(col(4, "perubahan_qty", "qty", "perubahan"))
            val stokSebelum = parseSignedIntCell(col(5, "stok_sebelum", "sebelum"))
            val stokSesudah = parseSignedIntCell(col(6, "stok_sesudah", "sesudah"))
            StockMovement(
                id = Formatters.generateId("MOV"),
                productId = matched?.id ?: "",
                namaProduk = namaProduk,
                jenis = jenis,
                qtyPerubahan = qtyDelta,
                stokSebelum = stokSebelum,
                stokSesudah = stokSesudah,
                hargaSatuan = matched?.hargaBeli ?: 0L,
                supplierNama = col(7, "supplier", "pemasok"),
                noReferensi = col(8, "no_referensi", "referensi"),
                petugas = col(9, "petugas", "kasir").ifBlank { "Owner" },
                catatan = col(10, "catatan", "keterangan"),
                tanggal = normalizeDateCell(col(0, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(1, "waktu").ifBlank { Formatters.currentTime() }
            )
        }
    }

    fun parseProductExpiryUpdates(
        rawRows: List<List<String>>,
        existingProducts: List<Product>
    ): List<Product> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("id_produk", "nama_produk", "tanggal_kadaluarsa", "kode_barcode")
        )
        val byId = existingProducts.associateBy { it.id.lowercase() }
        val byBarcode = existingProducts.filter { it.kodeBarcode.isNotBlank() }.associateBy { it.kodeBarcode.lowercase() }
        val byName = existingProducts.associateBy { it.namaProduk.trim().lowercase() }

        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val id = col(0, "id_produk", "id")
            val barcode = col(1, "kode_barcode", "barcode")
            val name = col(2, "nama_produk", "nama", "produk")
            val rawExp = col(6, "tanggal_kadaluarsa", "expired_date", "expired")
            val normalizedExp = normalizeDateCell(rawExp)
            if (name.isBlank() && id.isBlank() && barcode.isBlank()) return@mapNotNull null

            val existing = byId[id.lowercase()]
                ?: byBarcode[barcode.lowercase()]
                ?: byName[name.trim().lowercase()]

            if (existing != null) {
                existing.copy(expiredDate = normalizedExp)
            } else if (name.isNotBlank()) {
                val stokRaw = col(4, "stok")
                val stok = if (stokRaw.contains("tak terbatas", true) || stokRaw.trim() == "-1") {
                    Product.UNLIMITED_STOCK
                } else {
                    parseLongCell(stokRaw).toInt().coerceAtLeast(0)
                }
                Product(
                    id = id.ifBlank { Formatters.generateId("PRD") },
                    kodeBarcode = barcode.ifBlank { Formatters.generateBarcodeNumber() },
                    namaProduk = name,
                    kategori = col(3, "kategori").ifBlank { "Umum" },
                    hargaBeli = 0L,
                    hargaJual = 0L,
                    stok = stok,
                    satuan = col(5, "satuan").ifBlank { "pcs" },
                    fotoUrl = "",
                    expiredDate = normalizedExp
                )
            } else null
        }
    }

    fun parseCashFlows(rawRows: List<List<String>>): List<CashFlowRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("id_kas", "jenis_transaksi", "nominal", "keterangan")
        )
        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val nominal = kotlin.math.abs(parseLongCell(col(5, "nominal", "jumlah", "amount")))
            val keterangan = col(6, "keterangan", "catatan", "uraian")
            if (nominal <= 0L && keterangan.isBlank()) return@mapNotNull null
            val rawJenis = col(3, "jenis_transaksi", "jenis", "tipe")
            val jenis = if (rawJenis.contains("keluar", true) || rawJenis.contains("out", true)) "Keluar" else "Masuk"
            val rawMetode = col(4, "metode", "pembayaran")
            val metode = if (rawMetode.contains("non", true) || rawMetode.contains("qris", true) || rawMetode.contains("transfer", true)) "Non-Tunai" else "Tunai"
            CashFlowRecord(
                idKas = col(0, "id_kas", "id").ifBlank { Formatters.generateId("KAS") },
                tanggal = normalizeDateCell(col(1, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(2, "waktu").ifBlank { Formatters.currentTime() },
                jenisTransaksi = jenis,
                metode = metode,
                nominal = nominal,
                keterangan = keterangan.ifBlank { "Impor Arus Kas" },
                inputOleh = col(7, "input_oleh", "petugas", "kasir").ifBlank { "Owner" }
            )
        }
    }

    fun parseShiftClosings(rawRows: List<List<String>>): List<ShiftClosingRecord> {
        if (rawRows.isEmpty()) return emptyList()
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("kasir", "modal_awal", "kas_fisik", "penjualan_tunai")
        )
        return dataRows.mapNotNull { row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val kasir = col(3, "kasir", "petugas")
            val kasFisik = parseLongCell(col(10, "kas_fisik", "fisik"))
            if (kasir.isBlank() && kasFisik <= 0L) return@mapNotNull null
            val modalAwal = parseLongCell(col(4, "modal_awal", "modal"))
            val penjualanTunai = parseLongCell(col(5, "penjualan_tunai", "tunai"))
            val penjualanNonTunai = parseLongCell(col(6, "penjualan_non_tunai", "non_tunai"))
            val kasMasukTunai = parseLongCell(col(7, "kas_masuk_tunai", "kas_masuk"))
            val kasKeluarTunai = parseLongCell(col(8, "kas_keluar_tunai", "kas_keluar"))
            val rawSeharusnya = col(9, "kas_seharusnya", "seharusnya")
            val kasSeharusnya = if (rawSeharusnya.isNotBlank()) {
                parseLongCell(rawSeharusnya)
            } else {
                (modalAwal + penjualanTunai + kasMasukTunai - kasKeluarTunai).coerceAtLeast(0L)
            }
            val rawSelisih = col(11, "selisih")
            val selisih = if (rawSelisih.isNotBlank()) {
                parseLongCell(rawSelisih)
            } else {
                kasFisik - kasSeharusnya
            }
            ShiftClosingRecord(
                id = col(0, "id").ifBlank { Formatters.generateId("TK") },
                tanggal = normalizeDateCell(col(1, "tanggal")).ifBlank { Formatters.todayDate() },
                waktu = col(2, "waktu").ifBlank { Formatters.currentTime() },
                kasir = kasir.ifBlank { "Kasir" },
                modalAwal = modalAwal,
                penjualanTunai = penjualanTunai,
                penjualanNonTunai = penjualanNonTunai,
                kasMasukTunai = kasMasukTunai,
                kasKeluarTunai = kasKeluarTunai,
                kasSeharusnya = kasSeharusnya,
                kasFisik = kasFisik,
                selisih = selisih,
                totalTransaksi = parseLongCell(col(12, "total_transaksi")).toInt().coerceAtLeast(0),
                catatan = col(13, "catatan", "keterangan")
            )
        }
    }

    fun parseFinancialTotalBundle(rawRows: List<List<String>>): FinancialTotalImportBundle {
        if (rawRows.isEmpty()) return FinancialTotalImportBundle(emptyList(), emptyList())
        val (headerMap, dataRows) = splitHeaderAndRows(
            rawRows,
            listOf("kategori", "nominal_masuk", "nominal_keluar", "uraian_pelanggan")
        )
        val transactions = mutableListOf<TransactionRecord>()
        val cashFlows = mutableListOf<CashFlowRecord>()

        dataRows.forEachIndexed { idx, row ->
            fun col(pos: Int, vararg names: String): String = readCol(row, headerMap, pos, *names)
            val kategori = col(0, "kategori", "jenis", "tipe")
            val id = col(1, "id_referensi", "id")
            val tanggal = normalizeDateCell(col(2, "tanggal")).ifBlank { Formatters.todayDate() }
            val waktu = col(3, "waktu").ifBlank { Formatters.currentTime() }
            val petugas = col(4, "kasir_petugas", "kasir", "petugas").ifBlank { "Owner" }
            val uraian = col(5, "uraian_pelanggan", "pelanggan", "uraian")
            val metode = col(6, "metode", "metode_bayar").ifBlank { "Tunai" }
            val masuk = kotlin.math.abs(parseLongCell(col(7, "nominal_masuk", "masuk", "debit")))
            val keluar = kotlin.math.abs(parseLongCell(col(8, "nominal_keluar", "keluar", "kredit")))
            val status = col(9, "status").ifBlank { "Selesai" }
            val ket = col(10, "keterangan", "catatan")

            when {
                kategori.contains("kas masuk", true) || (kategori.contains("masuk", true) && !kategori.contains("penjualan", true)) -> {
                    if (masuk > 0L) {
                        cashFlows.add(
                            CashFlowRecord(
                                idKas = id.ifBlank { Formatters.generateId("KAS") },
                                tanggal = tanggal,
                                waktu = waktu,
                                jenisTransaksi = "Masuk",
                                metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                nominal = masuk,
                                keterangan = uraian.ifBlank { ket }.ifBlank { "Impor Kas Masuk" },
                                inputOleh = petugas
                            )
                        )
                    }
                }
                kategori.contains("kas keluar", true) || kategori.contains("keluar", true) || keluar > 0L && masuk == 0L -> {
                    val amount = if (keluar > 0L) keluar else masuk
                    if (amount > 0L) {
                        cashFlows.add(
                            CashFlowRecord(
                                idKas = id.ifBlank { Formatters.generateId("KAS") },
                                tanggal = tanggal,
                                waktu = waktu,
                                jenisTransaksi = "Keluar",
                                metode = if (metode.contains("non", true)) "Non-Tunai" else "Tunai",
                                nominal = amount,
                                keterangan = uraian.ifBlank { ket }.ifBlank { "Impor Kas Keluar" },
                                inputOleh = petugas
                            )
                        )
                    }
                }
                masuk > 0L || uraian.isNotBlank() -> {
                    val parsedItems = parseCartItemsSummary(ket.substringAfter("|", ket)).ifEmpty {
                        listOf(
                            CartItem(
                                productId = "IMP-TOT-${idx + 1}",
                                kodeBarcode = "",
                                namaProduk = uraian.ifBlank { "Penjualan Impor" },
                                hargaJual = masuk,
                                qty = 1,
                                satuan = "trx"
                            )
                        )
                    }
                    val noteOnly = if (ket.contains("|")) ket.substringBefore("|").trim() else ket
                    val isDone = status.equals("Selesai", true) || status.equals("Lunas", true)
                    transactions.add(
                        TransactionRecord(
                            idTransaksi = id.ifBlank { Formatters.generateId("TRX") },
                            tanggal = tanggal,
                            waktu = waktu,
                            kasir = petugas,
                            metodePesanan = "Bayar Langsung",
                            metodeBayar = metode,
                            totalHarga = masuk,
                            bayar = if (isDone) masuk else 0L,
                            kembalian = 0L,
                            status = status,
                            detailItemJson = TransactionRecord.encodeDetailJson(
                                items = parsedItems,
                                customerName = uraian,
                                customerNote = noteOnly
                            )
                        )
                    )
                }
            }
        }
        return FinancialTotalImportBundle(transactions = transactions, cashFlows = cashFlows)
    }

    // --- Cell / Text / Date Parsing Utilities ---

    fun formatCartItemsSummary(items: List<CartItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString("; ") { item ->
            "${item.namaProduk} x${item.qty} @${item.hargaJual} (${item.satuan.ifBlank { "pcs" }})"
        }
    }

    fun parseCartItemsSummary(raw: String): List<CartItem> {
        val clean = raw.trim()
        if (clean.isBlank()) return emptyList()
        if (clean.startsWith("[")) {
            return TransactionRecord(
                idTransaksi = "", tanggal = "", waktu = "", kasir = "",
                metodePesanan = "", metodeBayar = "", totalHarga = 0L,
                bayar = 0L, kembalian = 0L, status = "", detailItemJson = clean
            ).parseItems()
        }
        val regex = Regex("""^(.+?)\s+x(\d+)\s*(?:@\s*([\d.,]+))?(?:\s*\(([^)]+)\))?$""", RegexOption.IGNORE_CASE)
        return clean.split(";").mapIndexedNotNull { idx, part ->
            val token = part.trim()
            if (token.isBlank()) return@mapIndexedNotNull null
            val m = regex.matchEntire(token)
            if (m != null) {
                val name = m.groupValues[1].trim()
                val qty = m.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val price = parseLongCell(m.groupValues[3]).coerceAtLeast(0L)
                val unit = m.groupValues[4].trim().ifBlank { "pcs" }
                CartItem(
                    productId = "IMP-SKU-${idx + 1}",
                    kodeBarcode = "",
                    namaProduk = name,
                    hargaJual = price,
                    qty = qty,
                    satuan = unit
                )
            } else {
                CartItem(
                    productId = "IMP-SKU-${idx + 1}",
                    kodeBarcode = "",
                    namaProduk = token,
                    hargaJual = 0L,
                    qty = 1,
                    satuan = "pcs"
                )
            }
        }
    }

    fun parseLongCell(raw: String?): Long {
        val s = raw.orEmpty()
            .replace("Rp", "", ignoreCase = true)
            .replace("IDR", "", ignoreCase = true)
            .trim()
        if (s.isBlank()) return 0L
        val negative = s.startsWith("-")
        val unsigned = s.removePrefix("-").removePrefix("+").trim()
        if (unsigned.matches(Regex("""^\d+\.\d{1,2}$"""))) {
            val v = unsigned.toDoubleOrNull()?.toLong() ?: 0L
            return if (negative) -v else v
        }
        if (unsigned.matches(Regex("""^\d+(,\d{1,2})?$""")) && unsigned.contains(",")) {
            val v = unsigned.replace(',', '.').toDoubleOrNull()?.toLong() ?: 0L
            return if (negative) -v else v
        }
        val digits = unsigned.filter { it.isDigit() }
        val v = digits.toLongOrNull() ?: 0L
        return if (negative) -v else v
    }

    fun parseSignedIntCell(raw: String?): Int {
        val v = parseLongCell(raw)
        return v.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    }

    fun normalizeDateCell(raw: String?): String {
        val s = raw.orEmpty().trim()
        if (s.isBlank()) return ""
        val serialCandidate = if (s.matches(Regex("""^\d+(\.0+)?$"""))) {
            s.toDoubleOrNull()?.toInt()
        } else null
        if (serialCandidate != null && serialCandidate in 20000..80000) {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
                set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, serialCandidate)
            }
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(cal.time)
        }
        val patterns = listOf("yyyy-MM-dd", "yyyy/MM/dd", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy-MM-dd HH:mm")
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = parser.parse(s.take(16))
                if (parsed != null) {
                    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
            }
        }
        return if (s.matches(Regex("""^\d{4}-\d{2}-\d{2}.*"""))) s.take(10) else ""
    }

    fun normalizeMonthCell(raw: String?): String {
        val s = raw.orEmpty().trim()
        if (s.isBlank()) return ""
        if (s.matches(Regex("""^\d{4}[-/]\d{2}([-/]\d{2}.*)?$"""))) {
            return s.take(7).replace('/', '-')
        }
        val mYMatch = Regex("""^(\d{1,2})[-/](\d{4})$""").matchEntire(s)
        if (mYMatch != null) {
            val m = mYMatch.groupValues[1].padStart(2, '0')
            val y = mYMatch.groupValues[2]
            return "$y-$m"
        }
        val normalizedDate = normalizeDateCell(s)
        return if (normalizedDate.length >= 7) normalizedDate.take(7) else ""
    }

    private fun splitHeaderAndRows(
        rawRows: List<List<String>>,
        knownHeaderKeys: List<String>
    ): Pair<Map<String, Int>, List<List<String>>> {
        val firstRow = rawRows.first()
        val normalized = firstRow.map { normalizeHeaderKey(it) }
        val isHeader = normalized.any { cell ->
            knownHeaderKeys.any { key -> cell == key || cell.contains(key) }
        }
        if (!isHeader) return emptyMap<String, Int>() to rawRows
        val map = buildMap {
            normalized.forEachIndexed { idx, key ->
                if (key.isNotBlank() && !containsKey(key)) {
                    put(key, idx)
                }
            }
        }
        return map to rawRows.drop(1)
    }

    private fun normalizeHeaderKey(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(" ", "_")
            .replace("-", "_")
            .replace("/", "_")
            .replace("(", "")
            .replace(")", "")

    private fun readCol(
        row: List<String>,
        headerMap: Map<String, Int>,
        fallbackPos: Int,
        vararg headerNames: String
    ): String {
        if (headerMap.isNotEmpty()) {
            for (name in headerNames) {
                val idx = headerMap[name]
                if (idx != null) {
                    return row.getOrNull(idx)?.trim().orEmpty()
                }
            }
        }
        return row.getOrNull(fallbackPos)?.trim().orEmpty()
    }
}
