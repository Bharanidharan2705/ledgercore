import { useCallback, useEffect, useState } from 'react';
import { ApiClientError, formatDateTime, formatMoney, ledgerApi } from '../api/client';
import type { Account, AccountStatus, AccountType } from '../types/ledger';
import { EmptyState, ErrorBanner, LoadingRows, Modal, StatusBadge } from '../components/UiPrimitives';
import { Plus, Search } from 'lucide-react';

export function AccountsPage() {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [query, setQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState<AccountType | ''>('');
  const [statusFilter, setStatusFilter] = useState<AccountStatus | ''>('');
  const [includeSystem, setIncludeSystem] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [holderName, setHolderName] = useState('');
  const [email, setEmail] = useState('');
  const [accountType, setAccountType] = useState<AccountType>('CUSTOMER');
  const [openingDeposit, setOpeningDeposit] = useState('0');
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [statusTarget, setStatusTarget] = useState<Account | null>(null);
  const [nextStatus, setNextStatus] = useState<AccountStatus>('FROZEN');
  const [statusReason, setStatusReason] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await ledgerApi.listAccounts({
        type: typeFilter || undefined,
        status: statusFilter || undefined,
        includeSystem,
        q: query.trim() || undefined,
        page,
        size: 15,
      });
      setAccounts(res.content);
      setTotal(res.totalElements);
      setTotalPages(res.totalPages);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to load accounts');
    } finally {
      setLoading(false);
    }
  }, [typeFilter, statusFilter, includeSystem, query, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    setSubmitting(true);
    try {
      const depositNum = Number(openingDeposit || '0');
      if (Number.isNaN(depositNum) || depositNum < 0) {
        setFormError('Opening deposit must be zero or greater');
        setSubmitting(false);
        return;
      }
      await ledgerApi.createAccount({
        holderName: holderName.trim(),
        email: email.trim() || undefined,
        accountType,
        currency: 'INR',
        openingDeposit: depositNum,
      });
      setCreateOpen(false);
      setHolderName('');
      setEmail('');
      setOpeningDeposit('0');
      await load();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Failed to create account');
    } finally {
      setSubmitting(false);
    }
  };

  const handleUpdateStatus = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!statusTarget) return;
    setFormError(null);
    setSubmitting(true);
    try {
      await ledgerApi.updateAccountStatus(statusTarget.id, {
        status: nextStatus,
        reason: statusReason.trim() || undefined,
      });
      setStatusTarget(null);
      setStatusReason('');
      await load();
    } catch (err) {
      setFormError(err instanceof ApiClientError ? err.message : 'Unable to update status');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-charcoal-900">Account Registry</h1>
          <p className="text-xs text-slate-500">Manage simulated customer, business, and clearing accounts ({total} matching).</p>
        </div>
        <button
          type="button"
          onClick={() => { setFormError(null); setCreateOpen(true); }}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium bg-charcoal-900 text-white rounded-md hover:bg-charcoal-800 focus:outline-none focus:ring-2 focus:ring-slate-500"
        >
          <Plus className="w-3.5 h-3.5" /> New Account
        </button>
      </div>

      {/* Filters */}
      <div className="bg-white border border-ivory-200 rounded-md p-3 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[200px]">
          <Search className="w-3.5 h-3.5 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            aria-label="Search accounts"
            value={query}
            onChange={(e) => { setPage(0); setQuery(e.target.value); }}
            placeholder="Search holder name, account number, or email..."
            className="w-full pl-8 pr-3 py-1.5 text-xs border border-ivory-200 rounded-md focus:outline-none focus:ring-2 focus:ring-slate-400"
          />
        </div>
        <select
          aria-label="Filter by account type"
          value={typeFilter}
          onChange={(e) => { setPage(0); setTypeFilter(e.target.value as AccountType | ''); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All types</option>
          <option value="CUSTOMER">Customer</option>
          <option value="BUSINESS">Business</option>
        </select>
        <select
          aria-label="Filter by account status"
          value={statusFilter}
          onChange={(e) => { setPage(0); setStatusFilter(e.target.value as AccountStatus | ''); }}
          className="px-2.5 py-1.5 text-xs border border-ivory-200 rounded-md bg-white"
        >
          <option value="">All statuses</option>
          <option value="ACTIVE">Active</option>
          <option value="FROZEN">Frozen</option>
          <option value="CLOSED">Closed</option>
        </select>
        <label className="inline-flex items-center gap-1.5 text-xs text-slate-600 cursor-pointer">
          <input
            type="checkbox"
            checked={includeSystem}
            onChange={(e) => { setPage(0); setIncludeSystem(e.target.checked); }}
            className="rounded border-slate-300"
          />
          Show system clearing
        </label>
      </div>

      {error && <ErrorBanner message={error} onRetry={load} />}

      {loading ? (
        <LoadingRows cols={6} />
      ) : accounts.length === 0 ? (
        <EmptyState title="No accounts match current filters" description="Try clearing the search query or create a new operational account." />
      ) : (
        <div className="bg-white border border-ivory-200 rounded-md overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-ivory-50 text-slate-500 uppercase tracking-wider text-[11px] border-b border-ivory-200">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Account #</th>
                  <th className="px-4 py-2.5 font-medium">Holder</th>
                  <th className="px-4 py-2.5 font-medium">Type</th>
                  <th className="px-4 py-2.5 font-medium text-right">Balance</th>
                  <th className="px-4 py-2.5 font-medium">Status</th>
                  <th className="px-4 py-2.5 font-medium">Updated</th>
                  <th className="px-4 py-2.5 font-medium text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-ivory-100">
                {accounts.map((acc) => (
                  <tr key={acc.id} className="hover:bg-ivory-50/70">
                    <td className="px-4 py-2.5 font-mono text-charcoal-900 whitespace-nowrap">{acc.accountNumber}</td>
                    <td className="px-4 py-2.5">
                      <div className="font-medium text-charcoal-900">{acc.holderName}</div>
                      {acc.email && <div className="text-[11px] text-slate-500">{acc.email}</div>}
                    </td>
                    <td className="px-4 py-2.5 text-slate-700">{acc.accountType}</td>
                    <td className="px-4 py-2.5 text-right font-mono tabular-nums font-medium text-charcoal-900 whitespace-nowrap">
                      {formatMoney(acc.balance, acc.currency)}
                    </td>
                    <td className="px-4 py-2.5 whitespace-nowrap"><StatusBadge value={acc.status} /></td>
                    <td className="px-4 py-2.5 text-slate-500 whitespace-nowrap">{formatDateTime(acc.updatedAt)}</td>
                    <td className="px-4 py-2.5 text-right whitespace-nowrap">
                      {acc.accountType !== 'SYSTEM_CLEARING' && (
                        <button
                          type="button"
                          onClick={() => {
                            setFormError(null);
                            setStatusTarget(acc);
                            setNextStatus(acc.status === 'ACTIVE' ? 'FROZEN' : 'ACTIVE');
                          }}
                          className="px-2.5 py-1 text-[11px] font-medium border border-ivory-200 rounded hover:bg-ivory-100"
                        >
                          Manage Status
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

      {/* Create Account Modal */}
      <Modal open={createOpen} title="Open New Ledger Account" onClose={() => setCreateOpen(false)}>
        <form onSubmit={handleCreate} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <div>
            <label htmlFor="holder-name" className="block text-xs font-medium text-charcoal-800 mb-1">Account Holder Name *</label>
            <input
              id="holder-name"
              required
              value={holderName}
              onChange={(e) => setHolderName(e.target.value)}
              placeholder="e.g. Sahyadri Precision Works Pvt Ltd"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div>
            <label htmlFor="holder-email" className="block text-xs font-medium text-charcoal-800 mb-1">Contact Email</label>
            <input
              id="holder-email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="finance@company.in"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="acc-type" className="block text-xs font-medium text-charcoal-800 mb-1">Account Type</label>
              <select
                id="acc-type"
                value={accountType}
                onChange={(e) => setAccountType(e.target.value as AccountType)}
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
              >
                <option value="CUSTOMER">Customer</option>
                <option value="BUSINESS">Business</option>
              </select>
            </div>
            <div>
              <label htmlFor="opening-dep" className="block text-xs font-medium text-charcoal-800 mb-1">Opening Deposit (INR)</label>
              <input
                id="opening-dep"
                type="number"
                step="0.01"
                min="0"
                value={openingDeposit}
                onChange={(e) => setOpeningDeposit(e.target.value)}
                className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md font-mono"
              />
            </div>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Creating...' : 'Create Account'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Update Status Modal */}
      <Modal open={!!statusTarget} title={`Manage Status — ${statusTarget?.accountNumber ?? ''}`} onClose={() => setStatusTarget(null)}>
        <form onSubmit={handleUpdateStatus} className="space-y-4">
          {formError && <ErrorBanner message={formError} />}
          <p className="text-xs text-slate-600">
            Holder: <span className="font-medium text-charcoal-900">{statusTarget?.holderName}</span> · Current Balance:{' '}
            <span className="font-mono">{formatMoney(statusTarget?.balance)}</span>
          </p>
          <div>
            <label htmlFor="next-status" className="block text-xs font-medium text-charcoal-800 mb-1">Target Status</label>
            <select
              id="next-status"
              value={nextStatus}
              onChange={(e) => setNextStatus(e.target.value as AccountStatus)}
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md bg-white"
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="FROZEN">FROZEN</option>
              <option value="CLOSED">CLOSED</option>
            </select>
          </div>
          <div>
            <label htmlFor="status-reason" className="block text-xs font-medium text-charcoal-800 mb-1">Audit Reason</label>
            <input
              id="status-reason"
              value={statusReason}
              onChange={(e) => setStatusReason(e.target.value)}
              placeholder="Compliance review or customer request"
              className="w-full px-3 py-2 text-xs border border-ivory-200 rounded-md"
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setStatusTarget(null)} className="px-3.5 py-1.5 text-xs border border-ivory-200 rounded-md">Cancel</button>
            <button type="submit" disabled={submitting} className="px-3.5 py-1.5 text-xs font-medium bg-charcoal-900 text-white rounded-md disabled:opacity-50">
              {submitting ? 'Updating...' : 'Apply Status'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
