import { useCallback, useEffect, useState } from 'react';
import { ApiClientError, formatDateTime, ledgerApi } from '../api/client';
import type { AuditLog } from '../types/ledger';
import { EmptyState, ErrorBanner, LoadingRows } from '../components/UiPrimitives';
import { Search } from 'lucide-react';

export function AuditHistoryPage() {
  const [logs, setLogs] = useState<AuditLog[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [entityType, setEntityType] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await ledgerApi.listAuditLogs({
        entityType: entityType || undefined,
        q: query.trim() || undefined,
        page,
        size: 20,
      });
      setLogs(res.content);
      setTotal(res.totalElements);
      setTotalPages(res.totalPages);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load audit trail');
    } finally {
      setLoading(false);
    }
  }, [entityType, query, page]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-lg font-semibold text-charcoal-900">Audit &amp; Compliance Trail</h1>
        <p className="text-xs text-slate-500">Chronological log of account lifecycle updates, financial postings, failures, and reconciliation actions ({total} events).</p>
      </div>

      <div className="bg-white border border-ivory-200 rounded-md p-3 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            aria-label="Search audit events"
            value={query}
            onChange={(e) => { setPage(0); setQuery(e.target.value); }}
            placeholder="Search event details or entity ID..."
            className="w-full pl-8 pr-3 py-1.5 text-xs border border-ivory-200 rounded-md"
          />
        </div>
        <select
          aria-label="Filter by entity type"
          value={entityType}
          onChange={(e) => { setPage(0); setEntityType(e.target.value); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All entities</option>
          <option value="TRANSACTION">Transaction</option>
          <option value="ACCOUNT">Account</option>
          <option value="RECONCILIATION_BATCH">Reconciliation Batch</option>
          <option value="RECONCILIATION_RECORD">Reconciliation Record</option>
        </select>
      </div>

      {error && <ErrorBanner message={error} onRetry={load} />}

      {loading ? (
        <LoadingRows cols={5} />
      ) : logs.length === 0 ? (
        <EmptyState title="No audit events match current filters" description="Clear the search filter or perform an operation." />
      ) : (
        <div className="bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Timestamp</th>
                  <th className="px-4 py-2.5 font-medium">Actor</th>
                  <th className="px-4 py-2.5 font-medium">Action</th>
                  <th className="px-4 py-2.5 font-medium">State Transition</th>
                  <th className="px-4 py-2.5 font-medium">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {logs.map((a) => (
                  <tr key={a.id} className="hover:bg-ivory-50/70">
                    <td className="px-4 py-2.5 text-slate-500 whitespace-nowrap">{formatDateTime(a.createdAt)}</td>
                    <td className="px-4 py-2.5 font-mono text-slate-700 whitespace-nowrap">{a.actor}</td>
                    <td className="px-4 py-2.5 font-mono text-charcoal-900 whitespace-nowrap">{a.action}</td>
                    <td className="px-4 py-2.5 font-mono text-[11px] text-slate-600 whitespace-nowrap">
                      {a.previousState ?? '—'} → {a.newState ?? '—'}
                    </td>
                    <td className="px-4 py-2.5 text-charcoal-800">{a.details}</td>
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
