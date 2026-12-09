import { ToggleButton, ToggleButtonGroup, Tooltip } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { LANGUAGES, type Language } from '../i18n/languages'
import { useLanguageStore } from '../i18n/languageStore'

/** Each language is named in itself, so a person can find theirs whatever language the page is in. */
const LANGUAGE_NAMES: Record<Language, string> = { tr: 'Türkçe', en: 'English', es: 'Español' }

export function LanguageSwitcher({ fullWidth = false }: { fullWidth?: boolean }) {
  const { t } = useTranslation()
  const { language, setLanguage } = useLanguageStore()
  return (
    <ToggleButtonGroup
      exclusive
      fullWidth={fullWidth}
      size="small"
      value={language}
      aria-label={t('language.label')}
      onChange={(_, value: Language | null) => value && setLanguage(value)}
    >
      {LANGUAGES.map((option) => (
        <Tooltip key={option} title={LANGUAGE_NAMES[option]}>
          <ToggleButton value={option} lang={option} aria-label={LANGUAGE_NAMES[option]} sx={{ fontWeight: 'medium' }}>
            {option.toUpperCase()}
          </ToggleButton>
        </Tooltip>
      ))}
    </ToggleButtonGroup>
  )
}
