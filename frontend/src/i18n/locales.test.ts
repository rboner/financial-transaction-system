import { describe, expect, it } from 'vitest'
import { LANGUAGES } from './languages'
import { resources } from './resources'

type Tree = { [key: string]: string | Tree }

const PLURAL_SUFFIX = /_(zero|one|two|few|many|other)$/

function leaves(tree: Tree, prefix = ''): Map<string, string> {
  const result = new Map<string, string>()
  for (const [key, value] of Object.entries(tree)) {
    const path = prefix ? `${prefix}.${key}` : key
    if (typeof value === 'string') result.set(path, value)
    else for (const [leaf, text] of leaves(value, path)) result.set(leaf, text)
  }
  return result
}

const placeholders = (text: string) => [...text.matchAll(/{{\s*(\w+)/g)].map((match) => match[1]).sort()

describe.each(Object.keys(resources.tr) as (keyof typeof resources.tr)[])('namespace %s', (namespace) => {
  const source = leaves(resources.tr[namespace] as Tree)
  const sourceKeys = new Set([...source.keys()].map((key) => key.replace(PLURAL_SUFFIX, '')))

  it.each(LANGUAGES.filter((language) => language !== 'tr'))('has every Turkish key in %s, and no others', (language) => {
    const translated = leaves(resources[language][namespace] as Tree)
    const translatedKeys = new Set([...translated.keys()].map((key) => key.replace(PLURAL_SUFFIX, '')))
    expect([...translatedKeys].sort()).toEqual([...sourceKeys].sort())
  })

  it.each(LANGUAGES)('gives every plural key the forms %s needs', (language) => {
    const keys = [...leaves(resources[language][namespace] as Tree).keys()]
    const categories = new Intl.PluralRules(language).resolvedOptions().pluralCategories
    for (const base of new Set(keys.filter((key) => PLURAL_SUFFIX.test(key)).map((key) => key.replace(PLURAL_SUFFIX, '')))) {
      for (const category of categories) {
        expect(keys, `${language} ${namespace}:${base}`).toContain(`${base}_${category}`)
      }
    }
  })

  it.each(LANGUAGES)('keeps the interpolation variables of the Turkish text in %s', (language) => {
    const translated = leaves(resources[language][namespace] as Tree)
    for (const [key, text] of translated) {
      const sourceText = source.get(key) ?? source.get(key.replace(PLURAL_SUFFIX, '_other'))
      if (sourceText === undefined) continue
      expect(placeholders(text), `${language} ${namespace}:${key}`).toEqual(placeholders(sourceText))
    }
  })
})
