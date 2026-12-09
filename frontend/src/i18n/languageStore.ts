import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { detectLanguage, isLanguage, type Language } from './languages'

interface LanguageState {
  language: Language
  setLanguage: (language: Language) => void
}

const browserLanguages = () => (typeof navigator === 'undefined' ? [] : navigator.languages ?? [navigator.language])

export const useLanguageStore = create<LanguageState>()(
  persist(
    (set) => ({
      language: detectLanguage(browserLanguages()),
      setLanguage: (language) => set({ language }),
    }),
    {
      name: 'hesap-defteri.language',
      merge: (persisted, current) => {
        const language = (persisted as Partial<LanguageState> | undefined)?.language
        return isLanguage(language) ? { ...current, language } : current
      },
    },
  ),
)
