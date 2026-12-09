export type Role = 'ADMIN' | 'CUSTOMER'
export type Currency = 'TRY' | 'USD' | 'EUR'
export type AccountStatus = 'ACTIVE' | 'PASSIVE'
export type TransactionType = 'DEPOSIT' | 'WITHDRAWAL' | 'TRANSFER'
export type TransactionStatus = 'PENDING' | 'SUCCESS' | 'FAILED'
export type Period = 'DAILY' | 'WEEKLY' | 'MONTHLY'

/** Money travels as a decimal string ("1250.50") and is never parsed into a float for arithmetic. */
export type Money = string

export interface Me {
  id: number
  username: string
  role: Role
  customerId: number | null
}

export interface LoginResponse {
  accessToken: string
  expiresAt: string
  user: Me
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface Customer {
  id: number
  firstName: string
  lastName: string
  email: string
  phone: string | null
  createdAt: string
  updatedAt: string
}

export interface Account {
  id: number
  accountNumber: string
  customerId: number
  type: 'CUSTOMER' | 'SYSTEM'
  name: string
  currency: Currency
  balance: Money
  status: AccountStatus
  createdAt: string
  updatedAt: string
}

export interface AccountLookup {
  accountNumber: string
  ownerName: string
  currency: Currency
  active: boolean
}

export interface Transaction {
  id: string
  referenceNo: string
  type: TransactionType
  status: TransactionStatus
  amount: Money
  currency: Currency
  sourceAccountNumber: string
  targetAccountNumber: string
  description: string | null
  failureCode: string | null
  failureReason: string | null
  createdAt: string
  completedAt: string | null
}

export interface AccountTransaction {
  id: string
  referenceNo: string
  type: TransactionType
  status: TransactionStatus
  direction: 'IN' | 'OUT'
  amount: Money
  currency: Currency
  counterpartyAccountNumber: string | null
  description: string | null
  failureCode: string | null
  createdAt: string
  completedAt: string | null
}

export interface LedgerEntry {
  accountNumber: string
  direction: 'DEBIT' | 'CREDIT'
  amount: Money
  balanceAfter: Money | null
  createdAt: string
}

export interface TransactionDetail {
  transaction: Transaction
  entries: LedgerEntry[]
}

export interface Totals {
  currency: Currency
  totalInflow: Money
  totalOutflow: Money
  net: Money
  transferVolume: Money
  transactionCount: number
  successCount: number
  failedCount: number
  pendingCount: number
}

export interface SummaryReport {
  accountId: number | null
  from: string
  to: string
  totals: Totals[]
}

export interface PeriodicReport {
  accountId: number | null
  period: Period
  from: string
  to: string
  buckets: { periodStart: string; totals: Totals }[]
}

export interface StatementLine {
  createdAt: string
  referenceNo: string
  type: TransactionType
  direction: 'DEBIT' | 'CREDIT'
  amount: Money
  balanceAfter: Money
  counterpartyAccountNumber: string | null
  description: string | null
}

export interface AccountStatement {
  accountId: number
  accountNumber: string
  currency: Currency
  from: string
  to: string
  openingBalance: Money
  totalCredits: Money
  totalDebits: Money
  closingBalance: Money
  entryCount: number
  failedAttempts: number
  page: number
  size: number
  lines: StatementLine[]
}

export interface StatusStatistics {
  accountId: number | null
  from: string
  to: string
  total: number
  success: number
  failed: number
  pending: number
  successRate: string
  byType: { type: TransactionType; total: number; success: number; failed: number; pending: number; successRate: string }[]
  failureReasons: { code: string; count: number }[]
}

export interface ReconciliationReport {
  checkedAt: string
  consistent: boolean
  balanceMismatches: { accountId: number; accountNumber: string; storedBalance: Money; ledgerBalance: Money }[]
  unbalancedTransactions: { transactionId: string; referenceNo: string; entryCount: number; entrySum: Money }[]
  unexpectedPostings: { transactionId: string; referenceNo: string; status: TransactionStatus }[]
  currencyPositions: { currency: Currency; customerBalances: Money; cashAccountBalance: Money; ledgerSum: Money }[]
  stalePendingTransactions: number
}

export interface AuditEntry {
  id: number
  occurredAt: string
  actorUserId: number
  actorUsername: string
  action: 'CUSTOMER_REGISTERED' | 'CUSTOMER_PROFILE_UPDATED' | 'ACCOUNT_OPENED' | 'ACCOUNT_STATUS_CHANGED'
  subjectType: 'CUSTOMER' | 'ACCOUNT'
  subjectId: string
  details: string | null
  requestId: string | null
}
