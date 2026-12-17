/**
 * safely pretty-prints a raw json string for audit/webhook inspection drawers.
 */
export function formatJsonPretty(raw: string | null | undefined): string {
  if (!raw || !raw.trim()) return '—'
  try {
    const parsed: unknown = JSON.parse(raw)
    return JSON.stringify(parsed, null, 2)
  } catch {
    return raw
  }
}
