import { ApiError } from '../api/client'

const messages: Record<string, string> = {
  INVALID_CREDENTIALS: 'Kullanıcı adı veya şifre hatalı.',
  FORBIDDEN: 'Bu işlem için yetkiniz yok.',
  ACCOUNT_NOT_FOUND: 'Bu numarayla bir hesap bulunamadı.',
  CUSTOMER_NOT_FOUND: 'Müşteri bulunamadı.',
  EMAIL_ALREADY_EXISTS: 'Bu e-posta adresiyle kayıtlı bir müşteri var.',
  USERNAME_ALREADY_EXISTS: 'Bu kullanıcı adı alınmış.',
  INSUFFICIENT_FUNDS: 'Hesap bakiyesi bu tutar için yeterli değil.',
  ACCOUNT_INACTIVE: 'Hesaplardan biri pasif durumda.',
  CURRENCY_MISMATCH: 'Gönderen ve alıcı hesabın para birimi aynı olmalı.',
  SAME_ACCOUNT: 'Gönderen ve alıcı hesap aynı olamaz.',
  AMOUNT_LIMIT_EXCEEDED: 'Tutar tek işlem limitini aşıyor.',
  IDEMPOTENCY_KEY_REUSED: 'Bu işlem anahtarı farklı bir istek için kullanılmış. Formu yeniden açın.',
  TRANSACTION_IN_PROGRESS: 'Aynı işlem hâlâ sürüyor. Birkaç saniye sonra tekrar bakın.',
  LOCK_TIMEOUT: 'Hesap şu an başka bir işlemle meşgul. Yeniden deneyin.',
  CONCURRENT_MODIFICATION: 'Kayıt başka biri tarafından değiştirildi. Sayfayı yenileyin.',
  VALIDATION_FAILED: 'Bazı alanlar geçersiz.',
  TOO_MANY_REQUESTS: 'Çok fazla deneme yapıldı. Bir dakika bekleyip tekrar deneyin.',
}

export function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    return messages[error.code] ?? error.message
  }
  if (error instanceof TypeError) {
    return 'Sunucuya ulaşılamadı. Bağlantınızı kontrol edin.'
  }
  return 'Beklenmeyen bir hata oluştu.'
}

export function fieldErrorsOf(error: unknown): Record<string, string> {
  if (!(error instanceof ApiError)) return {}
  return Object.fromEntries(error.fieldErrors.map((e) => [e.field, e.message]))
}
