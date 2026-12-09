import { createClient, type SupabaseClient } from '@supabase/supabase-js';

export interface CoinConnectorConfig {
  serverCode: string;
  clientAccessKey: string;
  supabaseUrl: string;
  supabaseAnonKey: string;
}

export interface CoinClientBalance {
  no_wa: string;
  customer_name: string;
  coin_free: number;
  coin_reguler: number;
  coin_cadangan: number;
  cadangan_terpakai: number;
  total_coins: number;
  is_unlimited: boolean;
  unlimited_until: string | null;
  free_reset_month: string;
  cadangan_reset_at: string;
  low_coin_warning: boolean;
  stop_next_day: boolean;
  is_blocked_next_day: boolean;
  stop_triggered_date: string | null;
  used_coin_accumulator: number;
  server_purchase_units: number;
}

export interface CoinPaymentInfo {
  admin_wa: string;
  bank_name: string;
  bank_account_no: string;
  bank_account_name: string;
  qr_code_url: string;
  default_free_coins: number;
  default_cadangan_coins: number;
}

export interface CoinOrderRecord {
  order_code: string;
  package_id: string;
  package_name: string;
  package_type?: 'COIN' | 'UNLIMITED' | 'NEGO' | string;
  coin_amount?: number;
  duration_months?: number;
  amount_idr: number;
  status: string;
  qr_code_url?: string;
  payment_payload?: string;
  created_at?: string;
  processed_at?: string;
}

export interface CoinOrderApprovalNotice {
  order_code: string;
  no_wa: string;
  package_name?: string;
  package_type?: 'COIN' | 'UNLIMITED' | 'NEGO' | string;
  coin_amount?: number;
  duration_months?: number;
  total_coins?: number;
}

export interface CoinOrderApprovalCallbacks {
  onStatusUpdate: (statusData: CoinStatusPayload) => void;
  onOrderApproved?: (notice: CoinOrderApprovalNotice) => void;
  onConfigUpdate?: () => void;
}

export interface CoinPackageItem {
  id: string;
  name: string;
  package_type: 'COIN' | 'UNLIMITED' | 'NEGO' | string;
  coin_amount: number;
  duration_months: number;
  price_idr: number;
  description: string;
  qr_code_url: string;
  is_active: boolean;
  sort_order: number;
}

export interface CoinStatusPayload {
  client: CoinClientBalance;
  payment_info: CoinPaymentInfo;
  recent_orders: CoinOrderRecord[];
  packages?: CoinPackageItem[];
  server_time_jakarta: string;
  maintenance?: boolean;
  maintenance_message?: string;
  is_blocked?: boolean;
  block_reason?: string;
}

export interface CoinConsumePayload {
  success: boolean;
  charged_coins: number;
  action_type: 'TRANSAKSI' | 'EKSPOR' | string;
  ref_code: string;
  client?: Partial<CoinClientBalance>;
  message?: string;
}

export interface CoinCreateOrderPayload {
  order_code: string;
  package_id: string;
  package_name: string;
  amount_idr: number;
  status: string;
  qr_code_url: string;
  qr_payload: string;
  payment_info?: Partial<CoinPaymentInfo>;
  message?: string;
}

export type CoinErrorCode =
  | 'INVALID_PHONE'
  | 'MAINTENANCE'
  | 'BLOCKED'
  | 'COINS_EXHAUSTED'
  | 'OFFLINE'
  | 'SERVER_ERROR';

export class CoinServerError extends Error {
  readonly code: CoinErrorCode;

  constructor(code: CoinErrorCode, message: string) {
    super(message);
    this.name = 'CoinServerError';
    this.code = code;
  }
}

export const FALLBACK_COIN_CONFIG: CoinConnectorConfig = {
  serverCode: 'SRV-CSH-2026-MAIN',
  clientAccessKey: 'CS-WEB-APK-2026-SIG',
  supabaseUrl: 'https://sougwmixswttcmhmpkru.supabase.co',
  supabaseAnonKey:
    'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InNvdWd3bWl4c3d0dGNtaG1wa3J1Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY2MzE3NDQsImV4cCI6MjExMjIwNzc0NH0.VeNCIUmeKbXPFnsxAKqpMKjagnJKqlrkhDMKgnhQ1yM',
};

export const FALLBACK_COIN_PACKAGES: CoinPackageItem[] = [
  {
    id: 'pkg-300',
    name: 'Paket 300 Coin',
    package_type: 'COIN',
    coin_amount: 300,
    duration_months: 0,
    price_idr: 29000,
    description: '300 Coin Reguler aktif bulanan tanpa masa hangus',
    qr_code_url: '',
    is_active: true,
    sort_order: 1,
  },
  {
    id: 'pkg-600',
    name: 'Paket 600 Coin',
    package_type: 'COIN',
    coin_amount: 600,
    duration_months: 0,
    price_idr: 49000,
    description: '600 Coin Reguler hemat untuk operasional rutin',
    qr_code_url: '',
    is_active: true,
    sort_order: 2,
  },
  {
    id: 'pkg-1200',
    name: 'Paket 1.200 Coin',
    package_type: 'COIN',
    coin_amount: 1200,
    duration_months: 0,
    price_idr: 99000,
    description: '1.200 Coin Reguler kapasitas besar dan ekonomis',
    qr_code_url: '',
    is_active: true,
    sort_order: 3,
  },
  {
    id: 'pkg-unl-1m',
    name: 'Paket 1 Bulan Unlimited Coin',
    package_type: 'UNLIMITED',
    coin_amount: 0,
    duration_months: 1,
    price_idr: 43000,
    description: 'Transaksi & ekspor tanpa potong saldo selama 1 bulan',
    qr_code_url: '',
    is_active: true,
    sort_order: 4,
  },
  {
    id: 'pkg-unl-3m',
    name: 'Paket 3 Bulan Unlimited Coin',
    package_type: 'UNLIMITED',
    coin_amount: 0,
    duration_months: 3,
    price_idr: 149000,
    description: 'Transaksi & ekspor tanpa batas selama 3 bulan penuh',
    qr_code_url: '',
    is_active: true,
    sort_order: 5,
  },
  {
    id: 'pkg-unl-1y',
    name: 'Paket 1 Tahun Unlimited Coin',
    package_type: 'NEGO',
    coin_amount: 0,
    duration_months: 12,
    price_idr: 0,
    description:
      'Nego langsung via WhatsApp Admin Server. Harga pasti lebih terjangkau dibanding langganan jangka pendek berulang.',
    qr_code_url: '',
    is_active: true,
    sort_order: 6,
  },
];

function readEnv(key: keyof typeof FALLBACK_COIN_CONFIG, envKey: string): string {
  const metaEnv =
    typeof import.meta !== 'undefined' &&
    (import.meta as unknown as { env?: Record<string, string | undefined> }).env
      ? (import.meta as unknown as { env: Record<string, string | undefined> }).env
      : undefined;
  const val = metaEnv?.[envKey]?.trim();
  return val && val.length > 0 ? val : FALLBACK_COIN_CONFIG[key];
}

export class CoinServerConnector {
  readonly config: CoinConnectorConfig;
  private readonly supabase: SupabaseClient;

  get client(): SupabaseClient {
    return this.supabase;
  }

  constructor(config: CoinConnectorConfig) {
    this.config = {
      serverCode: (config.serverCode || FALLBACK_COIN_CONFIG.serverCode).trim(),
      clientAccessKey: (config.clientAccessKey || FALLBACK_COIN_CONFIG.clientAccessKey).trim(),
      supabaseUrl: (config.supabaseUrl || FALLBACK_COIN_CONFIG.supabaseUrl).trim().replace(/\/+$/, ''),
      supabaseAnonKey: (config.supabaseAnonKey || FALLBACK_COIN_CONFIG.supabaseAnonKey).trim(),
    };
    this.supabase = createClient(this.config.supabaseUrl, this.config.supabaseAnonKey, {
      auth: {
        persistSession: false,
        autoRefreshToken: false,
      },
    });
  }

  /**
   * Menormalisasi nomor HP/WA ke format standar `08xxxxxxxxxx`.
   * Menangani `62...`, `+62...`, `8...`, karakter non-angka, serta validasi 10-14 digit.
   */
  static normalizePhone08(raw: string): string {
    const digits = String(raw || '').replace(/\D/g, '');
    if (!digits) {
      throw new CoinServerError('INVALID_PHONE', 'Nomor WhatsApp wajib diisi (format 08xxxxxxxxxx).');
    }
    let normalized = digits;
    if (normalized.startsWith('62')) {
      normalized = '0' + normalized.slice(2);
    } else if (normalized.startsWith('8')) {
      normalized = '0' + normalized;
    }
    if (!normalized.startsWith('08') || normalized.length < 10 || normalized.length > 14) {
      throw new CoinServerError(
        'INVALID_PHONE',
        'Nomor WhatsApp tidak valid. Gunakan format Indonesia 08xxxxxxxxxx (10-14 digit).'
      );
    }
    return normalized;
  }

  /**
   * Menormalisasi nomor HP/WA ke format standar `628xxxxxxxxxx` (11-15 digit)
   * untuk validasi unik 1 nomor = 1 akun.
   */
  static normalizePhone628(raw: string): string {
    const digits = String(raw || '').replace(/\D/g, '');
    if (!digits) return '';
    let normalized = digits;
    if (normalized.startsWith('6208')) {
      normalized = '62' + normalized.slice(3);
    } else if (normalized.startsWith('08')) {
      normalized = '62' + normalized.slice(1);
    } else if (normalized.startsWith('8')) {
      normalized = '62' + normalized;
    }
    return normalized.startsWith('628') && normalized.length >= 11 && normalized.length <= 15
      ? normalized
      : '';
  }

  private mapRpcError(error: unknown): CoinServerError {
    if (error instanceof CoinServerError) return error;
    const rawMsg =
      error && typeof error === 'object' && 'message' in error
        ? String((error as { message?: unknown }).message || '')
        : String(error || '');
    const lower = rawMsg.toLowerCase();

    if (
      lower.includes('failed to fetch') ||
      lower.includes('network') ||
      lower.includes('timeout') ||
      lower.includes('fetcherror')
    ) {
      return new CoinServerError(
        'OFFLINE',
        'Tidak dapat terhubung ke Coin Server. Periksa koneksi internet Anda.'
      );
    }
    if (lower.includes('maintenance') || lower.includes('pemeliharaan')) {
      return new CoinServerError(
        'MAINTENANCE',
        rawMsg || 'Coin Server sedang dalam pemeliharaan (maintenance). Silakan coba sesaat lagi.'
      );
    }
    if (lower.includes('blokir') || lower.includes('blocked') || lower.includes('suspended')) {
      return new CoinServerError(
        'BLOCKED',
        rawMsg || 'Akses client diblokir sementara. Hubungi Admin Server melalui WhatsApp.'
      );
    }
    if (
      lower.includes('habis') ||
      lower.includes('insufficient') ||
      lower.includes('stop_next_day') ||
      lower.includes('tidak cukup') ||
      lower.includes('coin')
    ) {
      return new CoinServerError(
        'COINS_EXHAUSTED',
        rawMsg || 'Saldo Coin tidak mencukupi. Lakukan top-up di Menu Pusat Coin.'
      );
    }
    return new CoinServerError('SERVER_ERROR', rawMsg || 'Terjadi gangguan pada Coin Server.');
  }

  private normalizeStatusPayload(raw: unknown, fallbackPhone: string): CoinStatusPayload {
    const obj = (raw && typeof raw === 'object' ? raw : {}) as Record<string, unknown>;
    const rawClient = (obj.client && typeof obj.client === 'object'
      ? obj.client
      : obj) as Record<string, unknown>;
    const rawPay = (obj.payment_info && typeof obj.payment_info === 'object'
      ? obj.payment_info
      : {}) as Record<string, unknown>;

    const coinFree = Number(rawClient.coin_free ?? 0);
    const coinReguler = Number(rawClient.coin_reguler ?? 0);
    const coinCadangan = Number(rawClient.coin_cadangan ?? 0);
    const totalCoins = Number(
      rawClient.total_coins ?? coinFree + coinReguler + coinCadangan
    );
    const isUnlimited = Boolean(rawClient.is_unlimited ?? false);
    const lowWarning = Boolean(
      rawClient.low_coin_warning ?? (!isUnlimited && totalCoins <= 15)
    );
    const isBlockedNextDay = Boolean(
      rawClient.is_blocked_next_day ?? rawClient.stop_next_day ?? false
    );

    if (Boolean(obj.maintenance)) {
      throw new CoinServerError(
        'MAINTENANCE',
        String(obj.maintenance_message || 'Coin Server sedang dalam pemeliharaan (maintenance).')
      );
    }
    if (Boolean(obj.is_blocked)) {
      throw new CoinServerError(
        'BLOCKED',
        String(obj.block_reason || 'Akun client diblokir sementara oleh Admin Server.')
      );
    }

    const recentOrdersRaw = Array.isArray(obj.recent_orders) ? obj.recent_orders : [];
    const recentOrders: CoinOrderRecord[] = recentOrdersRaw.map((o) => {
      const rec = (o && typeof o === 'object' ? o : {}) as Record<string, unknown>;
      return {
        order_code: String(rec.order_code ?? rec.id ?? ''),
        package_id: String(rec.package_id ?? ''),
        package_name: String(rec.package_name ?? ''),
        package_type: rec.package_type ? String(rec.package_type) : undefined,
        coin_amount: rec.coin_amount != null ? Number(rec.coin_amount) : undefined,
        duration_months: rec.duration_months != null ? Number(rec.duration_months) : undefined,
        amount_idr: Number(rec.amount_idr ?? rec.price_idr ?? 0),
        status: String(rec.status ?? 'PENDING'),
        qr_code_url: rec.qr_code_url ? String(rec.qr_code_url) : '',
        payment_payload: rec.payment_payload ? String(rec.payment_payload) : '',
        created_at: rec.created_at ? String(rec.created_at) : '',
        processed_at: rec.processed_at ? String(rec.processed_at) : undefined,
      };
    });

    return {
      client: {
        no_wa: String(rawClient.no_wa || fallbackPhone),
        customer_name: String(rawClient.customer_name ?? ''),
        coin_free: coinFree,
        coin_reguler: coinReguler,
        coin_cadangan: coinCadangan,
        cadangan_terpakai: Number(rawClient.cadangan_terpakai ?? 0),
        total_coins: totalCoins,
        is_unlimited: isUnlimited,
        unlimited_until: rawClient.unlimited_until ? String(rawClient.unlimited_until) : null,
        free_reset_month: String(rawClient.free_reset_month ?? ''),
        cadangan_reset_at: String(rawClient.cadangan_reset_at ?? ''),
        low_coin_warning: lowWarning,
        stop_next_day: Boolean(rawClient.stop_next_day ?? false),
        is_blocked_next_day: isBlockedNextDay,
        stop_triggered_date: rawClient.stop_triggered_date
          ? String(rawClient.stop_triggered_date)
          : null,
        used_coin_accumulator: Number(rawClient.used_coin_accumulator ?? 0),
        server_purchase_units: Number(rawClient.server_purchase_units ?? 0),
      },
      payment_info: {
        admin_wa: String(rawPay.admin_wa ?? ''),
        bank_name: String(rawPay.bank_name ?? 'BCA'),
        bank_account_no: String(rawPay.bank_account_no ?? ''),
        bank_account_name: String(rawPay.bank_account_name ?? ''),
        qr_code_url: String(rawPay.qr_code_url ?? ''),
        default_free_coins: Number(rawPay.default_free_coins ?? 300),
        default_cadangan_coins: Number(rawPay.default_cadangan_coins ?? 100),
      },
      recent_orders: recentOrders,
      packages: Array.isArray(obj.packages)
        ? (obj.packages as CoinPackageItem[])
        : undefined,
      server_time_jakarta: String(obj.server_time_jakarta ?? ''),
    };
  }

  /**
   * Cek status server & saldo Coin saat aplikasi dibuka / tombol Segarkan ditekan.
   * Zero background polling & zero Supabase Realtime untuk menjaga egress tetap sangat hemat.
   */
  async getStatus(rawPhone: string): Promise<CoinStatusPayload> {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    const { data, error } = await this.supabase.rpc('rpc_client_get_status', {
      p_no_wa: phone,
      p_app_signature: this.config.clientAccessKey,
    });
    if (error) throw this.mapRpcError(error);
    return this.normalizeStatusPayload(data, phone);
  }

  /**
   * Ambil daftar paket Coin & Unlimited dari tabel `coin_packages` dengan fallback aman.
   */
  async getPackages(): Promise<CoinPackageItem[]> {
    try {
      const { data, error } = await this.supabase
        .from('coin_packages')
        .select('*')
        .eq('is_active', true)
        .order('sort_order', { ascending: true });
      if (error || !Array.isArray(data) || data.length === 0) {
        return FALLBACK_COIN_PACKAGES;
      }
      return data.map((row) => ({
        id: String(row.id ?? ''),
        name: String(row.name ?? ''),
        package_type: String(row.package_type ?? 'COIN'),
        coin_amount: Number(row.coin_amount ?? 0),
        duration_months: Number(row.duration_months ?? 0),
        price_idr: Number(row.price_idr ?? 0),
        description: String(row.description ?? ''),
        qr_code_url: String(row.qr_code_url ?? ''),
        is_active: Boolean(row.is_active ?? true),
        sort_order: Number(row.sort_order ?? 0),
      }));
    } catch {
      return FALLBACK_COIN_PACKAGES;
    }
  }

  /**
   * Potong 1 Coin saat transaksi POS berhasil dilakukan (0 saat Unlimited aktif).
   */
  async consumeTransaction(rawPhone: string, refCode = ''): Promise<CoinConsumePayload> {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    const { data, error } = await this.supabase.rpc('rpc_client_consume_coins', {
      p_no_wa: phone,
      p_action_type: 'TRANSAKSI',
      p_ref_code: refCode,
      p_app_signature: this.config.clientAccessKey,
    });
    if (error) throw this.mapRpcError(error);
    return this.normalizeConsumePayload(data, 'TRANSAKSI', refCode);
  }

  /**
   * Potong 50 Coin saat ekspor laporan (0 saat Unlimited aktif).
   */
  async consumeExport(rawPhone: string, refCode = ''): Promise<CoinConsumePayload> {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    const { data, error } = await this.supabase.rpc('rpc_client_consume_coins', {
      p_no_wa: phone,
      p_action_type: 'EKSPOR',
      p_ref_code: refCode,
      p_app_signature: this.config.clientAccessKey,
    });
    if (error) throw this.mapRpcError(error);
    return this.normalizeConsumePayload(data, 'EKSPOR', refCode);
  }

  /**
   * Potong 75 Coin secara atomik saat menambah karyawan baru.
   */
  async consumeAddEmployee(rawPhone: string, refCode = ''): Promise<CoinConsumePayload> {
    return this.consumeActionCoins(rawPhone, 'ADD_KARYAWAN', 75, refCode);
  }

  /**
   * Potong 100 Coin satu kali saat mendaftarkan Cloud Supabase untuk client/akun.
   */
  async consumeRegisterCloud(rawPhone: string, refCode = ''): Promise<CoinConsumePayload> {
    return this.consumeActionCoins(rawPhone, 'REGISTER_CLOUD', 100, refCode);
  }

  /**
   * Potong koin secara atomik melalui RPC `rpc_client_consume_action_coins`,
   * dengan fallback aman apabila server koin belum menambahkan RPC aksi khusus.
   */
  async consumeActionCoins(
    rawPhone: string,
    actionType: string,
    cost: number,
    refCode = ''
  ): Promise<CoinConsumePayload> {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    const cleanCost = Math.max(1, Math.floor(cost));
    const { data, error } = await this.supabase.rpc('rpc_client_consume_action_coins', {
      p_no_wa: phone,
      p_action_type: actionType.trim().toUpperCase(),
      p_cost: cleanCost,
      p_ref_code: refCode,
      p_app_signature: this.config.clientAccessKey,
    });
    if (!error) {
      return this.normalizeConsumePayload(data, actionType, refCode);
    }
    const errMsg = String((error as { message?: unknown }).message || '').toLowerCase();
    const missingRpc =
      errMsg.includes('could not find the function') ||
      errMsg.includes('pgrst202') ||
      errMsg.includes('does not exist');
    if (!missingRpc) {
      throw this.mapRpcError(error);
    }

    const status = await this.getStatus(phone);
    if (status.client.is_blocked_next_day || status.client.stop_next_day) {
      throw new CoinServerError(
        'COINS_EXHAUSTED',
        'Akun Coin sedang diblokir karena saldo habis. Lakukan top-up di Pusat Coin.'
      );
    }
    if (!status.client.is_unlimited && status.client.total_coins < cleanCost) {
      throw new CoinServerError(
        'COINS_EXHAUSTED',
        `Saldo Coin tidak mencukupi (${cleanCost} Koin dibutuhkan, sisa ${status.client.total_coins} Koin).`
      );
    }
    if (status.client.is_unlimited) {
      return {
        success: true,
        charged_coins: 0,
        action_type: actionType,
        ref_code: refCode,
        client: status.client,
        message: 'Akun Unlimited aktif (0 Koin dipotong).',
      };
    }

    let remaining = cleanCost;
    let latestClient: Partial<CoinClientBalance> | undefined = status.client;
    const baseRef = refCode || `ACT-${Date.now()}`;
    let part = 0;
    while (remaining > 0) {
      const stepType = remaining >= 50 ? 'EKSPOR' : 'TRANSAKSI';
      const stepCharge = remaining >= 50 ? 50 : 1;
      const stepRes = await this.supabase.rpc('rpc_client_consume_coins', {
        p_no_wa: phone,
        p_action_type: stepType,
        p_ref_code: `${baseRef}_${part}`,
        p_app_signature: this.config.clientAccessKey,
      });
      if (stepRes.error) throw this.mapRpcError(stepRes.error);
      const parsed = this.normalizeConsumePayload(stepRes.data, stepType, `${baseRef}_${part}`);
      if (parsed.client) latestClient = parsed.client;
      remaining -= stepCharge;
      part += 1;
    }

    return {
      success: true,
      charged_coins: cleanCost,
      action_type: actionType,
      ref_code: baseRef,
      client: latestClient,
      message: `${cleanCost} Koin berhasil dipotong untuk ${actionType}.`,
    };
  }

  private normalizeConsumePayload(
    raw: unknown,
    actionType: string,
    refCode: string
  ): CoinConsumePayload {
    const obj = (raw && typeof raw === 'object' ? raw : {}) as Record<string, unknown>;
    if (obj.success === false) {
      const msg = String(obj.message || obj.error || 'Saldo Coin tidak mencukupi.');
      throw this.mapRpcError(new Error(msg));
    }
    return {
      success: obj.success !== false,
      charged_coins: Number(obj.charged_coins ?? obj.deducted ?? (actionType === 'EKSPOR' ? 50 : 1)),
      action_type: String(obj.action_type ?? actionType),
      ref_code: String(obj.ref_code ?? refCode),
      client: (obj.client as Partial<CoinClientBalance> | undefined) || undefined,
      message: obj.message ? String(obj.message) : undefined,
    };
  }

  /**
   * Buat order top-up paket Coin / Unlimited (menghasilkan ORD-YYYYMMDD-XXXX + QR Code / detail pembayaran).
   */
  async createOrder(rawPhone: string, packageId: string): Promise<CoinCreateOrderPayload> {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    const cleanPkgId = String(packageId || '').trim();
    if (!cleanPkgId) {
      throw new CoinServerError('SERVER_ERROR', 'Pilih paket Coin terlebih dahulu.');
    }
    const { data, error } = await this.supabase.rpc('rpc_client_create_order', {
      p_no_wa: phone,
      p_package_id: cleanPkgId,
      p_app_signature: this.config.clientAccessKey,
    });
    if (error) throw this.mapRpcError(error);

    const obj = (data && typeof data === 'object' ? data : {}) as Record<string, unknown>;
    const orderObj = (obj.order && typeof obj.order === 'object'
      ? obj.order
      : obj) as Record<string, unknown>;

    const orderCode = String(
      orderObj.order_code ?? orderObj.order_id ?? orderObj.code ?? ''
    );
    const amountIdr = Number(orderObj.amount_idr ?? orderObj.price_idr ?? orderObj.total_idr ?? 0);
    const pkgName = String(orderObj.package_name ?? cleanPkgId);
    const qrPayload = String(
      orderObj.qr_payload ??
        orderObj.qris_payload ??
        orderObj.payment_payload ??
        `${orderCode}|${phone}|${amountIdr}|${pkgName}`
    );

    return {
      order_code: orderCode,
      package_id: String(orderObj.package_id ?? cleanPkgId),
      package_name: pkgName,
      amount_idr: amountIdr,
      status: String(orderObj.status ?? 'PENDING'),
      qr_code_url: String(orderObj.qr_code_url ?? obj.qr_code_url ?? ''),
      qr_payload: qrPayload,
      payment_info: (obj.payment_info as Partial<CoinPaymentInfo> | undefined) || undefined,
      message: obj.message ? String(obj.message) : undefined,
    };
  }

  /**
   * Sinkronisasi & notifikasi otomatis saat order disetujui via:
   * 1) Supabase Realtime Broadcast channel `mahika-client-sync` (`ORDER_APPROVED`, `CONFIG_UPDATED`)
   * 2) Polling 10 detik HANYA saat ada order berstatus `PENDING` dan tab terlihat
   * 3) Window focus / visibility sync
   */
  subscribeOrderApproval(
    rawPhone: string,
    callbacks: CoinOrderApprovalCallbacks
  ): () => void {
    const phone = CoinServerConnector.normalizePhone08(rawPhone);
    if (!phone) {
      throw new CoinServerError('INVALID_PHONE', 'Nomor HP/WA tidak valid (wajib format 08...).');
    }

    const seenKey = `mahika_seen_approved_${phone}`;
    let seenCodes: Set<string>;
    try {
      const rawSeen =
        typeof localStorage !== 'undefined' ? localStorage.getItem(seenKey) || '[]' : '[]';
      const parsedSeen = JSON.parse(rawSeen);
      seenCodes = new Set(Array.isArray(parsedSeen) ? parsedSeen.map(String) : []);
    } catch {
      seenCodes = new Set();
    }
    const pendingCodes = new Set<string>();
    let timer: ReturnType<typeof setInterval> | null = null;
    let disposed = false;

    const saveSeen = () => {
      try {
        if (typeof localStorage !== 'undefined') {
          localStorage.setItem(seenKey, JSON.stringify(Array.from(seenCodes).slice(-30)));
        }
      } catch {
        // Ignore storage quota errors
      }
    };

    const syncNow = async () => {
      if (disposed) return;
      try {
        const res = await this.getStatus(phone);
        if (disposed) return;
        callbacks.onStatusUpdate(res);

        const orders = Array.isArray(res?.recent_orders) ? res.recent_orders : [];
        let hasPending = false;

        for (const ord of orders) {
          const statusUpper = String(ord.status || '').toUpperCase();
          if (statusUpper === 'PENDING') {
            hasPending = true;
            if (ord.order_code) pendingCodes.add(ord.order_code);
          } else if (
            (statusUpper === 'APPROVED' || statusUpper === 'PAID') &&
            ord.order_code &&
            !seenCodes.has(ord.order_code)
          ) {
            const approvedAtStr = ord.processed_at || ord.created_at || '';
            const approvedAt = approvedAtStr ? new Date(approvedAtStr).getTime() : NaN;
            const isFresh =
              pendingCodes.has(ord.order_code) ||
              (!Number.isNaN(approvedAt) && Date.now() - approvedAt <= 180000);
            seenCodes.add(ord.order_code);
            pendingCodes.delete(ord.order_code);
            if (isFresh) {
              callbacks.onOrderApproved?.({
                order_code: ord.order_code,
                no_wa: phone,
                package_name: ord.package_name,
                package_type: ord.package_type,
                coin_amount: ord.coin_amount,
                duration_months: ord.duration_months,
                total_coins: res?.client?.total_coins,
              });
            }
          }
        }
        saveSeen();

        if (hasPending && !timer && !disposed) {
          timer = setInterval(() => {
            if (typeof document === 'undefined' || document.visibilityState === 'visible') {
              void syncNow();
            }
          }, 10000);
        } else if (!hasPending && timer) {
          clearInterval(timer);
          timer = null;
        }
      } catch {
        // Keep silent during transient outages so UI remains responsive
      }
    };

    const channel = this.client
      .channel('mahika-client-sync', { config: { broadcast: { self: false } } })
      .on('broadcast', { event: 'sync' }, ({ payload }) => {
        if (disposed || !payload || typeof payload !== 'object') return;
        const evt = payload as Record<string, unknown>;
        if (evt.event === 'CONFIG_UPDATED') {
          callbacks.onConfigUpdate?.();
          void syncNow();
          return;
        }
        if (evt.no_wa && String(evt.no_wa) !== phone) return;

        const orderCode = evt.order_code ? String(evt.order_code) : '';
        if (evt.event === 'ORDER_APPROVED' && orderCode && !seenCodes.has(orderCode)) {
          seenCodes.add(orderCode);
          pendingCodes.delete(orderCode);
          saveSeen();
          callbacks.onOrderApproved?.({
            order_code: orderCode,
            no_wa: phone,
            package_name: evt.package_name ? String(evt.package_name) : undefined,
            package_type: evt.package_type
              ? (String(evt.package_type) as CoinOrderApprovalNotice['package_type'])
              : undefined,
            coin_amount: evt.coin_amount != null ? Number(evt.coin_amount) : undefined,
            duration_months: evt.duration_months != null ? Number(evt.duration_months) : undefined,
            total_coins: evt.total_coins != null ? Number(evt.total_coins) : undefined,
          });
        }
        void syncNow();
      })
      .subscribe();

    const onFocus = () => {
      void syncNow();
    };
    const onVisibilityChange = () => {
      if (typeof document !== 'undefined' && document.visibilityState === 'visible') {
        void syncNow();
      }
    };
    if (typeof window !== 'undefined') {
      window.addEventListener('focus', onFocus);
    }
    if (typeof document !== 'undefined') {
      document.addEventListener('visibilitychange', onVisibilityChange);
    }
    void syncNow();

    return () => {
      disposed = true;
      if (timer) {
        clearInterval(timer);
        timer = null;
      }
      if (typeof window !== 'undefined') {
        window.removeEventListener('focus', onFocus);
      }
      if (typeof document !== 'undefined') {
        document.removeEventListener('visibilitychange', onVisibilityChange);
      }
      void this.client.removeChannel(channel);
    };
  }
}

export const coinClient = new CoinServerConnector({
  serverCode: readEnv('serverCode', 'VITE_SERVER_CODE'),
  clientAccessKey: readEnv('clientAccessKey', 'VITE_APP_SIGNATURE'),
  supabaseUrl: readEnv('supabaseUrl', 'VITE_SUPABASE_URL'),
  supabaseAnonKey: readEnv('supabaseAnonKey', 'VITE_SUPABASE_ANON_KEY'),
});
