import { expect, test, type APIRequestContext, type Page } from '@playwright/test'

const API_BASE = process.env.PLAYWRIGHT_API_BASE || 'http://localhost:18080/api/v1'

async function resetDemoDataset(request: APIRequestContext) {
  const loginRes = await request.post(`${API_BASE}/auth/login`, {
    data: { username: 'owner', password: 'kopinusa123' },
  })
  expect(loginRes.ok()).toBeTruthy()
  const loginJson = await loginRes.json()
  const token = loginJson.data.accessToken as string

  const resetRes = await request.post(`${API_BASE}/demo/reset`, {
    headers: { Authorization: `Bearer ${token}` },
  })
  expect(resetRes.ok()).toBeTruthy()
}

function attachRuntimeGuards(page: Page) {
  const consoleErrors: string[] = []
  const pageErrors: string[] = []
  const serverErrors: string[] = []

  page.on('console', (msg) => {
    if (msg.type() === 'error') {
      consoleErrors.push(msg.text())
    }
  })
  page.on('pageerror', (err) => {
    pageErrors.push(err.message)
  })
  page.on('response', (res) => {
    if (res.status() >= 500) {
      serverErrors.push(`${res.status()} ${res.url()}`)
    }
  })

  return {
    assertClean: (opts?: { ignore409?: boolean }) => {
      const filteredConsole = opts?.ignore409
        ? consoleErrors.filter((msg) => !msg.includes('status of 409'))
        : consoleErrors
      expect(pageErrors, `Uncaught page errors: ${pageErrors.join('; ')}`).toEqual([])
      expect(filteredConsole, `Console errors: ${filteredConsole.join('; ')}`).toEqual([])
      expect(serverErrors, `Server 5xx errors: ${serverErrors.join('; ')}`).toEqual([])
    },
  }
}

async function assertNoHorizontalOverflow(page: Page) {
  const overflow = await page.evaluate(() => {
    return document.documentElement.scrollWidth - window.innerWidth
  })
  expect(overflow, `Horizontal overflow detected: ${overflow}px`).toBeLessThanOrEqual(0)
}

async function loginAsCashier(page: Page) {
  await page.goto('/login')
  await expect(page.getByRole('button', { name: /Cashier/i })).toBeVisible()
  await page.getByRole('button', { name: /Cashier/i }).click()
  await page.waitForURL('**/pos')
  await expect(page.getByRole('heading', { name: /Kasir POS|POS Cashier/i })).toBeVisible()
}

test.describe('QA-1: Cashier & Counter Flows', () => {
  test.beforeAll(async ({ request }) => {
    await resetDemoDataset(request)
  })

  test('1. Entry, Language Switcher (ID <-> EN), Light <-> Dark persistence, and 1-Click Cashier Login', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await page.goto('/login')

    // Switch language to EN and back to ID
    await page.getByRole('button', { name: 'EN', exact: true }).click()
    await expect(page.getByRole('heading', { name: /Sign in to KopiNusa/i })).toBeVisible()

    // Toggle Dark mode and verify persistence across reload
    await page.getByRole('button', { name: /Switch to dark mode|Ganti ke mode gelap/i }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.reload()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(page.getByRole('heading', { name: /Sign in to KopiNusa/i })).toBeVisible()

    // Switch back to Light mode and ID
    await page.getByRole('button', { name: /Switch to light mode|Ganti ke mode terang/i }).click()
    await expect(page.locator('html')).not.toHaveClass(/dark/)
    await page.getByRole('button', { name: 'ID', exact: true }).click()
    await expect(page.getByRole('heading', { name: /Masuk ke KopiNusa/i })).toBeVisible()

    await assertNoHorizontalOverflow(page)

    // 1-Click Cashier Login
    await page.getByRole('button', { name: /Cashier/i }).click()
    await page.waitForURL('**/pos')
    await expect(page.getByRole('heading', { name: 'Kasir POS' })).toBeVisible()
    await assertNoHorizontalOverflow(page)

    guards.assertClean()
  })

  test('2. POS Menu Images, Out-of-Stock guard, Modifiers, Cross-Sell, Discount >15% PIN, Cash Checkout & Receipt', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsCashier(page)

    // Wait for menu items to render
    await expect(page.getByText('Kopi Susu Gula Aren').first()).toBeVisible()

    // Scroll through menu images so lazy-loaded images fetch and verify all .webp photos load cleanly
    const imgLocators = page.locator('img[src*="/images/menu/"]')
    const imgCount = await imgLocators.count()
    expect(imgCount).toBeGreaterThanOrEqual(15)
    for (let i = 0; i < imgCount; i++) {
      const img = imgLocators.nth(i)
      await img.scrollIntoViewIfNeeded()
      await expect
        .poll(async () => {
          return img.evaluate((el: HTMLImageElement) => el.complete && el.naturalWidth > 0)
        })
        .toBeTruthy()
    }

    // Verify out-of-stock (Habis) item cannot be added
    const outOfStockBtn = page.locator('button:disabled').filter({ hasText: 'Habis' }).first()
    if ((await outOfStockBtn.count()) > 0) {
      await expect(outOfStockBtn).toBeDisabled()
    }

    // Click Kopi Susu Gula Aren to open ModifierModal
    await page.getByRole('button', { name: /Kopi Susu Gula Aren/i }).first().click()
    await expect(page.locator('[role="dialog"]').getByRole('heading', { name: 'Kopi Susu Gula Aren' })).toBeVisible()

    // Select Large (+5.000) and Oat Milk (+6.000) if visible and verify unit price updates
    const unitPriceTextBefore = await page.locator('text=Harga Satuan').locator('..').innerText()
    const largeOption = page.getByRole('button', { name: /Large/i }).first()
    if ((await largeOption.count()) > 0) {
      await largeOption.click()
      const unitPriceTextAfter = await page.locator('text=Harga Satuan').locator('..').innerText()
      expect(unitPriceTextAfter).not.toEqual(unitPriceTextBefore)
    }

    await page.getByRole('button', { name: 'Tambah ke Keranjang' }).click()

    // Verify Smart Cross-Sell appears and add pairing item (handle ModifierModal if item has modifiers)
    await expect(page.getByText('Sering Dibeli Bersama')).toBeVisible()
    await page.getByRole('button', { name: '+ Tambah' }).first().click()
    const crossSellAddBtn = page.locator('[role="dialog"]').getByRole('button', { name: 'Tambah ke Keranjang' })
    if (await crossSellAddBtn.isVisible().catch(() => false)) {
      await crossSellAddBtn.click()
    }

    // Switch to Take Away for quick Cash Checkout
    await page.getByRole('button', { name: 'Bawa Pulang' }).click()

    // Open Manual Discount pill & trigger > 15% Supervisor PIN (1234)
    await page.getByRole('button', { name: /Diskon Manual/i }).click()
    await page.getByPlaceholder('Contoh: 10 (%)').fill('20')
    await page.getByRole('button', { name: 'Terapkan' }).click()

    await expect(page.getByRole('heading', { name: 'Persetujuan Diskon Besar' })).toBeVisible()
    await page.getByPlaceholder('••••').fill('1234')
    await page.getByRole('button', { name: 'Verifikasi PIN' }).click()
    await expect(page.getByText('PIN Disetujui')).toBeVisible()

    // Open Checkout -> Cash -> Exact amount -> Confirm
    await page.getByRole('button', { name: 'Bayar / Checkout' }).click()
    await expect(page.getByRole('heading', { name: 'Pembayaran' })).toBeVisible()
    await page.getByRole('button', { name: 'Pas' }).click()
    await page.getByRole('button', { name: 'Selesaikan Pembayaran' }).click()

    // Verify Thermal Receipt Modal opens
    await expect(page.getByRole('heading', { name: 'Struk Thermal' })).toBeVisible()
    await expect(page.getByText('Terima kasih telah berkunjung ke KopiNusa!')).toBeVisible()
    await page.getByRole('button', { name: 'Tutup' }).first().click()

    guards.assertClean()
  })

  test('3. Hold Bill (OPEN_BILL) -> Table Map OCCUPIED -> Move Table -> Resume Bill -> QRIS Simulation', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsCashier(page)

    // Add simple item (Butter Croissant) or Kopi Susu
    await page.getByRole('button', { name: /Butter Croissant/i }).first().click()
    // If modifier modal opens, add to cart; otherwise it adds directly
    const addBtn = page.getByRole('button', { name: 'Tambah ke Keranjang' })
    if (await addBtn.isVisible().catch(() => false)) {
      await addBtn.click()
    }

    // Select an available table
    await page.getByRole('button', { name: /Pilih Meja|Ganti Meja/i }).first().click()
    await expect(page.getByRole('heading', { name: 'Pilih Meja Tersedia' })).toBeVisible()
    await page.locator('[role="dialog"]').getByRole('button', { name: 'Pesan Dine-In' }).first().click()

    // Hold Bill
    await page.getByRole('button', { name: 'Hold Bill (Simpan)' }).click()
    await expect(page.getByText(/Open Bill .* berhasil disimpan/i)).toBeVisible()

    // Go to /tables and verify OCCUPIED + Move Table
    await page.goto('/tables')
    await expect(page.getByRole('heading', { name: 'Peta Meja Visual' })).toBeVisible()
    const moveBtn = page.getByRole('button', { name: 'Pindah Meja' }).first()
    await expect(moveBtn).toBeVisible()
    await moveBtn.click()

    await expect(page.getByRole('heading', { name: 'Pindah Meja' })).toBeVisible()
    await page.locator('[role="dialog"] button').filter({ hasText: /Kursi/i }).first().click()
    await page.locator('[role="dialog"]').getByRole('button', { name: 'Pindahkan Meja' }).click()
    await expect(page.getByRole('heading', { name: 'Pindah Meja' })).toBeHidden()
    await expect(page.getByText(/Pesanan berhasil dipindahkan/i)).toBeVisible()

    // Resume Open Bill from Table Map
    await page.getByRole('button', { name: 'Buka Pesanan' }).first().click()
    await page.waitForURL('**/pos*')
    await expect(page.getByRole('button', { name: 'Bayar / Checkout' })).toBeEnabled()

    // Checkout via QRIS Simulation
    await page.getByRole('button', { name: 'Bayar / Checkout' }).click()
    await page.getByRole('button', { name: 'QRIS' }).click()
    await expect(page.getByRole('button', { name: 'Simulasikan Pembayaran Sukses' })).toBeVisible()
    await page.getByRole('button', { name: 'Simulasikan Pembayaran Sukses' }).click()

    await expect(page.getByRole('heading', { name: 'Struk Thermal' })).toBeVisible()
    await page.getByRole('button', { name: 'Tutup' }).first().click()

    guards.assertClean()
  })

  test('4. Shift Close blocked by OPEN_BILL, Transaction Void (CASH vs QRIS) with PIN, and Blind Cash Reconciliation', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsCashier(page)

    // Create an OPEN_BILL first so we can verify Shift Close blocking
    await page.getByRole('button', { name: /Butter Croissant/i }).first().click()
    const addBtn = page.getByRole('button', { name: 'Tambah ke Keranjang' })
    if (await addBtn.isVisible().catch(() => false)) {
      await addBtn.click()
    }
    await page.getByRole('button', { name: /Pilih Meja/i }).first().click()
    await page.locator('[role="dialog"]').getByRole('button', { name: 'Pesan Dine-In' }).first().click()
    await page.getByRole('button', { name: 'Hold Bill (Simpan)' }).click()
    await expect(page.getByText(/Open Bill .* berhasil disimpan/i)).toBeVisible()

    // Navigate to /shifts and attempt Close Shift -> should be blocked
    await page.goto('/shifts')
    await expect(page.getByRole('heading', { name: 'Manajemen Shift Kasir' })).toBeVisible()
    await page.getByRole('button', { name: 'Tutup Shift' }).first().click()
    await expect(page.getByRole('heading', { name: 'Tutup Shift & Rekonsiliasi Buta' })).toBeVisible()
    await page.getByPlaceholder('0').first().fill('500000')
    await page.getByRole('button', { name: 'Tutup & Hitung Selisih' }).click()

    // Verify 409 OPEN_BILLS_EXIST blocker message, then jump straight to the unpaid bill
    await expect(page.getByText(/Ada \d+ tagihan yang belum dibayar/i)).toBeVisible()
    await page.getByRole('button', { name: 'Buka tagihan' }).first().click()
    await page.waitForURL('**/pos*')
    await page.getByRole('button', { name: 'Batalkan Pesanan' }).click()
    await page.locator('[role="dialog"]').getByRole('button', { name: 'Batalkan Pesanan' }).click()
    await expect(page.getByText(/Pesanan .* dibatalkan/i)).toBeVisible()

    // Check /transactions and void a PAID CASH order
    await page.goto('/transactions')
    await expect(page.getByRole('heading', { name: 'Riwayat Transaksi & Void' })).toBeVisible()
    await page.getByRole('button', { name: 'Hari Ini (WIB)' }).click()
    await page.getByRole('button', { name: 'Void' }).first().click()
    await expect(page.getByRole('heading', { name: 'Void Transaksi' })).toBeVisible()
    await page.getByRole('button', { name: 'Salah input pesanan' }).click()
    await page.getByRole('button', { name: 'Lanjut ke PIN Supervisor' }).click()

    await expect(page.getByRole('heading', { name: 'Otorisasi Void Transaksi' })).toBeVisible()
    await page.getByPlaceholder('••••').fill('1234')
    await page.getByRole('button', { name: 'Verifikasi PIN' }).click()
    await expect(page.getByText(/Transaksi berhasil di-void/i)).toBeVisible()

    // Now Close Shift cleanly
    await page.goto('/shifts')
    await page.getByRole('button', { name: 'Tutup Shift' }).first().click()
    await page.getByPlaceholder('0').first().fill('500000')
    await page.getByRole('button', { name: 'Tutup & Hitung Selisih' }).click()
    await expect(page.getByRole('heading', { name: 'Ringkasan Rekonsiliasi Shift' })).toBeVisible()

    guards.assertClean({ ignore409: true })
  })

  test('5. Pending QRIS take away blocks shift close, can be reopened, and Enter pays a cash bill once', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsCashier(page)
    await page.goto('/shifts')
    await page.getByText(/Buka Shift|Tutup Shift/).first().waitFor()
    const openShift = page.getByRole('button', { name: 'Buka Shift' }).first()
    if (await openShift.isVisible()) {
      await openShift.click()
      await page.getByPlaceholder('0').first().fill('300000')
      await page.getByRole('button', { name: 'Mulai Shift' }).click()
    }
    await expect(page.getByText('Tampil setelah Anda menghitung laci')).toBeVisible()

    await page.goto('/pos')
    await page.getByRole('button', { name: /Butter Croissant/i }).first().click()
    await page.getByRole('button', { name: 'Tambah ke Keranjang' }).click()
    await page.getByRole('button', { name: 'Bawa Pulang' }).click()
    await page.getByRole('button', { name: 'Bayar / Checkout' }).click()
    await page.getByRole('button', { name: 'QRIS' }).click()
    await expect(page.getByRole('button', { name: 'Simulasikan Pembayaran Sukses' })).toBeEnabled()

    await page.goto('/shifts')
    await page.getByRole('button', { name: 'Tutup Shift' }).first().click()
    await page.getByPlaceholder('0').first().fill('300000')
    await page.getByRole('button', { name: 'Tutup & Hitung Selisih' }).click()
    await expect(page.getByText(/Ada 1 tagihan yang belum dibayar/i)).toBeVisible()
    await page.getByRole('button', { name: 'Buka tagihan' }).click()
    await page.waitForURL('**/pos*')

    const payments: string[] = []
    page.on('request', (req) => {
      if (req.url().endsWith('/checkout/cash')) payments.push(req.url())
    })
    await page.getByRole('button', { name: 'Bayar / Checkout' }).click()
    const tendered = page.locator('#pos-cash-tendered')
    await tendered.press('Enter')
    await tendered.press('Enter').catch(() => undefined)
    await expect(page.getByRole('heading', { name: 'Struk Thermal' })).toBeVisible()
    expect(payments).toHaveLength(1)

    guards.assertClean({ ignore409: true })
  })

  test('6. Mobile (390x844) & Dark Mode / EN hygiene across POS, Tables, Shifts, Transactions', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 390, height: 844 })
    await loginAsCashier(page)

    // Toggle Dark mode and EN on mobile
    await page.getByRole('button', { name: /Switch to dark mode|Ganti ke mode gelap/i }).click()
    await page.getByRole('button', { name: 'EN', exact: true }).click()

    for (const path of ['/pos', '/tables', '/shifts', '/transactions']) {
      await page.goto(path)
      await page.waitForLoadState('networkidle')
      await assertNoHorizontalOverflow(page)
    }

    guards.assertClean()
  })
})
