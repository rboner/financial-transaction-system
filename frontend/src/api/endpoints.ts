import { request } from './client'
import type {
  Account,
  AuditEntry,
  AccountLookup,
  AccountStatement,
  AccountStatus,
  AccountTransaction,
  Currency,
  Customer,
  LoginResponse,
  Me,
  Page,
  Period,
  PeriodicReport,
  ReconciliationReport,
  StatusStatistics,
  SummaryReport,
  Transaction,
  TransactionDetail,
  TransactionStatus,
  TransactionType,
} from './types'

export interface HistoryFilters {
  from?: string
  to?: string
  type?: TransactionType | ''
  status?: TransactionStatus | ''
  minAmount?: string
  maxAmount?: string
  page: number
  size: number
  sort: 'createdAt' | 'amount'
  direction: 'ASC' | 'DESC'
}

export interface CustomerInput {
  firstName: string
  lastName: string
  email: string
  phone?: string
}

export interface NewCustomerInput extends CustomerInput {
  username: string
  password: string
}

export interface ReportRange {
  accountId?: number
  from?: string
  to?: string
}

export const api = {
  login: (username: string, password: string) =>
    request<LoginResponse>('/auth/login', { method: 'POST', body: { username, password } }),
  me: () => request<Me>('/auth/me'),

  myProfile: () => request<Customer>('/customers/me'),
  customers: (query: { q?: string; page: number; size: number }) =>
    request<Page<Customer>>('/customers', { query }),
  customer: (id: number) => request<Customer>(`/customers/${id}`),
  createCustomer: (input: NewCustomerInput) =>
    request<Customer>('/customers', { method: 'POST', body: input }),
  updateCustomer: (id: number, input: CustomerInput) =>
    request<Customer>(`/customers/${id}`, { method: 'PUT', body: input }),

  accounts: (customerId: number) => request<Account[]>(`/customers/${customerId}/accounts`),
  account: (id: number) => request<Account>(`/accounts/${id}`),
  openAccount: (customerId: number, currency: Currency, name?: string) =>
    request<Account>(`/customers/${customerId}/accounts`, { method: 'POST', body: { currency, name } }),
  changeAccountStatus: (id: number, status: AccountStatus) =>
    request<Account>(`/accounts/${id}/status`, { method: 'PATCH', body: { status } }),
  lookupAccount: (accountNumber: string) =>
    request<AccountLookup>('/accounts/lookup', { query: { accountNumber } }),

  deposit: (key: string, body: { accountId: number; amount: string; description?: string }) =>
    request<Transaction>('/transactions/deposits', { method: 'POST', body, idempotencyKey: key }),
  withdraw: (key: string, body: { accountId: number; amount: string; description?: string }) =>
    request<Transaction>('/transactions/withdrawals', { method: 'POST', body, idempotencyKey: key }),
  transfer: (key: string, body: { fromAccountId: number; toAccountNumber: string; amount: string; description?: string }) =>
    request<Transaction>('/transactions/transfers', { method: 'POST', body, idempotencyKey: key }),

  accountHistory: (accountId: number, filters: HistoryFilters) =>
    request<Page<AccountTransaction>>(`/accounts/${accountId}/transactions`, { query: { ...filters } }),
  transactions: (filters: HistoryFilters & { accountId?: number }) =>
    request<Page<Transaction>>('/transactions', { query: { ...filters } }),
  transaction: (id: string) => request<TransactionDetail>(`/transactions/${id}`),

  summary: (range: ReportRange) => request<SummaryReport>('/reports/summary', { query: { ...range } }),
  periodic: (range: ReportRange & { period: Period }) =>
    request<PeriodicReport>('/reports/periodic', { query: { ...range } }),
  statusStatistics: (range: ReportRange) =>
    request<StatusStatistics>('/reports/status-statistics', { query: { ...range } }),
  statement: (accountId: number, range: { from?: string; to?: string; page: number; size: number }) =>
    request<AccountStatement>(`/reports/accounts/${accountId}/statement`, { query: { ...range } }),

  reconciliation: () => request<ReconciliationReport>('/admin/reconciliation'),
  auditLog: (query: { subjectType?: string; subjectId?: string; page: number; size: number }) =>
    request<Page<AuditEntry>>('/admin/audit-log', { query }),
}
