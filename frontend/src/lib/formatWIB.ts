import { getCurrentLocale, type SupportedLocale } from '@/i18n'

const WIB_TIMEZONE = 'Asia/Jakarta'

export type WibFormatStyle = 'datetime' | 'date' | 'time' | 'shortDateTime'

export function formatWIB(
  input: Date | string | number | null | undefined,
  style: WibFormatStyle = 'datetime',
  locale: SupportedLocale = getCurrentLocale(),
): string {
  if (input === null || input === undefined || input === '') return '—'
  const date = input instanceof Date ? input : new Date(input)
  if (Number.isNaN(date.getTime())) return '—'

  const intlLocale = locale === 'en' ? 'en-GB' : 'id-ID'

  const optionsMap: Record<WibFormatStyle, Intl.DateTimeFormatOptions> = {
    datetime: {
      timeZone: WIB_TIMEZONE,
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    },
    shortDateTime: {
      timeZone: WIB_TIMEZONE,
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    },
    date: {
      timeZone: WIB_TIMEZONE,
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    },
    time: {
      timeZone: WIB_TIMEZONE,
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    },
  }

  const formatted = new Intl.DateTimeFormat(intlLocale, optionsMap[style]).format(date)
  return style === 'date' ? formatted : `${formatted} WIB`
}

/**
 * returns YYYY-MM-DD anchored to Asia/Jakarta (WIB) instead of UTC.
 */
export function todayWIBDateString(date: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: WIB_TIMEZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(date)
}
