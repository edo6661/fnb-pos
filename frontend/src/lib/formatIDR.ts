/**
 * formats whole-integer idr amounts with indonesian thousands separator (e.g. "Rp 25.000" or "-Rp 50.000").
 */
export function formatIDR(amount: number | null | undefined): string {
  const safe = typeof amount === 'number' && Number.isFinite(amount) ? Math.round(amount) : 0
  const absFormatted = new Intl.NumberFormat('id-ID', {
    maximumFractionDigits: 0,
  }).format(Math.abs(safe))

  return safe < 0 ? `-Rp ${absFormatted}` : `Rp ${absFormatted}`
}
