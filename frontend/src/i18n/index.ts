import { createI18n } from 'vue-i18n'
import idCommon from './locales/id/common.json'
import enCommon from './locales/en/common.json'

export type SupportedLocale = 'id' | 'en'

const LOCALE_STORAGE_KEY = 'kopinusa:locale'

function resolveInitialLocale(): SupportedLocale {
  if (typeof window !== 'undefined') {
    const saved = localStorage.getItem(LOCALE_STORAGE_KEY)
    if (saved === 'id' || saved === 'en') {
      return saved
    }
  }
  return 'id'
}

export const i18n = createI18n({
  legacy: false,
  locale: resolveInitialLocale(),
  fallbackLocale: 'id',
  messages: {
    id: { ...idCommon },
    en: { ...enCommon },
  },
})

export function setLocale(locale: SupportedLocale): void {
  i18n.global.locale.value = locale
  if (typeof window !== 'undefined') {
    localStorage.setItem(LOCALE_STORAGE_KEY, locale)
    document.documentElement.lang = locale
  }
}

export function getCurrentLocale(): SupportedLocale {
  return i18n.global.locale.value === 'en' ? 'en' : 'id'
}
