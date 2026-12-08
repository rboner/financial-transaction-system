import { create } from 'zustand'
import { persist } from 'zustand/middleware'

export type ColorModePreference = 'light' | 'dark' | 'system'

interface ColorModeState {
  preference: ColorModePreference
  setPreference: (preference: ColorModePreference) => void
}

export const useColorModeStore = create<ColorModeState>()(
  persist(
    (set) => ({
      preference: 'system',
      setPreference: (preference) => set({ preference }),
    }),
    { name: 'hesap-defteri.color-mode' },
  ),
)
