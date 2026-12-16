import { useCallback, useEffect, useState } from 'react';
import { ApiClientError, formatDateTime, formatMoney, ledgerApi } from '../api/client';
import type { ReconciliationBatch, ReconciliationRecord } from '../types/ledger';
import { EmptyState, ErrorBanner, LoadingRows, Modal, StatusBadge } from '../components/UiPrimitives';
import { Download, Upload } from 'lucide-react';

export function ReconciliationPage() {
  const [batches, setBatches] = useState<ReconciliationBatch[]>([]);
  const [selectedBatchId, setSelectedBatchId] = useState<string>('');
  const [records, setRecords] = useState<ReconciliationRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [importOpen, setImportOpen] = useState(false);
  const [batchName, setBatchName] = useState('');
  const [csvFile, setCsvFile] = useState<File | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [resolveTarget, setResolveTarget] = useState<ReconciliationRecord | null>(null);
  const [resolveNote, setResolveNote] = useState('');

  const loadBatches = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await ledgerApi.listReconciliationBatches();
      setBatches(list);
      if (list.length > 0) {
        const targetId = list.some((b) => b.id === selectedBatchId) ? selectedBatchId : list[0].id;
        setSelectedBatchId(targetId);
        setRecords(await ledgerApi.getReconciliationRecords(targetId));
      } else {
        setRecords([]);
      }
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load reconciliation batches');
    } finally {
      setLoading(false);
    }
  }, [selectedBatchId]);

  useEffect(() => {
    void loadBatches();
  }, [loadBatches]);

  const handleSelectBatch = async (batchId: string) => {
    setSelectedBatchId(batchId);
    setLoading(true);
    try {
      setRecords(await ledgerApi.getReconciliationRecords(batchId));
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load batch records');
    } finally {
      setLoading(false);
    }
  };

  const handleImport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!csvFile) {
      setFormError('Please select a .csv bank statement file');
      return;
    }
    setFormError(null);
    setSubmitting(true);
    try {
      const created = await ledgerApi.importStatementCsv(csvFile, batchName.trim() || undefined);
      setImportOpen(false);
      setBatchName('');
      setCsvFile(null);
      setSelectedBatchId(created.id);
      await loadBatches();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'CSV import failed');
    } finally {
      setSubmitting(false);
    }
  };

  const handleResolve = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!resolveTarget) return;
    setFormError(null);
    setSubmitting(true);
    try {
      await ledgerApi.resolveReconciliationRecord(resolveTarget.id, { note: resolveNote.trim() });
      setResolveTarget(null);
      setResolveNote('');
      await handleSelectBatch(selectedBatchId);
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Failed to resolve record');
    } finally {
      setSubmitting(false);
    }
  };

  const activeBatch = batches.find((b) => b.id === selectedBatchId) ?? null;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-charcoal-900">Statement Reconciliation Workspace</h1>
          <p className="text-xs text-slate-500">Match external bank settlement CSVs against internal transactions, inspect exceptions, and export audit reports.</p>
        </div>
        <div className="flex items-center gap-2">
          {activeBatch && (
            <a
              href={ledgerApi.exportReconciliationUrl(activeBatch.id)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium bg-white border border-ivory-200 rounded-md hover:bg-ivory-100"
            >
              <Download className="w-3.5 h-3.5" /> Export CSV Report
            </a>
          )}
          <button
            type="button"
            onClick={() => { setFormError(null); setImportOpen(true); }}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium bg-charcoal-900 text-white rounded-md hover:bg-charcoal-800"
          >
            <Upload className="w-3.5 h-3.5" /> Import Statement CSV
          </button>
        </div>
      </div>

      {error && <ErrorBanner message={error} onRetry={loadBatches} />}

      {batches.length > 0 && (
        <div className="bg-white border border-ivory-200 rounded-md p-4 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <label htmlFor="batch-select" className="text-xs font-medium text-charcoal-800">Settlement Batch:</label>
              <select
                id="batch-select"
                value={selectedBatchId}
                onChange={(e) => handleSelectBatch(e.target.value)}
                className="px-3 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
              >
                {batches.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.batchName} ({b.fileName}) — {formatDateTime(b.createdAt)}
                  </option>
                ))}
              </select>
            </div>
            {activeBatch && (
              <div className="flex flex-wrap gap-4 text-xs">
                <span>Total: <strong className="font-mono">{activeBatch.totalRecords}</strong></span>
                <span className="text-emerald-800">Matched: <strong className="font-mono">{activeBatch.matchedCount}</strong></span>
                <span className="text-amber-800">Discrepancies: <strong className="font-mono">{activeBatch.discrepancyCount}</strong></span>
                <span className="text-rose-800">Unmatched: <strong className="font-mono">{activeBatch.unmatchedCount}</strong></span>
                <span className="text-slate-700">Duplicates: <strong className="font-mono">{activeBatch.duplicateCount}</strong></span>
              </div>
            )}
          </div>
        </div>
      )}

      {loading ? (
        <LoadingRows cols={7} />
      ) : records.length === 0 ? (
        <EmptyState title="No reconciliation batches imported" description="Upload a CSV statement with external_reference, transaction_reference, statement_date, amount, entry_direction." />
      ) : (
        <div className="bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">External Ref</th>
                  <th className="px-4 py-2.5 font-medium">Internal Tx Ref</th>
                  <th className="px-4 py-2.5 font-medium">Date</th>
                  <th className="px-4 py-2.5 font-medium text-right">Statement Amt</th>
                  <th className="px-4 py-2.5 font-medium text-right">Internal Amt</th>
                  <th className="px-4 py-2.5 font-medium">Match Status</th>
                  <th className="px-4 py-2.5 font-medium">Resolution</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {records.map((r) => {
                  const needsAction = r.matchStatus !== 'MATCHED' && r.matchStatus !== 'MANUALLY_RESOLVED';
                  return (
                    <tr key={r.id} className="hover:bg-ivory-50/70">
                      <td className="px-4 py-2.5 font-mono text-charcoal-900 whitespace-nowrap">{r.externalReference}</td>
                      <td className="px-4 py-2.5 font-mono text-slate-700 whitespace-nowrap">{r.transactionReference || '—'}</td>
                      <td className="px-4 py-2.5 text-slate-600 whitespace-nowrap">{r.statementDate}</td>
                      <td className="px-4 py-2.5 text-right font-mono tabular-nums whitespace-nowrap">{formatMoney(r.statementAmount)}</td>
                      <td className="px-4 py-2.5 text-right font-mono tabular-nums whitespace-nowrap">{formatMoney(r.internalAmount)}</td>
                      <td className="px-4 py-2.5 whitespace-nowrap"><StatusBadge value={r.matchStatus} /></td>
                      <td className="px-4 py-2.5">
                        {needsAction ? (
                          <button
                            type="button"
                            onClick={() => { setFormError(null); setResolveNote(''); setResolveTarget(r); }}
                            className="px-2.5 py-1 text-[11px] font-medium border border-ivory-200 rounded hover:bg-ivory-100"
                          >
                            Resolve Exception
                          </button>
                        ) : (
                          <span className="text-slate-500">{r.resolutionNote ?? 'Auto-matched'}</span>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Import Modal */}
      <Modal open={importOpen} title="Import Bank Statement CSV" onClose={() => setImportOpen(false)}>
        <form onSubmit={handleImport} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <div>
            <label htmlFor="batch-name" className="block text-xs font-medium text-charcoal-800 mb-1">Batch Label</label>
            <input
              id="batch-name"
              value={batchName}
              onChange={(e) => setBatchName(e.target.value)}
              placeholder="e.g. ICICI Daily Settlement 2026-12-15"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div>
            <label htmlFor="csv-file" className="block text-xs font-medium text-charcoal-800 mb-1">Statement CSV File *</label>
            <input
              id="csv-file"
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setCsvFile(e.target.files?.[0] ?? null)}
              className="w-full text-xs text-slate-600"
            />
            <p className="mt-1.5 text-[11px] font-mono text-slate-500">
              Columns: external_reference,transaction_reference,statement_date,amount,entry_direction
            </p>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setImportOpen(false)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Reconciling...' : 'Run Reconciliation'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Manual Resolve Modal */}
      <Modal open={!!resolveTarget} title={`Resolve Exception — ${resolveTarget?.externalReference ?? ''}`} onClose={() => setResolveTarget(null)}>
        <form onSubmit={handleResolve} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <div className="text-xs bg-ivory-50 p-3 rounded border border-ivory-200 space-y-1">
            <div>Status: <StatusBadge value={resolveTarget?.matchStatus ?? ''} /></div>
            <div>Statement Amount: <span className="font-mono">{formatMoney(resolveTarget?.statementAmount)}</span></div>
            <div>Internal Amount: <span className="font-mono">{formatMoney(resolveTarget?.internalAmount)}</span></div>
          </div>
          <div>
            <label htmlFor="resolve-note" className="block text-xs font-medium text-charcoal-800 mb-1">Resolution Note *</label>
            <textarea
              id="resolve-note"
              required
              rows={3}
              value={resolveNote}
              onChange={(e) => setResolveNote(e.target.value)}
              placeholder="Document bank fee variance, manual clearing adjustment, or duplicate void..."
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setResolveTarget(null)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Saving...' : 'Mark Resolved'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
