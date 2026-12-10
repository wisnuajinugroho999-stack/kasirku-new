package com.example.data.remote

import com.example.domain.model.SupabaseOrgInfo
import com.example.domain.model.SupabaseProjectInfo
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * REST client for Supabase PostgREST + Storage APIs using OkHttp.
 * Handles bidirectional table sync, connection verification, image upload,
 * 1-click clipboard/snippet credential parsing, and SQL schema generation.
 */
object SupabaseSyncClient {

    const val DEFAULT_SUPABASE_URL = "https://rbcpjgppwyohfnsawpxi.supabase.co"
    const val PREFERRED_PROJECT_REF = "rbcpjgppwyohfnsawpxi"
    const val SUPABASE_SQL_EDITOR_URL =
        "https://supabase.com/dashboard/project/rbcpjgppwyohfnsawpxi/sql/new"
    const val SUPABASE_API_SETTINGS_URL =
        "https://supabase.com/dashboard/project/rbcpjgppwyohfnsawpxi/settings/api"
    const val SUPABASE_TOKENS_URL =
        "https://supabase.com/dashboard/account/tokens"
    const val SUPABASE_SIGNUP_URL =
        "https://supabase.com/dashboard/sign-up"
    const val STORAGE_BUCKET_IMAGES = "kasir-images"

    val ALL_REQUIRED_TABLES = listOf(
        "users",
        "customers",
        "products",
        "transactions",
        "cash_flows",
        "store_settings",
        "suppliers",
        "stock_movements",
        "stock_opname"
    )

    val SUPABASE_SCHEMA_SQL: String = """
        -- =====================================================
        -- KASIR KU - SCRIPT SQL SETUP DATABASE SUPABASE
        -- Tempel di: Supabase -> SQL Editor -> Run
        -- =====================================================

        -- 1. Tabel Users (Owner & Karyawan)
        CREATE TABLE IF NOT EXISTS public.users (
            id TEXT PRIMARY KEY,
            nama TEXT NOT NULL DEFAULT '',
            username TEXT NOT NULL DEFAULT '',
            password TEXT NOT NULL DEFAULT '',
            role TEXT NOT NULL DEFAULT 'Karyawan',
            email TEXT NOT NULL DEFAULT '',
            foto_url TEXT NOT NULL DEFAULT '',
            no_telepon TEXT NOT NULL DEFAULT ''
        );

        -- 2. Tabel Pelanggan
        CREATE TABLE IF NOT EXISTS public.customers (
            id TEXT PRIMARY KEY,
            nama TEXT NOT NULL DEFAULT '',
            no_telepon TEXT NOT NULL DEFAULT '',
            alamat TEXT NOT NULL DEFAULT '',
            catatan TEXT NOT NULL DEFAULT '',
            total_transaksi INTEGER NOT NULL DEFAULT 0,
            total_belanja BIGINT NOT NULL DEFAULT 0,
            total_hutang BIGINT NOT NULL DEFAULT 0,
            loyalty_points INTEGER NOT NULL DEFAULT 0,
            credit_balance BIGINT NOT NULL DEFAULT 0,
            tier_override TEXT NOT NULL DEFAULT '',
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 3. Tabel Produk
        CREATE TABLE IF NOT EXISTS public.products (
            id TEXT PRIMARY KEY,
            kode_barcode TEXT NOT NULL DEFAULT '',
            nama_produk TEXT NOT NULL DEFAULT '',
            kategori TEXT NOT NULL DEFAULT 'Umum',
            harga_beli BIGINT NOT NULL DEFAULT 0,
            harga_jual BIGINT NOT NULL DEFAULT 0,
            stok INTEGER NOT NULL DEFAULT 0,
            satuan TEXT NOT NULL DEFAULT 'pcs',
            foto_url TEXT NOT NULL DEFAULT '',
            expired_date TEXT NOT NULL DEFAULT '',
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 4. Tabel Transaksi
        CREATE TABLE IF NOT EXISTS public.transactions (
            id_transaksi TEXT PRIMARY KEY,
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            kasir TEXT NOT NULL DEFAULT '',
            metode_pesanan TEXT NOT NULL DEFAULT '',
            metode_bayar TEXT NOT NULL DEFAULT '-',
            total_harga BIGINT NOT NULL DEFAULT 0,
            bayar BIGINT NOT NULL DEFAULT 0,
            kembalian BIGINT NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'Selesai',
            detail_item_json TEXT NOT NULL DEFAULT '{}',
            customer_id TEXT,
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 5. Tabel Arus Kas
        CREATE TABLE IF NOT EXISTS public.cash_flows (
            id_kas TEXT PRIMARY KEY,
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            jenis_transaksi TEXT NOT NULL DEFAULT 'Masuk',
            metode TEXT NOT NULL DEFAULT 'Tunai',
            nominal BIGINT NOT NULL DEFAULT 0,
            keterangan TEXT NOT NULL DEFAULT '',
            input_oleh TEXT NOT NULL DEFAULT ''
        );

        -- 6. Tabel Pengaturan Toko & Printer + Layanan & Pajak
        CREATE TABLE IF NOT EXISTS public.store_settings (
            id INTEGER PRIMARY KEY DEFAULT 1,
            nama_warung TEXT NOT NULL DEFAULT 'Warung Kasir KU',
            alamat TEXT NOT NULL DEFAULT '',
            no_telepon TEXT NOT NULL DEFAULT '',
            catatan_struk TEXT NOT NULL DEFAULT 'Terima kasih telah berbelanja!',
            logo_url TEXT NOT NULL DEFAULT '',
            printer_modul TEXT NOT NULL DEFAULT 'v1',
            printer_tipe TEXT NOT NULL DEFAULT 'Bluetooth',
            kertas_ukuran TEXT NOT NULL DEFAULT '58mm',
            tampil_alamat BOOLEAN NOT NULL DEFAULT TRUE,
            tampil_telp BOOLEAN NOT NULL DEFAULT TRUE,
            service_fee_enabled BOOLEAN NOT NULL DEFAULT FALSE,
            service_fee_name TEXT NOT NULL DEFAULT 'Biaya Layanan',
            service_fee_type TEXT NOT NULL DEFAULT 'NOMINAL',
            service_fee_value BIGINT NOT NULL DEFAULT 0,
            tax_enabled BOOLEAN NOT NULL DEFAULT FALSE,
            tax_name TEXT NOT NULL DEFAULT 'Pajak',
            tax_percent DOUBLE PRECISION NOT NULL DEFAULT 0
        );

        -- 7. Tabel Supplier (Gudang)
        CREATE TABLE IF NOT EXISTS public.suppliers (
            id TEXT PRIMARY KEY,
            nama TEXT NOT NULL DEFAULT '',
            kontak TEXT NOT NULL DEFAULT '',
            no_telepon TEXT NOT NULL DEFAULT '',
            alamat TEXT NOT NULL DEFAULT '',
            kategori_pasokan TEXT NOT NULL DEFAULT '',
            catatan TEXT NOT NULL DEFAULT '',
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 8. Tabel Mutasi Stok / Kartu Stok Gudang
        CREATE TABLE IF NOT EXISTS public.stock_movements (
            id TEXT PRIMARY KEY,
            product_id TEXT NOT NULL DEFAULT '',
            nama_produk TEXT NOT NULL DEFAULT '',
            jenis TEXT NOT NULL DEFAULT 'MASUK',
            qty_perubahan INTEGER NOT NULL DEFAULT 0,
            stok_sebelum INTEGER NOT NULL DEFAULT 0,
            stok_sesudah INTEGER NOT NULL DEFAULT 0,
            harga_satuan BIGINT NOT NULL DEFAULT 0,
            supplier_id TEXT NOT NULL DEFAULT '',
            supplier_nama TEXT NOT NULL DEFAULT '',
            no_referensi TEXT NOT NULL DEFAULT '',
            catatan TEXT NOT NULL DEFAULT '',
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            petugas TEXT NOT NULL DEFAULT '',
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 9. Tabel Riwayat Stock Opname Gudang
        CREATE TABLE IF NOT EXISTS public.stock_opname (
            id TEXT PRIMARY KEY,
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            product_id TEXT NOT NULL DEFAULT '',
            nama_produk TEXT NOT NULL DEFAULT '',
            stok_sistem INTEGER NOT NULL DEFAULT 0,
            stok_fisik INTEGER NOT NULL DEFAULT 0,
            selisih INTEGER NOT NULL DEFAULT 0,
            nilai_selisih BIGINT NOT NULL DEFAULT 0,
            catatan TEXT NOT NULL DEFAULT '',
            petugas TEXT NOT NULL DEFAULT ''
        );

        -- 10. Tabel Pengaturan Diskon Produk
        CREATE TABLE IF NOT EXISTS public.product_discounts (
            product_id TEXT PRIMARY KEY,
            product_name TEXT NOT NULL DEFAULT '',
            discount_type TEXT NOT NULL DEFAULT 'PERCENT',
            discount_value BIGINT NOT NULL DEFAULT 0,
            active BOOLEAN NOT NULL DEFAULT TRUE,
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 11. Tabel Log Aktivitas Karyawan
        CREATE TABLE IF NOT EXISTS public.activity_logs (
            id TEXT PRIMARY KEY,
            user_id TEXT NOT NULL DEFAULT '',
            user_name TEXT NOT NULL DEFAULT '',
            user_role TEXT NOT NULL DEFAULT '',
            category TEXT NOT NULL DEFAULT '',
            action_title TEXT NOT NULL DEFAULT '',
            description TEXT NOT NULL DEFAULT '',
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            created_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 12. Tabel Tutup Kasir (Rekap Shift)
        CREATE TABLE IF NOT EXISTS public.tutup_kasir (
            id TEXT PRIMARY KEY,
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            kasir TEXT NOT NULL DEFAULT '',
            modal_awal BIGINT NOT NULL DEFAULT 0,
            penjualan_tunai BIGINT NOT NULL DEFAULT 0,
            penjualan_non_tunai BIGINT NOT NULL DEFAULT 0,
            kas_masuk_tunai BIGINT NOT NULL DEFAULT 0,
            kas_keluar_tunai BIGINT NOT NULL DEFAULT 0,
            kas_seharusnya BIGINT NOT NULL DEFAULT 0,
            kas_fisik BIGINT NOT NULL DEFAULT 0,
            selisih BIGINT NOT NULL DEFAULT 0,
            total_transaksi INTEGER NOT NULL DEFAULT 0,
            catatan TEXT NOT NULL DEFAULT '',
            created_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 13. Tabel Voucher & Promo Loyalty
        CREATE TABLE IF NOT EXISTS public.promo_vouchers (
            id TEXT PRIMARY KEY,
            code TEXT NOT NULL DEFAULT '',
            name TEXT NOT NULL DEFAULT '',
            discount_type TEXT NOT NULL DEFAULT 'PERCENT',
            discount_value BIGINT NOT NULL DEFAULT 0,
            min_purchase BIGINT NOT NULL DEFAULT 0,
            max_discount BIGINT NOT NULL DEFAULT 0,
            quota INTEGER NOT NULL DEFAULT 0,
            used_count INTEGER NOT NULL DEFAULT 0,
            expiry_date TEXT NOT NULL DEFAULT '',
            min_tier TEXT NOT NULL DEFAULT 'REGULER',
            active BOOLEAN NOT NULL DEFAULT TRUE,
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 14. Tabel Retur Penjualan & Penyesuaian Nota
        CREATE TABLE IF NOT EXISTS public.sales_returns (
            id TEXT PRIMARY KEY,
            transaction_id TEXT NOT NULL DEFAULT '',
            customer_id TEXT,
            customer_name TEXT NOT NULL DEFAULT '',
            customer_phone TEXT NOT NULL DEFAULT '',
            tanggal TEXT NOT NULL DEFAULT '',
            waktu TEXT NOT NULL DEFAULT '',
            kasir TEXT NOT NULL DEFAULT '',
            resolution_mode TEXT NOT NULL DEFAULT 'REFUND_CASH',
            payment_method TEXT NOT NULL DEFAULT 'Tunai',
            alasan TEXT NOT NULL DEFAULT '',
            catatan TEXT NOT NULL DEFAULT '',
            returned_items_json TEXT NOT NULL DEFAULT '[]',
            exchange_items_json TEXT NOT NULL DEFAULT '[]',
            total_return_value BIGINT NOT NULL DEFAULT 0,
            total_exchange_value BIGINT NOT NULL DEFAULT 0,
            net_adjustment_amount BIGINT NOT NULL DEFAULT 0,
            stock_restored_count INTEGER NOT NULL DEFAULT 0,
            created_at_ms BIGINT NOT NULL DEFAULT 0,
            updated_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 15. Tabel Riwayat Item Custom POS (Autocomplete)
        CREATE TABLE IF NOT EXISTS public.custom_items_history (
            id TEXT PRIMARY KEY,
            nama_produk TEXT NOT NULL DEFAULT '',
            satuan TEXT NOT NULL DEFAULT 'pcs',
            harga_terakhir BIGINT NOT NULL DEFAULT 0,
            usage_count INTEGER NOT NULL DEFAULT 1,
            last_used_at_ms BIGINT NOT NULL DEFAULT 0
        );

        -- 16. Tabel Koin Client, Registrasi Cloud (1x), & Mutasi Koin
        CREATE TABLE IF NOT EXISTS public.coin_clients (
            no_wa TEXT PRIMARY KEY,
            customer_name TEXT NOT NULL DEFAULT '',
            coin_free INTEGER NOT NULL DEFAULT 300,
            coin_reguler INTEGER NOT NULL DEFAULT 0,
            coin_cadangan INTEGER NOT NULL DEFAULT 100,
            total_coins INTEGER GENERATED ALWAYS AS (GREATEST(0, coin_free + coin_reguler + coin_cadangan)) STORED,
            is_unlimited BOOLEAN NOT NULL DEFAULT FALSE,
            unlimited_until TIMESTAMPTZ,
            stop_next_day BOOLEAN NOT NULL DEFAULT FALSE,
            is_blocked_next_day BOOLEAN NOT NULL DEFAULT FALSE,
            updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
        );

        CREATE TABLE IF NOT EXISTS public.coin_cloud_registrations (
            no_wa TEXT PRIMARY KEY,
            ref_code TEXT NOT NULL DEFAULT '',
            coins_charged INTEGER NOT NULL DEFAULT 100,
            registered_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
        );

        CREATE TABLE IF NOT EXISTS public.coin_mutations (
            id TEXT PRIMARY KEY,
            no_wa TEXT NOT NULL,
            action_type TEXT NOT NULL,
            delta_coins INTEGER NOT NULL,
            balance_after INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'SUCCESS',
            ref_code TEXT NOT NULL DEFAULT '',
            description TEXT NOT NULL DEFAULT '',
            created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
            created_at_ms BIGINT NOT NULL DEFAULT (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT
        );

        -- Fungsi normalisasi nomor HP Indonesia ke format standar 628xxx
        CREATE OR REPLACE FUNCTION public.normalize_id_phone_628(raw TEXT)
        RETURNS TEXT
        LANGUAGE plpgsql
        IMMUTABLE
        AS $$
        DECLARE
            digits TEXT;
        BEGIN
            digits := regexp_replace(COALESCE(raw, ''), '\D', '', 'g');
            IF digits = '' THEN
                RETURN '';
            END IF;
            IF digits LIKE '6208%' THEN
                digits := '62' || substr(digits, 4);
            ELSIF digits LIKE '08%' THEN
                digits := '62' || substr(digits, 2);
            ELSIF digits LIKE '8%' THEN
                digits := '62' || digits;
            END IF;
            IF digits LIKE '628%' AND length(digits) BETWEEN 11 AND 15 THEN
                RETURN digits;
            END IF;
            RETURN '';
        END;
        $$;

        -- Fungsi RPC atomik untuk pemotongan koin aksi (Tambah Karyawan = 75, Daftar Cloud 1x = 100)
        CREATE OR REPLACE FUNCTION public.rpc_client_consume_action_coins(
            p_no_wa TEXT,
            p_action_type TEXT,
            p_cost INTEGER DEFAULT NULL,
            p_ref_code TEXT DEFAULT '',
            p_app_signature TEXT DEFAULT ''
        )
        RETURNS JSONB
        LANGUAGE plpgsql
        SECURITY DEFINER
        AS $$
        DECLARE
            v_digits TEXT;
            v_phone08 TEXT;
            v_action TEXT := UPPER(TRIM(COALESCE(p_action_type, '')));
            v_ref TEXT := TRIM(COALESCE(p_ref_code, ''));
            v_cost INTEGER;
            v_client RECORD;
            v_available INTEGER;
            v_rem INTEGER;
            v_take_free INTEGER := 0;
            v_take_reg INTEGER := 0;
            v_take_cad INTEGER := 0;
            v_new_total INTEGER := 0;
            v_existing_mut RECORD;
        BEGIN
            v_digits := regexp_replace(COALESCE(p_no_wa, ''), '\D', '', 'g');
            IF v_digits LIKE '6208%' THEN
                v_phone08 := '0' || substr(v_digits, 4);
            ELSIF v_digits LIKE '62%' THEN
                v_phone08 := '0' || substr(v_digits, 3);
            ELSIF v_digits LIKE '8%' THEN
                v_phone08 := '0' || v_digits;
            ELSE
                v_phone08 := v_digits;
            END IF;
            IF v_phone08 NOT LIKE '08%' OR length(v_phone08) NOT BETWEEN 10 AND 14 THEN
                RETURN jsonb_build_object('success', FALSE, 'message', 'Nomor WhatsApp 08... tidak valid.');
            END IF;

            IF v_action = 'ADD_KARYAWAN' THEN
                v_cost := COALESCE(p_cost, 75);
            ELSIF v_action = 'REGISTER_CLOUD' THEN
                v_cost := COALESCE(p_cost, 100);
            ELSE
                v_cost := GREATEST(1, COALESCE(p_cost, 1));
            END IF;

            INSERT INTO public.coin_clients (no_wa) VALUES (v_phone08) ON CONFLICT (no_wa) DO NOTHING;

            SELECT * INTO v_client
            FROM public.coin_clients
            WHERE no_wa = v_phone08
            FOR UPDATE;

            -- Idempotency check by ref_code
            IF v_ref <> '' THEN
                SELECT * INTO v_existing_mut
                FROM public.coin_mutations
                WHERE no_wa = v_phone08 AND ref_code = v_ref AND action_type = v_action
                LIMIT 1;
                IF FOUND THEN
                    v_new_total := GREATEST(0, COALESCE(v_client.coin_free, 0) + COALESCE(v_client.coin_reguler, 0) + COALESCE(v_client.coin_cadangan, 0));
                    RETURN jsonb_build_object(
                        'success', TRUE,
                        'action_type', v_action,
                        'coins_charged', ABS(v_existing_mut.delta_coins),
                        'already_processed', TRUE,
                        'client', jsonb_build_object(
                            'no_wa', v_phone08,
                            'coin_free', v_client.coin_free,
                            'coin_reguler', v_client.coin_reguler,
                            'coin_cadangan', v_client.coin_cadangan,
                            'total_coins', v_new_total,
                            'is_unlimited', COALESCE(v_client.is_unlimited, FALSE)
                        ),
                        'message', 'Permintaan sudah diproses sebelumnya.'
                    );
                END IF;
            END IF;

            -- Cek apakah cloud sudah pernah didaftarkan sebelumnya (potongan 100 koin hanya 1x per akun)
            IF v_action = 'REGISTER_CLOUD' AND EXISTS (SELECT 1 FROM public.coin_cloud_registrations WHERE no_wa = v_phone08) THEN
                v_new_total := GREATEST(0, COALESCE(v_client.coin_free, 0) + COALESCE(v_client.coin_reguler, 0) + COALESCE(v_client.coin_cadangan, 0));
                RETURN jsonb_build_object(
                    'success', TRUE,
                    'action_type', v_action,
                    'coins_charged', 0,
                    'already_registered', TRUE,
                    'client', jsonb_build_object(
                        'no_wa', v_phone08,
                        'coin_free', v_client.coin_free,
                        'coin_reguler', v_client.coin_reguler,
                        'coin_cadangan', v_client.coin_cadangan,
                        'total_coins', v_new_total,
                        'is_unlimited', COALESCE(v_client.is_unlimited, FALSE)
                    ),
                    'message', 'Cloud sudah terdaftar sebelumnya (0 Koin dipotong).'
                );
            END IF;

            v_available := GREATEST(0, COALESCE(v_client.coin_free, 0) + COALESCE(v_client.coin_reguler, 0) + COALESCE(v_client.coin_cadangan, 0));

            IF COALESCE(v_client.is_unlimited, FALSE) THEN
                IF v_action = 'REGISTER_CLOUD' THEN
                    INSERT INTO public.coin_cloud_registrations (no_wa, ref_code, coins_charged)
                    VALUES (v_phone08, v_ref, 0) ON CONFLICT (no_wa) DO NOTHING;
                END IF;
                INSERT INTO public.coin_mutations (id, no_wa, action_type, delta_coins, balance_after, status, ref_code, description)
                VALUES (md5(v_phone08 || v_action || clock_timestamp()::TEXT), v_phone08, v_action, 0, v_available, 'SUCCESS', v_ref, 'Unlimited aktif');
                RETURN jsonb_build_object(
                    'success', TRUE,
                    'action_type', v_action,
                    'coins_charged', 0,
                    'client', jsonb_build_object(
                        'no_wa', v_phone08,
                        'coin_free', v_client.coin_free,
                        'coin_reguler', v_client.coin_reguler,
                        'coin_cadangan', v_client.coin_cadangan,
                        'total_coins', v_available,
                        'is_unlimited', TRUE
                    ),
                    'message', 'Akun Unlimited aktif (0 Koin dipotong).'
                );
            END IF;

            IF v_available < v_cost THEN
                INSERT INTO public.coin_mutations (id, no_wa, action_type, delta_coins, balance_after, status, ref_code, description)
                VALUES (md5(v_phone08 || v_action || clock_timestamp()::TEXT), v_phone08, v_action, 0, v_available, 'REJECTED_INSUFFICIENT', v_ref, 'Saldo koin tidak mencukupi');
                RETURN jsonb_build_object(
                    'success', FALSE,
                    'message', format('Saldo Coin tidak mencukupi (%s Koin dibutuhkan, sisa %s Koin).', v_cost, v_available)
                );
            END IF;

            v_rem := v_cost;
            v_take_free := LEAST(GREATEST(0, v_client.coin_free), v_rem);
            v_rem := v_rem - v_take_free;
            v_take_reg := LEAST(GREATEST(0, v_client.coin_reguler), v_rem);
            v_rem := v_rem - v_take_reg;
            v_take_cad := LEAST(GREATEST(0, v_client.coin_cadangan), v_rem);

            UPDATE public.coin_clients
            SET coin_free = GREATEST(0, coin_free - v_take_free),
                coin_reguler = GREATEST(0, coin_reguler - v_take_reg),
                coin_cadangan = GREATEST(0, coin_cadangan - v_take_cad),
                updated_at = NOW()
            WHERE no_wa = v_phone08;

            v_new_total := v_available - v_cost;

            IF v_action = 'REGISTER_CLOUD' THEN
                INSERT INTO public.coin_cloud_registrations (no_wa, ref_code, coins_charged)
                VALUES (v_phone08, v_ref, v_cost) ON CONFLICT (no_wa) DO NOTHING;
            END IF;

            INSERT INTO public.coin_mutations (id, no_wa, action_type, delta_coins, balance_after, status, ref_code, description)
            VALUES (
                md5(v_phone08 || v_action || clock_timestamp()::TEXT),
                v_phone08,
                v_action,
                -v_cost,
                v_new_total,
                'SUCCESS',
                v_ref,
                format('Potong %s koin untuk %s', v_cost, v_action)
            );

            RETURN jsonb_build_object(
                'success', TRUE,
                'action_type', v_action,
                'coins_charged', v_cost,
                'client', jsonb_build_object(
                    'no_wa', v_phone08,
                    'coin_free', GREATEST(0, v_client.coin_free - v_take_free),
                    'coin_reguler', GREATEST(0, v_client.coin_reguler - v_take_reg),
                    'coin_cadangan', GREATEST(0, v_client.coin_cadangan - v_take_cad),
                    'total_coins', v_new_total,
                    'is_unlimited', FALSE
                ),
                'message', format('%s Koin berhasil dipotong.', v_cost)
            );
        END;
        $$;

        -- Fungsi RPC atomik penyesuaian stok produk agar aman multi-perangkat
        CREATE OR REPLACE FUNCTION public.adjust_product_stock(
            p_product_id TEXT,
            p_delta_qty INTEGER
        )
        RETURNS INTEGER
        LANGUAGE plpgsql
        SECURITY DEFINER
        AS $$
        DECLARE
            v_curr INTEGER;
            v_next INTEGER;
        BEGIN
            SELECT stok INTO v_curr
            FROM public.products
            WHERE id = p_product_id
            FOR UPDATE;
            IF NOT FOUND THEN
                RETURN NULL;
            END IF;
            IF v_curr < 0 THEN
                RETURN v_curr;
            END IF;
            v_next := GREATEST(0, v_curr + COALESCE(p_delta_qty, 0));
            UPDATE public.products
            SET stok = v_next,
                updated_at_ms = (EXTRACT(EPOCH FROM NOW()) * 1000)::BIGINT
            WHERE id = p_product_id;
            RETURN v_next;
        END;
        $$;

        -- Aktifkan RLS & Buka Akses Anon Key Aplikasi POS
        ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.customers ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.products ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.transactions ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.cash_flows ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.store_settings ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.suppliers ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.stock_movements ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.stock_opname ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.product_discounts ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.activity_logs ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.tutup_kasir ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.promo_vouchers ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.sales_returns ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.custom_items_history ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.coin_clients ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.coin_cloud_registrations ENABLE ROW LEVEL SECURITY;
        ALTER TABLE public.coin_mutations ENABLE ROW LEVEL SECURITY;

        DO $$
        DECLARE tbl TEXT;
        BEGIN
            FOREACH tbl IN ARRAY ARRAY[
                'users','customers','products','transactions','cash_flows',
                'store_settings','suppliers','stock_movements','stock_opname',
                'product_discounts','activity_logs','tutup_kasir',
                'promo_vouchers','sales_returns','custom_items_history',
                'coin_clients','coin_cloud_registrations','coin_mutations'
            ] LOOP
                EXECUTE format('DROP POLICY IF EXISTS "kasir_ku_allow_all" ON public.%I;', tbl);
                EXECUTE format('CREATE POLICY "kasir_ku_allow_all" ON public.%I FOR ALL USING (true) WITH CHECK (true);', tbl);
            END LOOP;
        END $$;

        -- Migrasi kolom tambahan jika tabel versi lama sudah ada
        ALTER TABLE public.users ADD COLUMN IF NOT EXISTS no_telepon TEXT NOT NULL DEFAULT '';
        CREATE UNIQUE INDEX IF NOT EXISTS idx_users_unique_normalized_phone
            ON public.users (public.normalize_id_phone_628(no_telepon))
            WHERE public.normalize_id_phone_628(no_telepon) <> '';
        ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS loyalty_points INTEGER NOT NULL DEFAULT 0;
        ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS credit_balance BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS tier_override TEXT NOT NULL DEFAULT '';
        ALTER TABLE public.customers ADD COLUMN IF NOT EXISTS updated_at_ms BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.products ADD COLUMN IF NOT EXISTS expired_date TEXT NOT NULL DEFAULT '';
        ALTER TABLE public.products ADD COLUMN IF NOT EXISTS updated_at_ms BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.transactions ADD COLUMN IF NOT EXISTS customer_id TEXT;
        ALTER TABLE public.transactions ADD COLUMN IF NOT EXISTS updated_at_ms BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.suppliers ADD COLUMN IF NOT EXISTS updated_at_ms BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.stock_movements ADD COLUMN IF NOT EXISTS updated_at_ms BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS service_fee_enabled BOOLEAN NOT NULL DEFAULT FALSE;
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS service_fee_name TEXT NOT NULL DEFAULT 'Biaya Layanan';
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS service_fee_type TEXT NOT NULL DEFAULT 'NOMINAL';
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS service_fee_value BIGINT NOT NULL DEFAULT 0;
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS tax_enabled BOOLEAN NOT NULL DEFAULT FALSE;
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS tax_name TEXT NOT NULL DEFAULT 'Pajak';
        ALTER TABLE public.store_settings ADD COLUMN IF NOT EXISTS tax_percent DOUBLE PRECISION NOT NULL DEFAULT 0;

        -- Seed akun Owner default & Pengaturan Toko awal (nama owner kosong agar custom user tidak tertimpa)
        INSERT INTO public.users (id, nama, username, password, role, email, foto_url, no_telepon)
        VALUES ('USR-OWNER', '', 'owner', 'owner123', 'Owner', 'supabase@kasirku.app', '', '')
        ON CONFLICT (id) DO NOTHING;

        INSERT INTO public.store_settings (id, nama_warung, catatan_struk)
        VALUES (1, 'Warung Kasir KU', 'Terima kasih telah berbelanja!')
        ON CONFLICT (id) DO NOTHING;

        -- Bucket Storage Publik untuk Foto Produk & Logo Toko
        INSERT INTO storage.buckets (id, name, public)
        VALUES ('kasir-images', 'kasir-images', true)
        ON CONFLICT (id) DO NOTHING;

        DROP POLICY IF EXISTS "kasir_images_public_read" ON storage.objects;
        CREATE POLICY "kasir_images_public_read" ON storage.objects
            FOR SELECT USING (bucket_id = 'kasir-images');

        DROP POLICY IF EXISTS "kasir_images_public_insert" ON storage.objects;
        CREATE POLICY "kasir_images_public_insert" ON storage.objects
            FOR INSERT WITH CHECK (bucket_id = 'kasir-images');

        DROP POLICY IF EXISTS "kasir_images_public_update" ON storage.objects;
        CREATE POLICY "kasir_images_public_update" ON storage.objects
            FOR UPDATE USING (bucket_id = 'kasir-images');
    """.trimIndent()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun executeWithRetry(request: Request, maxRetries: Int = 2): Response {
        var attempt = 0
        var lastErr: IOException? = null
        while (attempt <= maxRetries) {
            try {
                val resp = client.newCall(request).execute()
                if ((resp.code in 500..504 || resp.code == 429) && attempt < maxRetries) {
                    resp.close()
                    Thread.sleep(if (attempt == 0) 250L else 650L)
                    attempt++
                    continue
                }
                return resp
            } catch (e: IOException) {
                lastErr = e
                if (attempt >= maxRetries) throw e
                runCatching { Thread.sleep(if (attempt == 0) 250L else 650L) }
                attempt++
            }
        }
        throw lastErr ?: IOException("Koneksi gagal setelah percobaan ulang.")
    }

    fun pingProject(baseUrl: String, anonKey: String): Long {
        val url = baseUrl.trim().trimEnd('/')
        if (!url.startsWith("https://")) {
            throw IllegalStateException("URL Supabase harus diawali https://")
        }
        val cleanKey = normalizeAnonKey(anonKey)
        if (cleanKey.isBlank() || isManagementToken(cleanKey)) {
            throw IllegalStateException("Anon Key Supabase belum dikonfigurasi.")
        }
        val startMs = System.currentTimeMillis()
        val probes = listOf(
            "$url/rest/v1/store_settings?select=id&limit=1",
            "$url/rest/v1/users?select=id&limit=1",
            "$url/rest/v1/products?select=id&limit=1",
            "$url/rest/v1/"
        )
        var lastError: Exception? = null
        for ((idx, probeUrl) in probes.withIndex()) {
            val req = Request.Builder()
                .url(probeUrl)
                .addSupabaseAuthHeaders(cleanKey)
                .get()
                .build()
            try {
                executeWithRetry(req, maxRetries = 1).use { resp ->
                    if (resp.isSuccessful) {
                        return (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                    }
                    val body = resp.body?.string().orEmpty()
                    val err = buildReadableSupabaseError(resp.code, if (idx < 3) "database" else "rest", body)
                    if (resp.code == 401 || resp.code == 403) {
                        throw err
                    }
                    lastError = err
                }
            } catch (io: IOException) {
                throw io
            }
        }
        throw lastError ?: IOException("Server Supabase tidak merespons ping.")
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val URL_REGEX = Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co")
    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")
    private val PUBLISHABLE_REGEX = Regex("sb_publishable_[A-Za-z0-9_-]+")
    private val SBP_TOKEN_REGEX = Regex("sbp_[A-Za-z0-9._:-]+")

    fun extractManagementToken(raw: String): String {
        val cleaned = raw
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .trim()
        return SBP_TOKEN_REGEX.find(cleaned)?.value?.trim().orEmpty()
    }

    fun isManagementToken(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return false
        if (JWT_REGEX.containsMatchIn(trimmed) || PUBLISHABLE_REGEX.containsMatchIn(trimmed)) return false
        return extractManagementToken(trimmed).isNotBlank()
    }

    /**
     * Parses raw text/clipboard snippet or single key/token into (normalizedUrl, keyOrToken).
     * Supports:
     * - Supabase Personal Access Token (`sbp_...`) for automatic URL + Anon Key discovery
     * - Full snippet containing both URL + JWT/publishable key (or JSON / .env lines)
     * - Raw anon/publishable key alone (falls back to [fallbackUrl])
     */
    fun parseQuickConfigInput(
        rawInput: String,
        fallbackUrl: String = DEFAULT_SUPABASE_URL
    ): Pair<String, String> {
        val text = rawInput.trim()
        val cleanFallback = fallbackUrl.trim().trimEnd('/').ifBlank { DEFAULT_SUPABASE_URL }
        if (text.isBlank()) return cleanFallback to ""

        val detectedUrl = URL_REGEX.find(text)?.value?.trimEnd('/') ?: cleanFallback
        val detectedKey = SBP_TOKEN_REGEX.find(text)?.value
            ?: JWT_REGEX.find(text)?.value
            ?: PUBLISHABLE_REGEX.find(text)?.value
            ?: run {
                // Handle single line like SUPABASE_ANON_KEY=xxx or raw non-URL token
                val envLine = text.lines()
                    .firstOrNull {
                        (it.contains("ANON", ignoreCase = true) ||
                            it.contains("TOKEN", ignoreCase = true) ||
                            it.contains("KEY", ignoreCase = true)) && it.contains("=")
                    }
                    ?.substringAfter("=")
                    ?.trim()
                    ?.removeSurrounding("\"")
                    ?.removeSurrounding("'")
                when {
                    !envLine.isNullOrBlank() -> envLine
                    !text.contains(" ") && !text.startsWith("http", ignoreCase = true) -> text
                    else -> ""
                }
            }
        return detectedUrl to detectedKey.trim()
    }

    fun normalizeAnonKey(rawKey: String?): String {
        val trimmed = rawKey?.trim().orEmpty()
        return if (trimmed.equals("PASTE_SUPABASE_ANON_KEY_HERE", ignoreCase = true) ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.contains("••••") ||
            trimmed.contains("...") ||
            trimmed.contains("****")
        ) {
            ""
        } else {
            trimmed
        }
    }

    fun buildKasirShareSnippet(url: String, anonKey: String): String =
        "SUPABASE_URL=${url.trim().trimEnd('/')}\nSUPABASE_ANON_KEY=${anonKey.trim()}"

    fun extractSupabaseUrl(rawInput: String): String =
        URL_REGEX.find(rawInput.trim())?.value?.trimEnd('/').orEmpty()

    fun extractAnonKeyOnly(rawInput: String): String {
        val text = rawInput.trim()
        if (text.isBlank()) return ""
        return JWT_REGEX.find(text)?.value
            ?: PUBLISHABLE_REGEX.find(text)?.value
            ?: run {
                val envLine = text.lines()
                    .firstOrNull {
                        (it.contains("ANON", ignoreCase = true) ||
                            it.contains("KEY", ignoreCase = true)) && it.contains("=")
                    }
                    ?.substringAfter("=")
                    ?.trim()
                    ?.removeSurrounding("\"")
                    ?.removeSurrounding("'")
                when {
                    !envLine.isNullOrBlank() -> envLine
                    !text.contains(" ") && !text.startsWith("http", ignoreCase = true) -> text
                    else -> ""
                }
            }
    }

    fun parseProjectsAndApiKey(
        projectsJson: String,
        apiKeysJsonProvider: (projectRef: String) -> String,
        preferredRef: String = PREFERRED_PROJECT_REF
    ): Pair<String, String> {
        val projects = runCatching { JSONArray(projectsJson.trim()) }.getOrElse {
            throw IllegalStateException("Respons daftar project Supabase tidak valid.")
        }
        if (projects.length() == 0) {
            throw IllegalStateException("Akun Supabase Anda belum memiliki project. Buat project terlebih dahulu di dashboard Supabase.")
        }

        val candidates = (0 until projects.length()).mapNotNull { idx ->
            projects.optJSONObject(idx)
        }
        val selected = candidates.firstOrNull {
            it.optString("id").equals(preferredRef, ignoreCase = true)
        } ?: candidates.firstOrNull {
            it.optString("status").equals("ACTIVE_HEALTHY", ignoreCase = true)
        } ?: candidates.firstOrNull()
            ?: throw IllegalStateException("Project Supabase tidak ditemukan di akun ini.")

        val projectRef = selected.optString("id").trim()
        if (projectRef.isBlank()) {
            throw IllegalStateException("ID project Supabase kosong.")
        }

        val keysRaw = apiKeysJsonProvider(projectRef).trim()
        val apiKeys = runCatching { JSONArray(keysRaw) }.getOrElse {
            throw IllegalStateException("Respons API Key Supabase tidak valid.")
        }
        val keyObjects = (0 until apiKeys.length()).mapNotNull { idx ->
            apiKeys.optJSONObject(idx)
        }.filter { obj ->
            val key = obj.optString("api_key").trim()
            key.length >= 20 &&
                !key.contains("••••") &&
                !key.contains("****")
        }
        val chosenKeyObj = keyObjects.firstOrNull {
            it.optString("name").equals("anon", ignoreCase = true)
        } ?: keyObjects.firstOrNull {
            it.optString("type").equals("publishable", ignoreCase = true)
        } ?: keyObjects.firstOrNull { obj ->
            val name = obj.optString("name").lowercase()
            name.contains("anon") || name.contains("publishable")
        } ?: keyObjects.firstOrNull { obj ->
            val k = obj.optString("api_key").trim()
            k.startsWith("eyJ") || k.startsWith("sb_publishable_")
        } ?: throw IllegalStateException(
            "Anon / Publishable Key lengkap untuk project '$projectRef' tidak ditemukan. Pastikan token sbp_... memiliki izin baca API Key atau gunakan Pengaturan Manual."
        )

        val resolvedKey = chosenKeyObj.optString("api_key").trim()
        val resolvedUrl = "https://$projectRef.supabase.co"
        return resolvedUrl to resolvedKey
    }

    fun fetchProjectCredentials(
        managementToken: String,
        preferredRef: String = PREFERRED_PROJECT_REF
    ): Pair<String, String> {
        val cleanToken = extractManagementToken(managementToken)
        if (cleanToken.isBlank()) {
            throw IllegalArgumentException("Format Access Token harus mengandung kode 'sbp_...'.")
        }

        val projectsReq = Request.Builder()
            .url("https://api.supabase.com/v1/projects")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()

        val projectsBody = client.newCall(projectsReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException(
                    "Token Akun Supabase (sbp_...) tidak valid atau kedaluwarsa. Buat token baru di Supabase -> Account -> Access Tokens."
                )
            }
            if (!resp.isSuccessful) {
                throw IOException("Gagal membaca daftar project Supabase (HTTP ${resp.code}): ${body.take(180)}")
            }
            body
        }

        return parseProjectsAndApiKey(
            projectsJson = projectsBody,
            preferredRef = preferredRef,
            apiKeysJsonProvider = { ref ->
                val keysReq = Request.Builder()
                    .url("https://api.supabase.com/v1/projects/$ref/api-keys?reveal=true")
                    .addHeader("Authorization", "Bearer $cleanToken")
                    .addHeader("Accept", "application/json")
                    .get()
                    .build()
                client.newCall(keysReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.code == 401 || resp.code == 403) {
                        throw IllegalStateException(
                            "Token Supabase tidak memiliki izin membaca API Key project '$ref'."
                        )
                    }
                    if (!resp.isSuccessful) {
                        throw IOException("Gagal mengambil Anon Key project '$ref' (HTTP ${resp.code}): ${body.take(180)}")
                    }
                    body
                }
            }
        )
    }

    internal fun parseOrganizationsJson(rawJson: String): List<SupabaseOrgInfo> {
        val arr = runCatching { JSONArray(rawJson.trim()) }.getOrElse {
            throw IllegalStateException("Respons organisasi Supabase tidak valid.")
        }
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").trim()
            if (id.isBlank()) return@mapNotNull null
            SupabaseOrgInfo(
                id = id,
                name = obj.optString("name", id).ifBlank { id }
            )
        }
    }

    internal fun parseProjectsListJson(rawJson: String): List<SupabaseProjectInfo> {
        val arr = runCatching { JSONArray(rawJson.trim()) }.getOrElse {
            throw IllegalStateException("Respons daftar project Supabase tidak valid.")
        }
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val ref = obj.optString("id").trim()
            if (ref.isBlank()) return@mapNotNull null
            SupabaseProjectInfo(
                ref = ref,
                name = obj.optString("name", ref).ifBlank { ref },
                organizationId = obj.optString("organization_id", ""),
                region = obj.optString("region", ""),
                status = obj.optString("status", "")
            )
        }
    }

    internal fun extractAnonKeyFromApiKeysJson(keysJson: String, projectRef: String): String {
        val apiKeys = runCatching { JSONArray(keysJson.trim()) }.getOrElse {
            throw IllegalStateException("Respons API Key Supabase tidak valid.")
        }
        val keyObjects = (0 until apiKeys.length()).mapNotNull { idx ->
            apiKeys.optJSONObject(idx)
        }.filter { obj ->
            val key = obj.optString("api_key").trim()
            val name = obj.optString("name").lowercase()
            val type = obj.optString("type").lowercase()
            val isPrivate = name.contains("service") || name.contains("secret") ||
                type.contains("service") || type.contains("secret")
            !isPrivate &&
                key.length >= 20 &&
                !key.contains("••••") &&
                !key.contains("****")
        }
        val chosen = keyObjects.firstOrNull {
            it.optString("name").equals("anon", ignoreCase = true)
        } ?: keyObjects.firstOrNull {
            it.optString("type").equals("publishable", ignoreCase = true)
        } ?: keyObjects.firstOrNull { obj ->
            val name = obj.optString("name").lowercase()
            name.contains("anon") || name.contains("publishable")
        } ?: keyObjects.firstOrNull { obj ->
            val k = obj.optString("api_key").trim()
            k.startsWith("eyJ") || k.startsWith("sb_publishable_")
        } ?: throw IllegalStateException(
            "Anon / Publishable Key lengkap untuk project '$projectRef' tidak ditemukan."
        )
        return chosen.optString("api_key").trim()
    }

    fun fetchOrganizations(managementToken: String): List<SupabaseOrgInfo> {
        val cleanToken = extractManagementToken(managementToken)
        if (cleanToken.isBlank()) {
            throw IllegalArgumentException("Format Access Token harus mengandung kode 'sbp_...'.")
        }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/organizations")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException("Access Token Supabase (sbp_...) tidak valid atau izin ditolak.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Gagal membaca organisasi Supabase (HTTP ${resp.code}): ${body.take(180)}")
            }
            return parseOrganizationsJson(body)
        }
    }

    fun fetchProjects(managementToken: String): List<SupabaseProjectInfo> {
        val cleanToken = extractManagementToken(managementToken)
        if (cleanToken.isBlank()) {
            throw IllegalArgumentException("Format Access Token harus mengandung kode 'sbp_...'.")
        }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/projects")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException("Access Token Supabase (sbp_...) tidak valid atau kedaluwarsa.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Gagal membaca daftar project Supabase (HTTP ${resp.code}): ${body.take(180)}")
            }
            return parseProjectsListJson(body)
        }
    }

    fun createProject(
        managementToken: String,
        name: String,
        organizationId: String,
        region: String,
        dbPassword: String
    ): SupabaseProjectInfo {
        val cleanToken = extractManagementToken(managementToken)
        val cleanName = name.trim()
        val cleanOrg = organizationId.trim()
        val cleanRegion = region.trim().ifBlank { "ap-southeast-1" }
        if (cleanToken.isBlank()) {
            throw IllegalArgumentException("Format Access Token harus mengandung kode 'sbp_...'.")
        }
        if (cleanName.length < 3) {
            throw IllegalArgumentException("Nama project minimal 3 karakter.")
        }
        if (cleanOrg.isBlank()) {
            throw IllegalArgumentException("Pilih organisasi Supabase terlebih dahulu.")
        }
        if (dbPassword.length < 6) {
            throw IllegalArgumentException("Password database minimal 6 karakter.")
        }
        val payload = JSONObject().apply {
            put("name", cleanName)
            put("organization_id", cleanOrg)
            put("region", cleanRegion)
            put("db_pass", dbPassword)
        }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/projects")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException("Izin pembuatan project ditolak oleh Supabase. Periksa scope token sbp_...")
            }
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(body).optString("message").takeIf { !it.isNullOrBlank() && it != "null" }
                }.getOrNull() ?: body.take(180)
                throw IllegalStateException("Gagal membuat project Supabase (HTTP ${resp.code}): $msg")
            }
            val obj = runCatching { JSONObject(body) }.getOrElse {
                throw IllegalStateException("Respons pembuatan project tidak valid.")
            }
            val ref = obj.optString("id").trim()
            if (ref.isBlank()) throw IllegalStateException("Project ref kosong dari Supabase.")
            return SupabaseProjectInfo(
                ref = ref,
                name = obj.optString("name", cleanName).ifBlank { cleanName },
                organizationId = obj.optString("organization_id", cleanOrg),
                region = obj.optString("region", cleanRegion),
                status = obj.optString("status", "COMING_UP")
            )
        }
    }

    fun getProjectStatus(managementToken: String, projectRef: String): SupabaseProjectInfo {
        val cleanToken = extractManagementToken(managementToken).ifBlank { managementToken.trim() }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/projects/${projectRef.trim()}")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Gagal memeriksa status project (HTTP ${resp.code}): ${body.take(150)}")
            }
            val obj = JSONObject(body)
            return SupabaseProjectInfo(
                ref = obj.optString("id", projectRef),
                name = obj.optString("name", projectRef),
                organizationId = obj.optString("organization_id", ""),
                region = obj.optString("region", ""),
                status = obj.optString("status", "")
            )
        }
    }

    fun executeDatabaseQuery(managementToken: String, projectRef: String, sql: String) {
        val cleanToken = extractManagementToken(managementToken)
        if (cleanToken.isBlank()) {
            throw IllegalArgumentException("Format Access Token harus mengandung kode 'sbp_...'.")
        }
        val payload = JSONObject().apply {
            put("query", sql)
        }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/projects/${projectRef.trim()}/database/query")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException("Token Supabase tidak diizinkan menjalankan inisialisasi skema database.")
            }
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(body).optString("message").takeIf { !it.isNullOrBlank() && it != "null" }
                }.getOrNull() ?: body.take(200)
                throw IllegalStateException("Inisialisasi tabel otomatis gagal (HTTP ${resp.code}): $msg")
            }
        }
    }

    fun fetchAnonApiKeyStrict(managementToken: String, projectRef: String): String {
        val cleanToken = extractManagementToken(managementToken).ifBlank { managementToken.trim() }
        val req = Request.Builder()
            .url("https://api.supabase.com/v1/projects/${projectRef.trim()}/api-keys?reveal=true")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/json")
            .get()
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401 || resp.code == 403) {
                throw IllegalStateException("Token tidak memiliki izin membaca Anon Key project '$projectRef'.")
            }
            if (!resp.isSuccessful) {
                throw IOException("Gagal mengambil Anon Key (HTTP ${resp.code}): ${body.take(180)}")
            }
            return extractAnonKeyFromApiKeysJson(body, projectRef)
        }
    }

    fun buildDatabaseTag(supabaseUrl: String): String =
        "SUPABASE:${supabaseUrl.trim().trimEnd('/')}"

    fun extractReadableError(err: Throwable): String {
        val rawMsg = err.message?.trim().orEmpty()
        val cleanMsg = if (rawMsg.equals("null", ignoreCase = true) || rawMsg.equals("noll", ignoreCase = true)) {
            ""
        } else {
            rawMsg
        }
        return when {
            err is IOException || err.cause is IOException -> {
                cleanMsg.ifBlank { "Koneksi internet bermasalah atau timeout. Periksa jaringan dan coba lagi." }
            }
            cleanMsg.isNotBlank() -> cleanMsg
            else -> "Terjadi gangguan saat menghubungi server Supabase (${err.javaClass.simpleName})."
        }
    }

    fun isMissingTableError(err: Throwable): Boolean {
        val msg = err.message?.lowercase().orEmpty()
        return msg.contains("pgrst205") ||
            msg.contains("could not find the table") ||
            msg.contains("does not exist") ||
            msg.contains("http 404") ||
            msg.contains("belum dibuat di supabase")
    }

    internal fun isJwtToken(key: String): Boolean {
        val trimmed = key.trim()
        return trimmed.startsWith("eyJ") && trimmed.count { it == '.' } == 2
    }

    private fun Request.Builder.addSupabaseAuthHeaders(anonKey: String): Request.Builder {
        val clean = anonKey.trim()
        addHeader("apikey", clean)
        if (isJwtToken(clean)) {
            addHeader("Authorization", "Bearer $clean")
        }
        return this
    }

    internal fun extractMissingColumnName(body: String): String? {
        val patterns = listOf(
            Regex("""Could not find the '([A-Za-z0-9_]+)' column""", RegexOption.IGNORE_CASE),
            Regex("""column\s+"?([A-Za-z0-9_]+)"?\s+of relation""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(body)?.groupValues?.getOrNull(1)?.trim()
            if (!match.isNullOrBlank()) return match
        }
        return null
    }

    internal fun stripColumnsFromJsonArray(rows: JSONArray, columnsToRemove: Set<String>): JSONArray {
        if (columnsToRemove.isEmpty()) return rows
        return JSONArray().apply {
            for (i in 0 until rows.length()) {
                val obj = rows.optJSONObject(i) ?: continue
                val copy = JSONObject(obj.toString())
                columnsToRemove.forEach { copy.remove(it) }
                put(copy)
            }
        }
    }

    fun testConnection(baseUrl: String, anonKey: String) {
        val url = baseUrl.trim().trimEnd('/')
        if (!url.startsWith("https://")) {
            throw IllegalStateException("URL Supabase harus diawali https:// (contoh: $DEFAULT_SUPABASE_URL)")
        }
        if (anonKey.isBlank()) {
            throw IllegalStateException("Supabase Anon / Publishable Key wajib diisi atau konfig terlebih dahulu.")
        }
        if (isManagementToken(anonKey)) {
            throw IllegalStateException("Kode 'sbp_...' adalah Access Token. Gunakan tombol 'Konfig & Hubungkan 1 Klik' untuk mengubahnya menjadi URL & Anon Key.")
        }
        // Verify core tables exist & API key is valid
        listOf("users", "products").forEach { table ->
            val req = Request.Builder()
                .url("$url/rest/v1/$table?select=*&limit=1")
                .addSupabaseAuthHeaders(anonKey)
                .get()
                .build()
            executeWithRetry(req).use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    throw buildReadableSupabaseError(resp.code, table, body)
                }
            }
        }
    }

    internal fun buildFetchUrl(
        baseUrl: String,
        table: String,
        columns: String = "*",
        deltaColumn: String? = null,
        sinceMs: Long = 0L
    ): String {
        val url = baseUrl.trim().trimEnd('/')
        val encodedSelect = URLEncoder.encode(columns.ifBlank { "*" }, "UTF-8")
        return buildString {
            append("$url/rest/v1/$table?select=$encodedSelect")
            if (!deltaColumn.isNullOrBlank() && sinceMs > 0L) {
                append("&${URLEncoder.encode(deltaColumn, "UTF-8")}=gt.$sinceMs")
            }
        }
    }

    fun fetchTable(
        baseUrl: String,
        anonKey: String,
        table: String,
        columns: String = "*",
        deltaColumn: String? = null,
        sinceMs: Long = 0L
    ): JSONArray {
        val pageSize = 1000
        val maxPages = 50
        var activeColumns = columns
        var activeDelta = deltaColumn
        var activeSince = sinceMs

        fun fetchSingleRange(targetUrl: String, offset: Int): JSONArray {
            val end = offset + pageSize - 1
            val req = Request.Builder()
                .url(targetUrl)
                .addSupabaseAuthHeaders(anonKey)
                .addHeader("Range-Unit", "items")
                .addHeader("Range", "$offset-$end")
                .get()
                .build()
            executeWithRetry(req).use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 416) {
                    return JSONArray()
                }
                if (resp.isSuccessful) {
                    val trimmed = body.trim()
                    return if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray()
                }
                if (resp.code == 400 && (activeColumns != "*" || (!activeDelta.isNullOrBlank() && activeSince > 0L))) {
                    activeColumns = "*"
                    activeDelta = null
                    activeSince = 0L
                    val fallbackUrl = buildFetchUrl(baseUrl, table, "*", null, 0L)
                    val fbReq = Request.Builder()
                        .url(fallbackUrl)
                        .addSupabaseAuthHeaders(anonKey)
                        .addHeader("Range-Unit", "items")
                        .addHeader("Range", "$offset-$end")
                        .get()
                        .build()
                    executeWithRetry(fbReq).use { fbResp ->
                        if (fbResp.code == 416) return JSONArray()
                        val fbBody = fbResp.body?.string().orEmpty()
                        if (!fbResp.isSuccessful) {
                            throw buildReadableSupabaseError(fbResp.code, table, fbBody)
                        }
                        val trimmed = fbBody.trim()
                        return if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray()
                    }
                }
                throw buildReadableSupabaseError(resp.code, table, body)
            }
        }

        val combined = JSONArray()
        for (page in 0 until maxPages) {
            val offset = page * pageSize
            val urlForPage = buildFetchUrl(baseUrl, table, activeColumns, activeDelta, activeSince)
            val batch = fetchSingleRange(urlForPage, offset)
            for (i in 0 until batch.length()) {
                combined.put(batch.get(i))
            }
            if (batch.length() < pageSize) break
        }
        return combined
    }

    fun adjustProductStockRpc(
        baseUrl: String,
        anonKey: String,
        productId: String,
        deltaQty: Int
    ): Int? {
        if (productId.isBlank() || deltaQty == 0) return null
        val url = baseUrl.trim().trimEnd('/')
        val payload = JSONObject().apply {
            put("p_product_id", productId)
            put("p_delta_qty", deltaQty)
        }
        val req = Request.Builder()
            .url("$url/rest/v1/rpc/adjust_product_stock")
            .addSupabaseAuthHeaders(anonKey)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeWithRetry(req, maxRetries = 1).use { resp ->
            val body = resp.body?.string().orEmpty().trim()
            if (resp.isSuccessful) {
                return body.toIntOrNull()
            }
            val lower = body.lowercase()
            if (resp.code == 404 || "pgrst202" in lower || "could not find the function" in lower || "does not exist" in lower) {
                return null
            }
            throw buildReadableSupabaseError(resp.code, "rpc/adjust_product_stock", body)
        }
    }

    fun upsertRows(
        baseUrl: String,
        anonKey: String,
        table: String,
        rows: JSONArray,
        onConflictColumn: String
    ) {
        if (rows.length() == 0) return
        val url = baseUrl.trim().trimEnd('/')
        val encodedConflict = URLEncoder.encode(onConflictColumn, "UTF-8")
        val strippedColumns = linkedSetOf<String>()
        var currentPayload = rows

        repeat(10) {
            val req = Request.Builder()
                .url("$url/rest/v1/$table?on_conflict=$encodedConflict")
                .addSupabaseAuthHeaders(anonKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(currentPayload.toString().toRequestBody(jsonMediaType))
                .build()
            executeWithRetry(req).use { resp ->
                if (resp.isSuccessful) return
                val body = resp.body?.string().orEmpty()
                if (resp.code == 400 || resp.code == 404) {
                    val missingCol = extractMissingColumnName(body)
                    if (missingCol != null &&
                        missingCol !in strippedColumns &&
                        !missingCol.equals(onConflictColumn, ignoreCase = true)
                    ) {
                        strippedColumns.add(missingCol)
                        currentPayload = stripColumnsFromJsonArray(rows, strippedColumns)
                        return@use
                    }
                }
                throw buildReadableSupabaseError(resp.code, table, body)
            }
        }
    }

    fun deleteByIds(
        baseUrl: String,
        anonKey: String,
        table: String,
        pkColumn: String,
        ids: Collection<String>
    ) {
        if (ids.isEmpty()) return
        val url = baseUrl.trim().trimEnd('/')
        val joined = ids.joinToString(",") { id ->
            val escaped = id.replace("\"", "\\\"")
            if (escaped.any { it == ',' || it == ' ' || it == '(' || it == ')' }) {
                "\"$escaped\""
            } else {
                escaped
            }
        }
        val encodedIn = URLEncoder.encode("($joined)", "UTF-8")
        val req = Request.Builder()
            .url("$url/rest/v1/$table?$pkColumn=in.$encodedIn")
            .addSupabaseAuthHeaders(anonKey)
            .addHeader("Prefer", "return=minimal")
            .delete()
            .build()
        executeWithRetry(req).use { resp ->
            if (!resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                throw buildReadableSupabaseError(resp.code, table, body)
            }
        }
    }

    fun deleteAllRows(
        baseUrl: String,
        anonKey: String,
        table: String,
        pkColumn: String
    ) {
        val url = baseUrl.trim().trimEnd('/')
        val req = Request.Builder()
            .url("$url/rest/v1/$table?$pkColumn=neq.___never_match___")
            .addSupabaseAuthHeaders(anonKey)
            .addHeader("Prefer", "return=minimal")
            .delete()
            .build()
        executeWithRetry(req).use { resp ->
            if (!resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                throw buildReadableSupabaseError(resp.code, table, body)
            }
        }
    }

    fun uploadImage(
        baseUrl: String,
        anonKey: String,
        fileName: String,
        bytes: ByteArray
    ): String {
        val url = baseUrl.trim().trimEnd('/')
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val req = Request.Builder()
            .url("$url/storage/v1/object/$STORAGE_BUCKET_IMAGES/$safeName")
            .addSupabaseAuthHeaders(anonKey)
            .addHeader("x-upsert", "true")
            .post(bytes.toRequestBody("image/jpeg".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                throw buildReadableSupabaseError(resp.code, STORAGE_BUCKET_IMAGES, body)
            }
        }
        return "$url/storage/v1/object/public/$STORAGE_BUCKET_IMAGES/$safeName"
    }

    private fun buildReadableSupabaseError(code: Int, resource: String, body: String): Exception {
        val lower = body.lowercase()
        val detail = runCatching {
            val obj = JSONObject(body)
            val msg = if (obj.isNull("message")) "" else obj.optString("message", "")
            val hint = if (obj.isNull("hint")) "" else obj.optString("hint", "")
            val errStr = if (obj.isNull("error")) "" else obj.optString("error", "")
            listOf(msg, hint, errStr).firstOrNull {
                it.isNotBlank() && !it.equals("null", ignoreCase = true)
            } ?: body
        }.getOrDefault(body).trim().let {
            if (it.equals("null", ignoreCase = true) || it.equals("noll", ignoreCase = true)) "" else it
        }.ifBlank { "HTTP $code pada $resource" }

        return when {
            code == 401 || lower.contains("invalid api key") || lower.contains("jwt") ->
                IllegalStateException("Supabase HTTP $code: Anon/Publishable Key tidak valid atau belum diisi.")
            code == 403 ->
                IllegalStateException("Supabase HTTP 403 pada '$resource': Akses ditolak oleh RLS Policy.")
            code == 404 || lower.contains("pgrst205") || lower.contains("could not find the table") ->
                IllegalStateException("Tabel '$resource' belum dibuat di Supabase.")
            code in 400..499 ->
                IllegalStateException("Supabase HTTP $code ($resource): ${detail.take(220)}")
            else ->
                IOException("Supabase HTTP $code ($resource): ${detail.take(220)}")
        }
    }
}
