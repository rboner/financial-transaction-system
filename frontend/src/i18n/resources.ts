import trCommon from './locales/tr/common.json'
import trErrors from './locales/tr/errors.json'
import trShell from './locales/tr/shell.json'
import trAccounts from './locales/tr/accounts.json'
import trTransactions from './locales/tr/transactions.json'
import trCustomers from './locales/tr/customers.json'
import trAudit from './locales/tr/audit.json'
import trReports from './locales/tr/reports.json'
import trReconciliation from './locales/tr/reconciliation.json'
import enCommon from './locales/en/common.json'
import enErrors from './locales/en/errors.json'
import enShell from './locales/en/shell.json'
import enAccounts from './locales/en/accounts.json'
import enTransactions from './locales/en/transactions.json'
import enCustomers from './locales/en/customers.json'
import enAudit from './locales/en/audit.json'
import enReports from './locales/en/reports.json'
import enReconciliation from './locales/en/reconciliation.json'
import esCommon from './locales/es/common.json'
import esErrors from './locales/es/errors.json'
import esShell from './locales/es/shell.json'
import esAccounts from './locales/es/accounts.json'
import esTransactions from './locales/es/transactions.json'
import esCustomers from './locales/es/customers.json'
import esAudit from './locales/es/audit.json'
import esReports from './locales/es/reports.json'
import esReconciliation from './locales/es/reconciliation.json'

const tr = { common: trCommon, errors: trErrors, shell: trShell, accounts: trAccounts, transactions: trTransactions, customers: trCustomers, audit: trAudit, reports: trReports, reconciliation: trReconciliation }
const en = { common: enCommon, errors: enErrors, shell: enShell, accounts: enAccounts, transactions: enTransactions, customers: enCustomers, audit: enAudit, reports: enReports, reconciliation: enReconciliation }
const es = { common: esCommon, errors: esErrors, shell: esShell, accounts: esAccounts, transactions: esTransactions, customers: esCustomers, audit: esAudit, reports: esReports, reconciliation: esReconciliation }

export type Resources = typeof tr

/** Every language has the same namespaces; the Turkish files are the source the others are checked against. */
export const resources = { tr, en, es } satisfies Record<string, Record<keyof Resources, object>>

export const NAMESPACES = Object.keys(tr) as (keyof Resources)[]
