import { currentLanguage } from '../i18n'
import type { Transaction } from './types'

const TOKEN_KEY = 'hesap-defteri.token'

export interface FieldError {
  field: string
  message: string
}

/** A problem+json response from the API, kept whole so screens can show the code, field errors or the recorded transaction. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: FieldError[]
  readonly transaction?: Transaction
  readonly requestId?: string

  constructor(status: number, body: Record<string, unknown>) {
    super(String(body.detail ?? `HTTP ${status}`))
    this.status = status
    this.code = String(body.code ?? 'UNKNOWN')
    this.fieldErrors = (body.errors as FieldError[] | undefined) ?? []
    this.transaction = body.transaction as Transaction | undefined
    this.requestId = body.requestId as string | undefined
  }
}

export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token: string) => sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
}

let onUnauthorized: () => void = () => {}

export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler
}

type Query = Record<string, string | number | undefined | null>

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH'
  body?: unknown
  query?: Query
  idempotencyKey?: string
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json', 'Accept-Language': currentLanguage() }
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (options.idempotencyKey) headers['Idempotency-Key'] = options.idempotencyKey

  const response = await fetch(withQuery(`/api/v1${path}`, options.query), {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })

  if (response.status === 401 && token) {
    tokenStore.clear()
    onUnauthorized()
  }
  const body = await readJson(response)
  if (!response.ok) {
    throw new ApiError(response.status, body ?? { detail: `HTTP ${response.status}` })
  }
  return body as T
}

async function readJson(response: Response): Promise<Record<string, unknown> | undefined> {
  const text = await response.text()
  if (!text) return undefined
  try {
    return JSON.parse(text)
  } catch {
    return { detail: text }
  }
}

function withQuery(path: string, query?: Query) {
  if (!query) return path
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value))
  }
  const search = params.toString()
  return search ? `${path}?${search}` : path
}
