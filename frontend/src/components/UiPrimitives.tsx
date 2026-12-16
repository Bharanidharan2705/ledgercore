import React from 'react';

const BADGE_VARIANTS: Record<string, string> = {
  COMPLETED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  ACTIVE: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  MATCHED: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  MANUALLY_RESOLVED: 'bg-teal-50 text-teal-800 border-teal-200',
  CREDIT: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  DEBIT: 'bg-slate-100 text-slate-800 border-slate-300',
  FROZEN: 'bg-amber-50 text-amber-900 border-amber-200',
  AMOUNT_DISCREPANCY: 'bg-amber-50 text-amber-900 border-amber-200',
  DUPLICATE_STATEMENT: 'bg-amber-50 text-amber-900 border-amber-200',
  REVERSED: 'bg-slate-100 text-slate-700 border-slate-300',
  PENDING: 'bg-slate-100 text-slate-700 border-slate-300',
  FAILED: 'bg-rose-50 text-rose-800 border-rose-200',
  CLOSED: 'bg-rose-50 text-rose-800 border-rose-200',
  UNMATCHED_EXTERNAL: 'bg-rose-50 text-rose-800 border-rose-200',
};

export function StatusBadge({ value }: { value: string }) {
  const cls = BADGE_VARIANTS[value] ?? 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span className={`inline-flex items-center px-2 py-0.5 text-[11px] font-medium tracking-wide border rounded ${cls}`}>
      {value.replace(/_/g, ' ')}
    </span>
  );
}

export function ErrorBanner({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div role="alert" className="flex items-center justify-between gap-4 border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-900 rounded-md">
      <span>{message}</span>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="px-3 py-1 text-xs font-medium bg-white border border-rose-300 rounded hover:bg-rose-100 focus:outline-none focus:ring-2 focus:ring-rose-500"
        >
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ title, description }: { title: string; description: string }) {
  return (
    <div className="border border-dashed border-ivory-200 bg-white rounded-md py-12 px-6 text-center">
      <p className="text-sm font-medium text-charcoal-900">{title}</p>
      <p className="mt-1 text-xs text-slate-500">{description}</p>
    </div>
  );
}

export function LoadingRows({ cols = 5 }: { cols?: number }) {
  return (
    <div className="bg-white border border-ivory-200 rounded-md p-4 space-y-3" aria-busy="true" aria-label="Loading data">
      {[0, 1, 2, 3].map((row) => (
        <div key={row} className="grid gap-4" style={{ gridTemplateColumns: `repeat(${cols}, minmax(0, 1fr))` }}>
          {Array.from({ length: cols }).map((_, idx) => (
            <div key={idx} className="h-4 bg-ivory-100 rounded animate-pulse" />
          ))}
        </div>
      ))}
    </div>
  );
}

export function Modal({
  open,
  title,
  onClose,
  children,
}: {
  open: boolean;
  title: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  if (!open) return null;
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-charcoal-900/40 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-title"
    >
      <div className="w-full max-w-lg bg-white border border-ivory-200 rounded-md shadow-lg">
        <div className="flex items-center justify-between px-5 py-3.5 border-b border-ivory-200">
          <h2 id="modal-title" className="text-sm font-semibold text-charcoal-900">
            {title}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close dialog"
            className="text-slate-500 hover:text-charcoal-900 text-sm px-2 py-0.5 rounded focus:outline-none focus:ring-2 focus:ring-slate-400"
          >
            ✕
          </button>
        </div>
        <div className="p-5">{children}</div>
      </div>
    </div>
  );
}
