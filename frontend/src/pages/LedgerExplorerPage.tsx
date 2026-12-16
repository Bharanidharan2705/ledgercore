import { useCallback, useEffect, useState } from 'react';
import { ApiClientError, formatDateTime, formatMoney, ledgerApi } from '../api/client';
import type { EntryType, LedgerEntry, TrialBalance } from '../types/ledger';
import { EmptyState, ErrorBanner, LoadingRows, StatusBadge } from '../components/UiPrimitives';
import { CheckCircle2, AlertTriangle, Search } from 'lucide-react';

export function LedgerExplorerPage() {
  const [entries, setEntries] = useState<LedgerEntry[]>([]);
  const [trial, setTrial] = useState<TrialBalance | null>(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [total, setTotal] = useState(0);
  const [txRef, setTxRef] = useState('');
  const [entryType, setEntryType] = useState<EntryType | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [pageRes, trialRes] = await Promise.all([
        ledgerApi.listLedgerEntries({
          entryType: entryType || undefined,
          txRef: txRef.trim() || undefined,
          page,
          size: 20,
        }),
        ledgerApi.getTrialBalance(),
      ]);
      setEntries(pageRes.content);
      setTotal(pageRes.totalElements);
      setTotalPages(pageRes.totalPages);
      setTrial(trialRes);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load double-entry ledger');
    } finally {
      setLoading(false);
    }
  }, [entryType, txRef, page]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-charcoal-900">Double-Entry Ledger Explorer</h1>
          <p className="text-xs text-slate-500">Immutable debit and credit journal lines ({total} postings recorded).</p>
        </div>
        {trial && (
          <div className={`flex items-center gap-3 px-4 py-2 border rounded-md text-xs ${trial.balanced ? 'bg-emerald-50 border-emerald-200 text-emerald-900' : 'bg-rose-50 border-rose-200 text-rose-900'}`}>
            {trial.balanced ? <CheckCircle2 className="w-4 h-4" /> : <AlertTriangle className="w-4 h-4" />}
            <div>
              <span className="font-semibold">{trial.balanced ? 'Trial Balance Verified' : 'Trial Balance Mismatch'}</span>
              <span className="ml-3 font-mono tabular-nums">
                DR {formatMoney(trial.totalDebits)} · CR {formatMoney(trial.totalCredits)}
              </span>
            </div>
          </div>
        )}
      </div>

      <div className="bg-white border border-ivory-200 rounded-md p-3 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            aria-label="Filter by transaction reference"
            value={txRef}
            onChange={(e) => { setPage(0); setTxRef(e.target.value); }}
            placeholder="Filter by transaction reference (TXN-...)..."
            className="w-full pl-8 pr-3 py-1.5 text-xs border border-ivory-200 rounded-md"
          />
        </div>
        <select
          aria-label="Filter by entry side"
          value={entryType}
          onChange={(e) => { setPage(0); setEntryType(e.target.value as EntryType | ''); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All entries (DR + CR)</option>
          <option value="DEBIT">DEBIT only</option>
          <option value="CREDIT">CREDIT only</option>
        </select>
      </div>

      {error && <ErrorBanner message={error} onRetry={load} />}

      {loading ? (
        <LoadingRows cols={6} />
      ) : entries.length === 0 ? (
        <EmptyState title="No ledger postings match filters" description="Execute a transaction or clear the reference filter." />
      ) : (
        <div className="bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Transaction Ref</th>
                  <th className="px-4 py-2.5 font-medium">Type</th>
                  <th className="px-4 py-2.5 font-medium">Account</th>
                  <th className="px-4 py-2.5 font-medium">Entry</th>
                  <th className="px-4 py-2.5 font-medium text-right">Amount</th>
                  <th className="px-4 py-2.5 font-medium text-right">Balance After</th>
                  <th className="px-4 py-2.5 font-medium">Posted At</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {entries.map((le) => (
                  <tr key={le.id} className="hover:bg-ivory-50/70">
                    <td className="px-4 py-2.5 font-mono text-charcoal-900 whitespace-nowrap">{le.transactionReference}</td>
                    <td className="px-4 py-2.5 text-slate-700">{le.transactionType}</td>
                    <td className="px-4 py-2.5">
                      <span className="font-medium text-charcoal-900">{le.accountHolderName}</span>{' '}
                      <span className="font-mono text-[11px] text-slate-500">({le.accountNumber})</span>
                    </td>
                    <td className="px-4 py-2.5 whitespace-nowrap"><StatusBadge value={le.entryType} /></td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums font-medium text-charcoal-900 whitespace-nowrap">
                      {formatMoney(le.amount)}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums text-slate-700 whitespace-nowrap">
                      {formatMoney(le.balanceAfter)}
                    </td>
                    <td className="px-4 py-2.5 text-slate-500 whitespace-nowrap">{formatDateTime(le.createdAt)}</td>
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
    </div>
  );
}
