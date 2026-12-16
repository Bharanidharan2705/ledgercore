import { useState } from 'react';
import {
  LayoutDashboard,
  Wallet,
  ArrowLeftRight,
  BookOpenCheck,
  FileCheck2,
  ShieldCheck,
  Menu,
  X,
} from 'lucide-react';
import { OverviewPage } from './pages/OverviewPage';
import { AccountsPage } from './pages/AccountsPage';
import { TransactionsPage } from './pages/TransactionsPage';
import { LedgerExplorerPage } from './pages/LedgerExplorerPage';
import { ReconciliationPage } from './pages/ReconciliationPage';
import { AuditHistoryPage } from './pages/AuditHistoryPage';

const NAV_ITEMS = [
  { id: 'overview', label: 'Overview', icon: LayoutDashboard },
  { id: 'accounts', label: 'Accounts', icon: Wallet },
  { id: 'transactions', label: 'Transactions', icon: ArrowLeftRight },
  { id: 'ledger', label: 'Ledger Explorer', icon: BookOpenCheck },
  { id: 'reconciliation', label: 'Reconciliation', icon: FileCheck2 },
  { id: 'audit', label: 'Audit History', icon: ShieldCheck },
] as const;

type NavId = (typeof NAV_ITEMS)[number]['id'];

export default function App() {
  const [activeTab, setActiveTab] = useState<NavId>('overview');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const selectTab = (id: string) => {
    setActiveTab(id as NavId);
    setMobileMenuOpen(false);
  };

  return (
    <div className="min-h-screen flex flex-col md:flex-row bg-ivory-50 text-charcoal-900">
      {/* Mobile Header */}
      <header className="md:hidden flex items-center justify-between px-4 py-3 bg-white border-b border-ivory-200">
        <div className="flex items-center gap-2">
          <div className="w-6 h-6 rounded bg-charcoal-900 text-ivory-50 flex items-center justify-center font-mono text-xs font-bold">
            LC
          </div>
          <span className="text-sm font-semibold tracking-tight">LedgerCore</span>
        </div>
        <button
          type="button"
          aria-label="Toggle navigation"
          onClick={() => setMobileMenuOpen((v) => !v)}
          className="p-1.5 rounded border border-ivory-200 text-charcoal-800"
        >
          {mobileMenuOpen ? <X className="w-4 h-4" /> : <Menu className="w-4 h-4" />}
        </button>
      </header>

      {/* Sidebar */}
      <aside
        className={`${
          mobileMenuOpen ? 'block' : 'hidden'
        } md:block w-full md:w-60 shrink-0 bg-white border-b md:border-b-0 md:border-r border-ivory-200`}
      >
        <div className="hidden md:flex items-center gap-2.5 px-5 py-4 border-b border-ivory-200">
          <div className="w-7 h-7 rounded bg-charcoal-900 text-ivory-50 flex items-center justify-center font-mono text-xs font-bold">
            LC
          </div>
          <div>
            <div className="text-sm font-semibold tracking-tight leading-none">LedgerCore</div>
            <div className="text-[11px] text-slate-500 mt-1">Treasury &amp; Recon Console</div>
          </div>
        </div>

        <nav aria-label="Primary navigation" className="p-3 space-y-1">
          {NAV_ITEMS.map(({ id, label, icon: Icon }) => {
            const active = activeTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => selectTab(id)}
                aria-current={active ? 'page' : undefined}
                className={`w-full flex items-center gap-2.5 px-3 py-2 text-xs font-medium rounded-md transition-colors focus:outline-none focus:ring-2 focus:ring-slate-400 ${
                  active
                    ? 'bg-charcoal-900 text-ivory-50'
                    : 'text-slate-700 hover:bg-ivory-100 hover:text-charcoal-900'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{label}</span>
              </button>
            );
          })}
        </nav>

        <div className="hidden md:block px-5 py-4 mt-6 border-t border-ivory-100 text-[11px] text-slate-500 space-y-1">
          <div className="font-medium text-charcoal-800">Environment: Simulation</div>
          <div>Double-entry invariant active</div>
          <div className="font-mono">Base Currency: INR</div>
        </div>
      </aside>

      {/* Main Content */}
      <main className="flex-1 min-w-0 p-4 sm:p-6 lg:p-8 max-w-7xl">
        {activeTab === 'overview' && <OverviewPage onNavigate={selectTab} />}
        {activeTab === 'accounts' && <AccountsPage />}
        {activeTab === 'transactions' && <TransactionsPage />}
        {activeTab === 'ledger' && <LedgerExplorerPage />}
        {activeTab === 'reconciliation' && <ReconciliationPage />}
        {activeTab === 'audit' && <AuditHistoryPage />}
      </main>
    </div>
  );
}
