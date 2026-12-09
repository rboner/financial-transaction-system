import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import { DEFAULT_LANGUAGE, INTL_LOCALE, isLanguage, LANGUAGES, type Language } from './languages'
import { useLanguageStore } from './languageStore'
import { NAMESPACES, resources } from './resources'

function applyLanguage(language: Language) {
  if (i18n.language !== language) void i18n.changeLanguage(language)
  if (typeof document !== 'undefined') document.documentElement.lang = language
}

// Resources are bundled, so init finishes synchronously and the first render already has translations.
void i18n.use(initReactI18next).init({
  resources,
  lng: useLanguageStore.getState().language,
  fallbackLng: DEFAULT_LANGUAGE,
  supportedLngs: LANGUAGES,
  ns: NAMESPACES,
  defaultNS: 'common',
  interpolation: { escapeValue: false },
  initAsync: false,
})
applyLanguage(useLanguageStore.getState().language)
useLanguageStore.subscribe((state) => applyLanguage(state.language))

export function currentLanguage(): Language {
  return isLanguage(i18n.language) ? i18n.language : DEFAULT_LANGUAGE
}

/** The Intl locale for the active language, read at call time so formatting follows a language switch. */
export function currentLocale(): string {
  return INTL_LOCALE[currentLanguage()]
}

export { i18n }
