import { useEffect, useState } from 'react';
import { ledgerApi, formatMoney, formatDateTime, ApiClientError } from '../api/client';
import type { DashboardSummary } from '../types/ledger';
import { ErrorBanner, LoadingRows, Modal, StatusBadge } from '../components/UiPrimitives';
import { CheckCircle2, AlertTriangle, RefreshCw, ArrowUpRight } from 'lucide-react';

export function OverviewPage({ onNavigate }: { onNavigate: (tab: string) => void }) {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [resetOpen, setResetOpen] = useState(false);
  const [resetting, setResetting] = useState(false);

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      setSummary(await ledgerApi.getDashboardSummary());
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to reach LedgerCore API');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleResetDemo = async () => {
    setResetting(true);
    try {
      await ledgerApi.resetDemoData();
      setResetOpen(false);
      await load();
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to reset demonstration data');
    } finally {
      setResetting(false);
    }
  };

  if (loading && !summary) return <LoadingRows cols={4} />;
  if (error && !summary) return <ErrorBanner message={error} onRetry={load} />;
  if (!summary) return null;

  const maxTypeVolume = Math.max(1, ...summary.volumeByType.map((v) => Number(v.volume)));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-charcoal-900">Treasury &amp; Ledger Overview</h1>
          <p className="text-xs text-slate-500">Live balances, double-entry integrity, and settlement metrics computed directly from PostgreSQL.</p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={load}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium bg-white border border-ivory-200 rounded-md hover:bg-ivory-100 focus:outline-none focus:ring-2 focus:ring-slate-400"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Refresh
          </button>
          <button
            type="button"
            onClick={() => setResetOpen(true)}
            className="px-3 py-1.5 text-xs font-medium text-slate-700 bg-white border border-ivory-200 rounded-md hover:bg-ivory-100 focus:outline-none focus:ring-2 focus:ring-slate-400"
          >
            Reset Demo Dataset
          </button>
        </div>
      </div>

      {error && <ErrorBanner message={error} onRetry={load} />}

      {/* KPI Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white border border-ivory-200 rounded-md p-4">
          <p className="text-[11px] font-medium uppercase tracking-wider text-slate-500">Customer &amp; Business Float</p>
          <p className="mt-2 text-2xl font-semibold tabular-nums text-charcoal-900">
            {formatMoney(summary.totalCustomerLiquidity)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary.activeAccounts} active · {summary.frozenAccounts} frozen accounts
          </p>
        </div>

        <div className="bg-white border border-ivory-200 rounded-md p-4">
          <p className="text-[11px] font-medium uppercase tracking-wider text-slate-500">Settled Transaction Volume</p>
          <p className="mt-2 text-2xl font-semibold tabular-nums text-charcoal-900">
            {formatMoney(summary.completedVolume)}
          </p>
          <p className="mt-1 text-xs text-slate-500">
            {summary.completedTransactions} completed · {summary.failedTransactions} failed · {summary.reversedTransactions} reversed
          </p>
        </div>

        <div className="bg-white border border-ivory-200 rounded-md p-4">
          <p className="text-[11px] font-medium uppercase tracking-wider text-slate-500">Double-Entry Trial Balance</p>
          <div className="mt-2 flex items-center gap-2">
            {summary.ledgerBalanced ? (
              <CheckCircle2 className="w-5 h-5 text-emerald-700 shrink-0" />
            ) : (
              <AlertTriangle className="w-5 h-5 text-rose-700 shrink-0" />
            )}
            <span className="text-lg font-semibold text-charcoal-900">
              {summary.ledgerBalanced ? 'Balanced (0.00 Drift)' : 'Out of Balance'}
            </span>
          </div>
          <p className="mt-1 text-xs font-mono tabular-nums text-slate-500">
            DR {formatMoney(summary.totalLedgerDebits)} = CR {formatMoney(summary.totalLedgerCredits)}
          </p>
        </div>

        <div className="bg-white border border-ivory-200 rounded-md p-4">
          <p className="text-[11px] font-medium uppercase tracking-wider text-slate-500">Reconciliation Exceptions</p>
          <p className="mt-2 text-2xl font-semibold tabular-nums text-charcoal-900">
            {summary.openReconciliationExceptions}
          </p>
          <button
            type="button"
            onClick={() => onNavigate('reconciliation')}
            className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-teal-800 hover:underline"
          >
            Inspect reconciliation workspace <ArrowUpRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Breakdown & Recent Financial Events */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <section className="bg-white border border-ivory-200 rounded-md p-5">
          <h2 className="text-sm font-semibold text-charcoal-900">Volume by Transaction Type</h2>
          <p className="text-xs text-slate-500 mt-0.5">Distribution across settled and reversed operations.</p>
          <div className="mt-5 space-y-4">
            {summary.volumeByType.map((item) => {
              const pct = Math.round((Number(item.volume) / maxTypeVolume) * 100);
              return (
                <div key={item.type}>
                  <div className="flex items-center justify-between text-xs mb-1">
                    <span className="font-medium text-charcoal-800">{item.type} ({item.count})</span>
                    <span className="font-mono tabular-nums text-slate-700">{formatMoney(item.volume)}</span>
                  </div>
                  <div className="h-2 w-full bg-ivory-100 rounded-sm overflow-hidden">
                    <div className="h-full bg-slate-700 rounded-sm" style={{ width: `${Math.max(4, pct)}%` }} />
                  </div>
                </div>
              );
            })}
          </div>
        </section>

        <section className="lg:col-span-2 bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="flex items-center justify-between px-5 py-3.5 border-b border-ivory-200">
            <h2 className="text-sm font-semibold text-charcoal-900">Recent Financial Events</h2>
            <button
              type="button"
              onClick={() => onNavigate('transactions')}
              className="text-xs font-medium text-teal-800 hover:underline"
            >
              View all transactions
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Reference</th>
                  <th className="px-4 py-2.5 font-medium">Type</th>
                  <th className="px-4 py-2.5 font-medium">Parties</th>
                  <th className="px-4 py-2.5 font-medium text-right">Amount</th>
                  <th className="px-4 py-2.5 font-medium">Status</th>
                  <th className="px-4 py-2.5 font-medium">Timestamp</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {summary.recentTransactions.map((tx) => (
                  <tr key={tx.id} className="hover:bg-ivory-50/70">
                    <td className="px-4 py-2.5 font-mono text-charcoal-900 whitespace-nowrap">{tx.reference}</td>
                    <td className="px-4 py-2.5 font-medium text-slate-700">{tx.type}</td>
                    <td className="px-4 py-2.5 text-slate-600 max-w-[220px] truncate">
                      {tx.sourceHolderName ?? 'External Clearing'} → {tx.destinationHolderName ?? 'External Clearing'}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums text-charcoal-900 whitespace-nowrap">
                      {formatMoney(tx.amount, tx.currency)}
                    </td>
                    <td className="px-4 py-2.5 whitespace-nowrap">
                      <StatusBadge value={tx.status} />
                    </td>
                    <td className="px-4 py-2.5 text-slate-500 whitespace-nowrap">{formatDateTime(tx.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      </div>

      <Modal open={resetOpen} title="Reset Demonstration Dataset" onClose={() => setResetOpen(false)}>
        <p className="text-sm text-slate-600">
          This restores all accounts, double-entry ledger postings, transactions, reconciliation batches, and audit logs back to the deterministic baseline dataset.
        </p>
        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            onClick={() => setResetOpen(false)}
            className="px-3.5 py-1.5 text-xs font-medium border border-ivory-200 rounded-md hover:bg-ivory-100"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={resetting}
            onClick={handleResetDemo}
            className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md hover:bg-charcoal-800 disabled:opacity-50"
          >
            {resetting ? 'Restoring...' : 'Confirm Reset'}
          </button>
        </div>
      </Modal>
    </div>
  );
}
