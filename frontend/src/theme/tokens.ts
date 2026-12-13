import { MIZAN } from './constants'

export type Mode = 'light' | 'dark'
export type Strength = 'subtle' | 'solid' | 'strong'

export const TAG_HUES = ['pine', 'green', 'red', 'orange', 'blue', 'gray'] as const
export type TagHue = (typeof TAG_HUES)[number]

function hueTokens(mode: Mode): Record<TagHue, Record<Strength, string>> {
  const m = MIZAN[mode]
  return {
    pine: { subtle: m.primarySubtle, solid: m.primary, strong: m.primarySubtleText },
    green: { subtle: m.successTint, solid: m.success, strong: m.successChipText },
    red: { subtle: m.dangerTint, solid: m.danger, strong: m.dangerChipText },
    orange: { subtle: m.warningTint, solid: m.warning, strong: m.warningChipText },
    blue: { subtle: m.infoTint, solid: m.info, strong: m.infoChipText },
    gray: { subtle: m.surfaceSunken, solid: m.textTertiary, strong: m.neutralChipText },
  }
}

/**
 * Role layer: (mode, hue, strength) → Mizan color. Semantic slots and badges derive from this table, so a hue
 * changes in one place. `subtle` is the tint, `solid` the status color (also its readable text color on every
 * surface), `strong` the chip label that reads on the tint.
 */
export const HUE_TOKENS: Record<Mode, Record<TagHue, Record<Strength, string>>> = {
  light: hueTokens('light'),
  dark: hueTokens('dark'),
}

/** A filled badge: the hue's tint plus its chip label. */
export interface TagColor {
  background: string
  foreground: string
}

export function buildTagColors(mode: Mode): Record<TagHue, TagColor> {
  return Object.fromEntries(
    TAG_HUES.map((hue) => [hue, { background: HUE_TOKENS[mode][hue].subtle, foreground: HUE_TOKENS[mode][hue].strong }]),
  ) as Record<TagHue, TagColor>
}
