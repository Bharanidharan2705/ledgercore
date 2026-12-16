import type {
  Account,
  AccountStatus,
  AccountType,
  AuditLog,
  DashboardSummary,
  EntryType,
  LedgerEntry,
  PageResult,
  ReconciliationBatch,
  ReconciliationRecord,
  Transaction,
  TransactionStatus,
  TransactionType,
  TrialBalance,
} from '../types/ledger';

const BASE = import.meta.env.VITE_API_BASE_URL ?? '';

export class ApiClientError extends Error {
  status: number;
  code: string;
  fieldErrors: Record<string, string>;

  constructor(message: string, status: number, code = 'API_ERROR', fieldErrors: Record<string, string> = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${BASE}${path}`, {
    ...init,
    headers: {
      ...(init?.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
      ...init?.headers,
    },
  });

  if (!res.ok) {
    let payload: { message?: string; code?: string; fieldErrors?: Record<string, string> } = {};
    try {
      payload = await res.json();
    } catch {
      // Non-JSON error body
    }
    throw new ApiClientError(
      payload.message ?? `Request failed with status ${res.status}`,
      res.status,
      payload.code ?? 'HTTP_ERROR',
      payload.fieldErrors ?? {},
    );
  }

  return res.json() as Promise<T>;
}

function buildQuery(params: Record<string, string | number | boolean | undefined>): string {
  const sp = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') {
      sp.set(k, String(v));
    }
  });
  const s = sp.toString();
  return s ? `?${s}` : '';
}

export const ledgerApi = {
  getDashboardSummary: () => request<DashboardSummary>('/api/v1/dashboard/summary'),

  listAccounts: (params: { type?: AccountType; status?: AccountStatus; includeSystem?: boolean; q?: string; page?: number; size?: number }) =>
    request<PageResult<Account>>(`/api/v1/accounts${buildQuery(params)}`),

  listOperationalAccounts: () => request<Account[]>('/api/v1/accounts/operational'),

  createAccount: (body: {
    holderName: string;
    email?: string;
    accountType: AccountType;
    currency: string;
    openingDeposit?: number;
  }) =>
    request<Account>('/api/v1/accounts', {
      method: 'POST',
      body: JSON.stringify(body),
    }),

  updateAccountStatus: (id: string, body: { status: AccountStatus; reason?: string }) =>
    request<Account>(`/api/v1/accounts/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify(body),
    }),

  listTransactions: (params: { type?: TransactionType; status?: TransactionStatus; accountId?: string; q?: string; page?: number; size?: number }) =>
    request<PageResult<Transaction>>(`/api/v1/transactions${buildQuery(params)}`),

  getTransaction: (id: string) => request<Transaction>(`/api/v1/transactions/${id}`),

  executeTransaction: (body: {
    idempotencyKey: string;
    type: TransactionType;
    amount: number;
    currency: string;
    sourceAccountId?: string;
    destinationAccountId?: string;
    description?: string;
  }) =>
    request<Transaction>('/api/v1/transactions', {
      method: 'POST',
      body: JSON.stringify(body),
    }),

  reverseTransaction: (id: string, body: { idempotencyKey: string; reason?: string }) =>
    request<Transaction>(`/api/v1/transactions/${id}/reverse`, {
      method: 'POST',
      body: JSON.stringify(body),
    }),

  refundTransaction: (id: string, body: { idempotencyKey: string; reason?: string }) =>
    request<Transaction>(`/api/v1/transactions/${id}/refund`, {
      method: 'POST',
      body: JSON.stringify(body),
    }),

  listLedgerEntries: (params: { accountId?: string; entryType?: EntryType; txRef?: string; page?: number; size?: number }) =>
    request<PageResult<LedgerEntry>>(`/api/v1/ledger/entries${buildQuery(params)}`),

  getTrialBalance: () => request<TrialBalance>('/api/v1/ledger/trial-balance'),

  listReconciliationBatches: () => request<ReconciliationBatch[]>('/api/v1/reconciliation/batches'),

  getReconciliationRecords: (batchId: string) =>
    request<ReconciliationRecord[]>(`/api/v1/reconciliation/batches/${batchId}/records`),

  importStatementCsv: (file: File, batchName?: string) => {
    const fd = new FormData();
    fd.append('file', file);
    if (batchName) fd.append('batchName', batchName);
    return request<ReconciliationBatch>('/api/v1/reconciliation/import', {
      method: 'POST',
      body: fd,
    });
  },

  resolveReconciliationRecord: (recordId: string, body: { transactionId?: string; note: string }) =>
    request<ReconciliationRecord>(`/api/v1/reconciliation/records/${recordId}/resolve`, {
      method: 'PATCH',
      body: JSON.stringify(body),
    }),

  exportReconciliationUrl: (batchId: string) => `${BASE}/api/v1/reconciliation/batches/${batchId}/export`,

  listAuditLogs: (params: { entityType?: string; action?: string; q?: string; page?: number; size?: number }) =>
    request<PageResult<AuditLog>>(`/api/v1/audit-logs${buildQuery(params)}`),

  resetDemoData: () =>
    request<{ status: string }>('/api/v1/system/reset-demo', {
      method: 'POST',
    }),
};

export function formatMoney(amount: number | string | null | undefined, currency = 'INR'): string {
  if (amount === null || amount === undefined) return '—';
  const num = typeof amount === 'string' ? Number(amount) : amount;
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(num);
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  });
}
