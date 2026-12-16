export type AccountType = 'CUSTOMER' | 'BUSINESS' | 'SYSTEM_CLEARING' | 'SYSTEM_FEE';
export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';
export type TransactionType = 'DEPOSIT' | 'WITHDRAWAL' | 'TRANSFER' | 'REVERSAL' | 'REFUND';
export type TransactionStatus = 'PENDING' | 'COMPLETED' | 'FAILED' | 'REVERSED';
export type EntryType = 'DEBIT' | 'CREDIT';
export type MatchStatus =
  | 'MATCHED'
  | 'UNMATCHED_EXTERNAL'
  | 'AMOUNT_DISCREPANCY'
  | 'DUPLICATE_STATEMENT'
  | 'MANUALLY_RESOLVED';

export interface PageResult<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface Account {
  id: string;
  accountNumber: string;
  holderName: string;
  email: string | null;
  accountType: AccountType;
  currency: string;
  balance: number;
  status: AccountStatus;
  createdAt: string;
  updatedAt: string;
}

export interface LedgerEntry {
  id: string;
  transactionId: string;
  transactionReference: string;
  transactionType: string;
  accountId: string;
  accountNumber: string;
  accountHolderName: string;
  entryType: EntryType;
  amount: number;
  balanceAfter: number;
  createdAt: string;
}

export interface Transaction {
  id: string;
  reference: string;
  idempotencyKey: string;
  type: TransactionType;
  status: TransactionStatus;
  amount: number;
  currency: string;
  sourceAccountId: string | null;
  sourceAccountNumber: string | null;
  sourceHolderName: string | null;
  destinationAccountId: string | null;
  destinationAccountNumber: string | null;
  destinationHolderName: string | null;
  relatedTransactionId: string | null;
  description: string | null;
  failureReason: string | null;
  createdAt: string;
  completedAt: string | null;
  ledgerEntries: LedgerEntry[];
}

export interface TrialBalance {
  totalDebits: number;
  totalCredits: number;
  balanced: boolean;
}

export interface TypeBreakdown {
  type: string;
  count: number;
  volume: number;
}

export interface DashboardSummary {
  activeAccounts: number;
  frozenAccounts: number;
  totalCustomerLiquidity: number;
  completedTransactions: number;
  failedTransactions: number;
  reversedTransactions: number;
  completedVolume: number;
  totalLedgerDebits: number;
  totalLedgerCredits: number;
  ledgerBalanced: boolean;
  openReconciliationExceptions: number;
  volumeByType: TypeBreakdown[];
  recentTransactions: Transaction[];
}

export interface ReconciliationBatch {
  id: string;
  batchName: string;
  fileName: string;
  uploadedBy: string;
  totalRecords: number;
  matchedCount: number;
  unmatchedCount: number;
  discrepancyCount: number;
  duplicateCount: number;
  status: string;
  createdAt: string;
}

export interface ReconciliationRecord {
  id: string;
  batchId: string;
  externalReference: string;
  transactionReference: string | null;
  statementDate: string;
  statementAmount: number;
  internalAmount: number | null;
  entryDirection: string;
  matchStatus: MatchStatus;
  matchedTransactionId: string | null;
  resolutionNote: string | null;
  resolvedAt: string | null;
}

export interface AuditLog {
  id: string;
  actor: string;
  action: string;
  entityType: string;
  entityId: string;
  previousState: string | null;
  newState: string | null;
  details: string | null;
  createdAt: string;
}
