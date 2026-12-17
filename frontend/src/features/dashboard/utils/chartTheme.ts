export interface ChartThemeTokens {
  ink: string
  inkMuted: string
  inkSubtle: string
  surface: string
  surfaceMuted: string
  border: string
  primary: string
  accent: string
  success: string
  warning: string
  danger: string
  fontSans: string
  fontMono: string
}

function readCssVar(styles: CSSStyleDeclaration, name: string, fallback: string): string {
  const value = styles.getPropertyValue(name).trim()
  return value || fallback
}

/**
 * reads semantic design tokens from :root / .dark so echarts stays synced with light/dark polarity.
 */
export function readChartThemeTokens(): ChartThemeTokens {
  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return {
      ink: '#141413',
      inkMuted: '#52545b',
      inkSubtle: '#6f727a',
      surface: '#ffffff',
      surfaceMuted: '#efeff1',
      border: '#e1e2e6',
      primary: '#141413',
      accent: '#c93b2b',
      success: '#157f4a',
      warning: '#a8580c',
      danger: '#b92d25',
      fontSans: 'Plus Jakarta Sans, system-ui, sans-serif',
      fontMono: 'JetBrains Mono, ui-monospace, monospace',
    }
  }

  const styles = getComputedStyle(document.documentElement)
  return {
    ink: readCssVar(styles, '--pos-ink', '#141413'),
    inkMuted: readCssVar(styles, '--pos-ink-muted', '#52545b'),
    inkSubtle: readCssVar(styles, '--pos-ink-subtle', '#6f727a'),
    surface: readCssVar(styles, '--pos-surface', '#ffffff'),
    surfaceMuted: readCssVar(styles, '--pos-surface-muted', '#efeff1'),
    border: readCssVar(styles, '--pos-border', '#e1e2e6'),
    primary: readCssVar(styles, '--pos-primary', '#141413'),
    accent: readCssVar(styles, '--pos-accent', '#c93b2b'),
    success: readCssVar(styles, '--pos-success-ink', '#157f4a'),
    warning: readCssVar(styles, '--pos-warning-ink', '#a8580c'),
    danger: readCssVar(styles, '--pos-danger-ink', '#b92d25'),
    fontSans: 'Plus Jakarta Sans, system-ui, sans-serif',
    fontMono: 'JetBrains Mono, ui-monospace, monospace',
  }
}

export function formatCompactIDR(value: number): string {
  const abs = Math.abs(value)
  if (abs >= 1_000_000_000) {
    return `${(value / 1_000_000_000).toFixed(1).replace(/\.0$/, '')}B`
  }
  if (abs >= 1_000_000) {
    return `${(value / 1_000_000).toFixed(1).replace(/\.0$/, '')}M`
  }
  if (abs >= 1_000) {
    return `${Math.round(value / 1_000)}K`
  }
  return String(Math.round(value))
}
