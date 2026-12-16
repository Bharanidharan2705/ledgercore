import { useCallback, useEffect, useState } from 'react';
import { ApiClientError, formatDateTime, formatMoney, ledgerApi } from '../api/client';
import type { Account, Transaction, TransactionStatus, TransactionType } from '../types/ledger';
import { EmptyState, ErrorBanner, LoadingRows, Modal, StatusBadge } from '../components/UiPrimitives';
import { Plus, RotateCcw, Search } from 'lucide-react';

export function TransactionsPage() {
  const [transactions, setTransactions] = useState<Transaction[]>([]);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [query, setQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState<TransactionType | ''>('');
  const [statusFilter, setStatusFilter] = useState<TransactionStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [bannerSuccess, setBannerSuccess] = useState<string | null>(null);

  const [newOpen, setNewOpen] = useState(false);
  const [txType, setTxType] = useState<TransactionType>('TRANSFER');
  const [sourceId, setSourceId] = useState('');
  const [destId, setDestId] = useState('');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [selectedTx, setSelectedTx] = useState<Transaction | null>(null);
  const [reverseTarget, setReverseTarget] = useState<{ tx: Transaction; mode: 'REVERSAL' | 'REFUND' } | null>(null);
  const [reverseReason, setReverseReason] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [txPage, opAccs] = await Promise.all([
        ledgerApi.listTransactions({
          type: typeFilter || undefined,
          status: statusFilter || undefined,
          q: query.trim() || undefined,
          page,
          size: 15,
        }),
        ledgerApi.listOperationalAccounts(),
      ]);
      setTransactions(txPage.content);
      setTotal(txPage.totalElements);
      setTotalPages(txPage.totalPages);
      setAccounts(opAccs);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load transactions');
    } finally {
      setLoading(false);
    }
  }, [typeFilter, statusFilter, query, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const openNewModal = () => {
    setFormError(null);
    setIdempotencyKey(`idem-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`);
    if (accounts.length >= 2) {
      setSourceId(accounts[0].id);
      setDestId(accounts[1].id);
    } else if (accounts.length === 1) {
      setSourceId(accounts[0].id);
      setDestId(accounts[0].id);
    }
    setAmount('');
    setDescription('');
    setNewOpen(true);
  };

  const handleSubmitTx = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    const num = Number(amount);
    if (Number.isNaN(num) || num <= 0) {
      setFormError('Transaction amount must be greater than zero');
      return;
    }
    setSubmitting(true);
    try {
      const created = await ledgerApi.executeTransaction({
        idempotencyKey: idempotencyKey.trim(),
        type: txType,
        amount: num,
        currency: 'INR',
        sourceAccountId: txType === 'DEPOSIT' ? undefined : sourceId || undefined,
        destinationAccountId: txType === 'WITHDRAWAL' ? undefined : destId || undefined,
        description: description.trim() || undefined,
      });
      setNewOpen(false);
      setBannerSuccess(`Executed ${created.reference} (${created.type}) for ${formatMoney(created.amount)}`);
      await load();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Transaction execution failed');
      await load();
    } finally {
      setSubmitting(false);
    }
  };

  const inspectTransaction = async (id: string) => {
    try {
      setSelectedTx(await ledgerApi.getTransaction(id));
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to fetch transaction details');
    }
  };

  const handleReverse = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reverseTarget) return;
    setFormError(null);
    setSubmitting(true);
    try {
      const key = `comp-${reverseTarget.mode.toLowerCase()}-${reverseTarget.tx.id}-${Date.now()}`;
      const res =
        reverseTarget.mode === 'REVERSAL'
          ? await ledgerApi.reverseTransaction(reverseTarget.tx.id, { idempotencyKey: key, reason: reverseReason })
          : await ledgerApi.refundTransaction(reverseTarget.tx.id, { idempotencyKey: key, reason: reverseReason });
      setReverseTarget(null);
      setReverseReason('');
      setBannerSuccess(`${reverseTarget.mode} ${res.reference} posted for ${reverseTarget.tx.reference}`);
      await load();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Compensation transaction failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-charcoal-900">Transaction Explorer</h1>
          <p className="text-xs text-slate-500">Execute idempotent deposits, withdrawals, transfers, reversals, and refunds ({total} records).</p>
        </div>
        <button
          type="button"
          onClick={openNewModal}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium bg-charcoal-900 text-white rounded-md hover:bg-charcoal-800"
        >
          <Plus className="w-3.5 h-3.5" /> New Transaction
        </button>
      </div>

      {bannerSuccess && (
        <div className="flex items-center justify-between border border-emerald-200 bg-emerald-50 text-emerald-900 px-4 py-2.5 rounded-md text-xs">
          <span>{bannerSuccess}</span>
          <button type="button" onClick={() => setBannerSuccess(null)} className="font-medium underline">Dismiss</button>
        </div>
      )}

      <div className="bg-white border border-ivory-200 rounded-md p-3 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            aria-label="Search transactions"
            value={query}
            onChange={(e) => { setPage(0); setQuery(e.target.value); }}
            placeholder="Search reference (TXN-...) or description..."
            className="w-full pl-8 pr-3 py-1.5 text-xs border border-ivory-200 rounded-md"
          />
        </div>
        <select
          aria-label="Filter by type"
          value={typeFilter}
          onChange={(e) => { setPage(0); setTypeFilter(e.target.value as TransactionType | ''); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All types</option>
          <option value="DEPOSIT">Deposit</option>
          <option value="WITHDRAWAL">Withdrawal</option>
          <option value="TRANSFER">Transfer</option>
          <option value="REVERSAL">Reversal</option>
          <option value="REFUND">Refund</option>
        </select>
        <select
          aria-label="Filter by status"
          value={statusFilter}
          onChange={(e) => { setPage(0); setStatusFilter(e.target.value as TransactionStatus | ''); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All statuses</option>
          <option value="COMPLETED">Completed</option>
          <option value="FAILED">Failed</option>
          <option value="REVERSED">Reversed</option>
        </select>
      </div>

      {error && <ErrorBanner message={error} onRetry={load} />}

      {loading ? (
        <LoadingRows cols={7} />
      ) : transactions.length === 0 ? (
        <EmptyState title="No transactions found" description="Adjust filters or initiate a new deposit, withdrawal, or transfer." />
      ) : (
        <div className="bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Reference</th>
                  <th className="px-4 py-2.5 font-medium">Type</th>
                  <th className="px-4 py-2.5 font-medium">Flow</th>
                  <th className="px-4 py-2.5 font-medium text-right">Amount</th>
                  <th className="px-4 py-2.5 font-medium">Status</th>
                  <th className="px-4 py-2.5 font-medium">Created</th>
                  <th className="px-4 py-2.5 font-medium text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {transactions.map((tx) => (
                  <tr key={tx.id} className="hover:bg-ivory-50/70">
                    <td className="px-4 py-2.5 font-mono whitespace-nowrap">
                      <button type="button" onClick={() => inspectTransaction(tx.id)} className="text-charcoal-900 underline decoration-slate-300 hover:decoration-charcoal-900">
                        {tx.reference}
                      </button>
                    </td>
                    <td className="px-4 py-2.5 font-medium text-slate-700">{tx.type}</td>
                    <td className="px-4 py-2.5 text-slate-600">
                      <div>{tx.sourceHolderName ?? 'External Clearing'} → {tx.destinationHolderName ?? 'External Clearing'}</div>
                      {tx.failureReason && <div className="text-[11px] text-rose-700">{tx.failureReason}</div>}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums font-medium text-charcoal-900 whitespace-nowrap">
                      {formatMoney(tx.amount, tx.currency)}
                    </td>
                    <td className="px-4 py-2.5 whitespace-nowrap"><StatusBadge value={tx.status} /></td>
                    <td className="px-4 py-2.5 text-slate-500 whitespace-nowrap">{formatDateTime(tx.createdAt)}</td>
                    <td className="px-4 py-2.5 text-right whitespace-nowrap space-x-1.5">
                      <button
                        type="button"
                        onClick={() => inspectTransaction(tx.id)}
                        className="px-2 py-1 text-[11px] border border-ivory-200 rounded hover:bg-ivory-100"
                      >
                        Ledger Legs
                      </button>
                      {tx.status === 'COMPLETED' && tx.type !== 'REVERSAL' && tx.type !== 'REFUND' && (
                        <button
                          type="button"
                          onClick={() => { setFormError(null); setReverseReason(''); setReverseTarget({ tx, mode: 'REVERSAL' }); }}
                          className="inline-flex items-center gap-1 px-2 py-1 text-[11px] border border-ivory-200 rounded hover:bg-ivory-100"
                        >
                          <RotateCcw className="w-3 h-3" /> Reverse
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {totalPages > 1 && (
            <div className="flex items-center justify-between px-4 py-2.5 border-t border-ivory-200 text-xs text-slate-600">
              <span>Page {page + 1} of {totalPages}</span>
              <div className="flex gap-2">
                <button type="button" disabled={page === 0} onClick={() => setPage((p) => p - 1)} className="px-2.5 py-1 border border-ivory-200 rounded disabled:opacity-40">Previous</button>
                <button type="button" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)} className="px-2.5 py-1 border border-ivory-200 rounded disabled:opacity-40">Next</button>
              </div>
            </div>
          )}
        </div>
      )}

      {/* New Transaction Modal */}
      <Modal open={newOpen} title="Execute Financial Transaction" onClose={() => setNewOpen(false)}>
        <form onSubmit={handleSubmitTx} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="tx-type" className="block text-xs font-medium text-charcoal-800 mb-1">Operation Type</label>
              <select
                id="tx-type"
                value={txType}
                onChange={(e) => setTxType(e.target.value as TransactionType)}
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
              >
                <option value="TRANSFER">Transfer</option>
                <option value="DEPOSIT">Deposit</option>
                <option value="WITHDRAWAL">Withdrawal</option>
              </select>
            </div>
            <div>
              <label htmlFor="tx-amount" className="block text-xs font-medium text-charcoal-800 mb-1">Amount (INR) *</label>
              <input
                id="tx-amount"
                type="number"
                step="0.01"
                min="0.01"
                required
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                placeholder="1000.00"
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md font-mono"
              />
            </div>
          </div>

          {txType !== 'DEPOSIT' && (
            <div>
              <label htmlFor="tx-source" className="block text-xs font-medium text-charcoal-800 mb-1">Source Account *</label>
              <select
                id="tx-source"
                value={sourceId}
                onChange={(e) => setSourceId(e.target.value)}
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
              >
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.holderName} ({a.accountNumber}) — {formatMoney(a.balance, a.currency)} [{a.status}]
                  </option>
                ))}
              </select>
            </div>
          )}

          {txType !== 'WITHDRAWAL' && (
            <div>
              <label htmlFor="tx-dest" className="block text-xs font-medium text-charcoal-800 mb-1">Destination Account *</label>
              <select
                id="tx-dest"
                value={destId}
                onChange={(e) => setDestId(e.target.value)}
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
              >
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.holderName} ({a.accountNumber}) — {formatMoney(a.balance, a.currency)} [{a.status}]
                  </option>
                ))}
              </select>
            </div>
          )}

          <div>
            <label htmlFor="tx-idem" className="block text-xs font-medium text-charcoal-800 mb-1">Idempotency Key *</label>
            <input
              id="tx-idem"
              required
              value={idempotencyKey}
              onChange={(e) => setIdempotencyKey(e.target.value)}
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md font-mono"
            />
          </div>

          <div>
            <label htmlFor="tx-desc" className="block text-xs font-medium text-charcoal-800 mb-1">Description</label>
            <input
              id="tx-desc"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Settlement note or invoice reference"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setNewOpen(false)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Posting...' : 'Post Transaction'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Ledger Detail Modal */}
      <Modal open={!!selectedTx} title={`Transaction ${selectedTx?.reference ?? ''}`} onClose={() => setSelectedTx(null)}>
        {selectedTx && (
          <div className="space-y-4 text-xs">
            <div className="grid grid-cols-2 gap-2 bg-ivory-50 p-3 rounded border border-ivory-200">
              <div><span className="text-slate-500">Type:</span> <span className="font-medium">{selectedTx.type}</span></div>
              <div><span className="text-slate-500">Status:</span> <StatusBadge value={selectedTx.status} /></div>
              <div><span className="text-slate-500">Amount:</span> <span className="font-mono font-medium">{formatMoney(selectedTx.amount)}</span></div>
              <div><span className="text-slate-500">Idempotency:</span> <span className="font-mono break-all">{selectedTx.idempotencyKey}</span></div>
            </div>
            <div>
              <h3 className="font-semibold text-charcoal-900 mb-2">Balanced Double-Entry Postings</h3>
              {selectedTx.ledgerEntries.length === 0 ? (
                <p className="text-slate-500">No ledger entries recorded (transaction did not settle).</p>
              ) : (
                <table className="w-full border border-ivory-200 text-xs">
                  <thead className="bg-ivory-50 text-slate-500">
                    <tr>
                      <th className="px-3 py-1.5 text-left">Account</th>
                      <th className="px-3 py-1.5 text-left">Side</th>
                      <th className="px-3 py-1.5 text-right">Amount</th>
                      <th className="px-3 py-1.5 text-right">Balance After</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-ivory-100">
                    {selectedTx.ledgerEntries.map((le) => (
                      <tr key={le.id}>
                        <td className="px-3 py-1.5">{le.accountHolderName} <span className="font-mono text-[11px] text-slate-500">({le.accountNumber})</span></td>
                        <td className="px-3 py-1.5"><StatusBadge value={le.entryType} /></td>
                        <td className="px-3 py-1.5 text-right font-mono tabular-nums">{formatMoney(le.amount)}</td>
                        <td className="px-3 py-1.5 text-right font-mono tabular-nums">{formatMoney(le.balanceAfter)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}
      </Modal>

      {/* Reverse / Refund Confirmation Modal */}
      <Modal
        open={!!reverseTarget}
        title={`Confirm ${reverseTarget?.mode ?? ''} — ${reverseTarget?.tx.reference ?? ''}`}
        onClose={() => setReverseTarget(null)}
      >
        <form onSubmit={handleReverse} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <p className="text-xs text-slate-600">
            This posts an immutable compensating transaction for{' '}
            <span className="font-mono font-medium text-charcoal-900">{formatMoney(reverseTarget?.tx.amount)}</span>{' '}
            and transitions the original record to <span className="font-mono">REVERSED</span>.
          </p>
          <div>
            <label htmlFor="rev-mode" className="block text-xs font-medium text-charcoal-800 mb-1">Compensation Type</label>
            <select
              id="rev-mode"
              value={reverseTarget?.mode ?? 'REVERSAL'}
              onChange={(e) => reverseTarget && setReverseTarget({ ...reverseTarget, mode: e.target.value as 'REVERSAL' | 'REFUND' })}
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
            >
              <option value="REVERSAL">REVERSAL</option>
              <option value="REFUND">REFUND</option>
            </select>
          </div>
          <div>
            <label htmlFor="rev-reason" className="block text-xs font-medium text-charcoal-800 mb-1">Reason *</label>
            <input
              id="rev-reason"
              required
              value={reverseReason}
              onChange={(e) => setReverseReason(e.target.value)}
              placeholder="Duplicate instruction or merchant refund"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setReverseTarget(null)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Executing...' : 'Confirm Compensation'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
