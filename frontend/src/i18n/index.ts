import { createI18n } from 'vue-i18n'
import idCommon from './locales/id/common.json'
import idAuth from './locales/id/auth.json'
import idNav from './locales/id/nav.json'
import idMaster from './locales/id/master.json'
import idPos from './locales/id/pos.json'
import idTables from './locales/id/tables.json'
import idShifts from './locales/id/shifts.json'
import idTransactions from './locales/id/transactions.json'
import idInventory from './locales/id/inventory.json'
import idAudit from './locales/id/audit.json'
import idWebhooks from './locales/id/webhooks.json'
import idDashboard from './locales/id/dashboard.json'
import idAiCopilot from './locales/id/aiCopilot.json'
import idDemo from './locales/id/demo.json'
import idLanding from './locales/id/landing.json'
import enCommon from './locales/en/common.json'
import enAuth from './locales/en/auth.json'
import enNav from './locales/en/nav.json'
import enMaster from './locales/en/master.json'
import enPos from './locales/en/pos.json'
import enTables from './locales/en/tables.json'
import enShifts from './locales/en/shifts.json'
import enTransactions from './locales/en/transactions.json'
import enInventory from './locales/en/inventory.json'
import enAudit from './locales/en/audit.json'
import enWebhooks from './locales/en/webhooks.json'
import enDashboard from './locales/en/dashboard.json'
import enAiCopilot from './locales/en/aiCopilot.json'
import enDemo from './locales/en/demo.json'
import enLanding from './locales/en/landing.json'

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
    id: {
      ...idCommon,
      ...idAuth,
      ...idNav,
      ...idMaster,
      ...idPos,
      ...idTables,
      ...idShifts,
      ...idTransactions,
      ...idInventory,
      ...idAudit,
      ...idWebhooks,
      ...idDashboard,
      ...idAiCopilot,
      ...idDemo,
      ...idLanding,
    },
    en: {
      ...enCommon,
      ...enAuth,
      ...enNav,
      ...enMaster,
      ...enPos,
      ...enTables,
      ...enShifts,
      ...enTransactions,
      ...enInventory,
      ...enAudit,
      ...enWebhooks,
      ...enDashboard,
      ...enAiCopilot,
      ...enDemo,
      ...enLanding,
    },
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
