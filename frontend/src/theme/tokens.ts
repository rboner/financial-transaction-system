import { COLORS, SURFACES, type HueName } from './constants'
import { firstStepClearingAA, readableOn } from './contrast'

export type Mode = 'light' | 'dark'
export type Strength = 'subtle' | 'solid' | 'strong'

export const TAG_HUES = ['pine', 'green', 'red', 'orange', 'blue', 'gray'] as const
export type TagHue = (typeof TAG_HUES)[number]

/**
 * Role layer: (mode, hue, strength) → scale step. Semantic slots and badges derive from this table, so
 * a hue changes in one place. In dark mode the strengths invert: `subtle` is deep and `strong` is pale.
 */
export const HUE_TOKENS: Record<Mode, Record<TagHue, Record<Strength, string>>> = {
  light: {
    pine: { subtle: COLORS.pine[100], solid: COLORS.pine[700], strong: COLORS.pine[900] },
    green: { subtle: COLORS.green[100], solid: COLORS.green[600], strong: COLORS.green[900] },
    red: { subtle: COLORS.red[100], solid: COLORS.red[600], strong: COLORS.red[900] },
    orange: { subtle: COLORS.orange[100], solid: COLORS.orange[500], strong: COLORS.orange[800] },
    blue: { subtle: COLORS.blue[100], solid: COLORS.blue[600], strong: COLORS.blue[900] },
    gray: { subtle: COLORS.gray[200], solid: COLORS.gray[500], strong: COLORS.gray[700] },
  },
  dark: {
    pine: { subtle: COLORS.pine[900], solid: COLORS.pine[300], strong: COLORS.pine[100] },
    green: { subtle: COLORS.green[900], solid: COLORS.green[400], strong: COLORS.green[200] },
    red: { subtle: COLORS.red[900], solid: COLORS.red[400], strong: COLORS.red[200] },
    orange: { subtle: COLORS.orange[800], solid: COLORS.orange[400], strong: COLORS.orange[100] },
    blue: { subtle: COLORS.blue[900], solid: COLORS.blue[400], strong: COLORS.blue[200] },
    gray: { subtle: COLORS.gray[700], solid: COLORS.gray[400], strong: COLORS.gray[200] },
  },
}

/** A filled badge: the hue's subtle fill plus whichever label reads on it. */
export interface TagColor {
  background: string
  foreground: string
}

export function buildTagColors(mode: Mode): Record<TagHue, TagColor> {
  return Object.fromEntries(
    TAG_HUES.map((hue) => {
      const background = HUE_TOKENS[mode][hue].subtle
      return [hue, { background, foreground: readableOn(background) }]
    }),
  ) as Record<TagHue, TagColor>
}

const TEXT_STEPS: Record<Mode, readonly number[]> = { light: [600, 700, 800, 900], dark: [300, 200, 100] }

/**
 * Colored text on a surface (an amount, a link, an error label). A fill step is sized for a label ON it,
 * not for text MADE of it, so text gets its own step: the first one that clears AA on every surface of the mode.
 */
export function textColor(mode: Mode, hue: HueName): string {
  return firstStepClearingAA(COLORS[hue], TEXT_STEPS[mode], Object.values(SURFACES[mode]))
}
