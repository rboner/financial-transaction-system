type Scale = Record<50 | 100 | 200 | 300 | 400 | 500 | 600 | 700 | 800 | 900, string>

/** Raw hue scales. Fixed in both modes: read colors through the palette, not from here. */
export const COLORS = {
  pine: {
    50: '#EAF4F1', 100: '#CFE5DF', 200: '#A3CCC1', 300: '#73AE9F', 400: '#4A8F7E',
    500: '#2E7464', 600: '#205E51', 700: '#184B41', 800: '#123B36', 900: '#0B2824',
  },
  green: {
    50: '#EAF6EF', 100: '#D2ECDC', 200: '#A6D8BA', 300: '#74C095', 400: '#45A572',
    500: '#2A8A57', 600: '#1D7549', 700: '#165E3A', 800: '#11482D', 900: '#0B3320',
  },
  red: {
    50: '#FCEEEC', 100: '#F8DAD6', 200: '#F0B3AA', 300: '#E5877A', 400: '#D65F4F',
    500: '#C24434', 600: '#A8342A', 700: '#8A2A22', 800: '#6B211B', 900: '#4D1813',
  },
  orange: {
    50: '#FEF4E6', 100: '#FBE5C2', 200: '#F6CB86', 300: '#EFAE4E', 400: '#E39325',
    500: '#C77A0E', 600: '#A3620A', 700: '#804C08', 800: '#5F3906', 900: '#3F2604',
  },
  blue: {
    50: '#EBF2FB', 100: '#D3E2F6', 200: '#A8C6EC', 300: '#79A6DF', 400: '#4E87D0',
    500: '#336CB8', 600: '#275799', 700: '#1F457A', 800: '#18355D', 900: '#102440',
  },
  gray: {
    50: '#F6F8F6', 100: '#EEF1EE', 200: '#DDE3DF', 300: '#C6CEC9', 400: '#9BA6A1',
    500: '#75817C', 600: '#5B6864', 700: '#434E4A', 800: '#2C3533', 900: '#17211F',
  },
  brass: {
    50: '#FBF6EA', 100: '#F4EAD2', 200: '#EAD6A6', 300: '#DDBE77', 400: '#C9A24C',
    500: '#AE8835', 600: '#8C6C27', 700: '#6B521D', 800: '#4C3A15', 900: '#2F240D',
  },
} as const satisfies Record<string, Scale>

export type HueName = keyof typeof COLORS

export const SURFACES = {
  light: { default: COLORS.gray[100], paper: '#FFFFFF', highlighted1: COLORS.gray[50] },
  dark: { default: '#101614', paper: '#18211F', highlighted1: '#212B29' },
} as const
