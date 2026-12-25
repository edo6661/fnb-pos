import { expect, test, type APIRequestContext, type Page } from '@playwright/test'
import fs from 'node:fs'
import path from 'node:path'

const API_BASE = process.env.PLAYWRIGHT_API_BASE || 'http://localhost:18080/api/v1'
const SCREENSHOT_DIR = path.resolve(process.cwd(), 'test-results', 'screenshots')

async function resetDemoDataset(request: APIRequestContext): Promise<string> {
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
  return token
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
    assertClean: (opts?: { ignoreStatuses?: number[] }) => {
      const ignored = opts?.ignoreStatuses ?? []
      const filteredConsole = consoleErrors.filter((msg) => {
        return !ignored.some((code) => msg.includes(`status of ${code}`))
      })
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

async function loginAsOwner(page: Page) {
  await page.goto('/login')
  await expect(page.getByRole('button', { name: /Owner/i })).toBeVisible()
  await page.getByRole('button', { name: /Owner/i }).click()
  await page.waitForURL('**/dashboard')
  await expect(page.getByRole('heading', { name: /Dashboard Profit & Margin|Profit & Margin Dashboard/i })).toBeVisible()
}

async function selectHeaderBranch(page: Page, branchValueOrLabel: string) {
  const select = page.locator('header select').first()
  await expect(select).toBeVisible()
  if (branchValueOrLabel === 'ALL') {
    await select.selectOption('ALL')
  } else {
    const options = await select.locator('option').all()
    for (const opt of options) {
      const text = (await opt.textContent()) ?? ''
      if (text.includes(branchValueOrLabel)) {
        const val = await opt.getAttribute('value')
        if (val) {
          await select.selectOption(val)
          return
        }
      }
    }
    throw new Error(`Branch option containing "${branchValueOrLabel}" not found`)
  }
}

test.describe('QA-2: Owner Back-Office, RBAC, AI Copilot & Screenshots', () => {
  test.beforeAll(async ({ request }) => {
    fs.mkdirSync(SCREENSHOT_DIR, { recursive: true })
    await resetDemoDataset(request)
  })

  test('1. RBAC Negative Checks (Cashier blocked on Owner UI & API 403) + Owner ALL-branch guardrails', async ({
    page,
    request,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })

    // Verify Cashier API calls return 403
    const cashierLoginRes = await request.post(`${API_BASE}/auth/login`, {
      data: { username: 'cashier_bsd', password: 'kopinusa123' },
    })
    expect(cashierLoginRes.ok()).toBeTruthy()
    const cashierToken = (await cashierLoginRes.json()).data.accessToken as string

    const forbiddenGetPaths = [
      '/dashboard/summary?days=30',
      '/inventory/stocks',
      '/audit-logs',
      '/webhook-logs',
    ]
    for (const apiPath of forbiddenGetPaths) {
      const res = await request.get(`${API_BASE}${apiPath}`, {
        headers: { Authorization: `Bearer ${cashierToken}` },
      })
      expect(res.status(), `Expected 403 for Cashier GET ${apiPath}`).toBe(403)
    }

    const aiRes = await request.post(`${API_BASE}/ai/copilot/chat`, {
      headers: { Authorization: `Bearer ${cashierToken}` },
      data: { prompt: 'Ringkasan omzet', language: 'id' },
    })
    expect(aiRes.status(), 'Expected 403 for Cashier POST /ai/copilot/chat').toBe(403)

    // Verify Cashier UI routes redirect away from Owner-only pages
    await page.goto('/login')
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '01-login-showcase.png') })

    await page.getByRole('button', { name: /Cashier/i }).click()
    await page.waitForURL('**/pos')

    for (const ownerRoute of [
      '/dashboard',
      '/inventory',
      '/master/menus',
      '/master/tables',
      '/audit-logs',
      '/webhooks',
      '/ai-copilot',
    ]) {
      await page.goto(ownerRoute)
      await page.waitForURL('**/pos')
      await expect(page).toHaveURL(/\/pos$/)
    }

    // the tour's owner steps log the cashier out and continue as owner on the right page
    const webhookStep = page.locator('li').filter({ hasText: 'Inspeksi Log Webhook' })
    if (!(await webhookStep.isVisible())) await page.getByRole('button', { name: /Coba dalam 2 Menit/ }).first().click()
    await webhookStep.getByRole('button').last().click()
    await page.waitForURL('**/login?redirect=/webhooks')
    await page.getByRole('button', { name: /Owner/i }).click()
    await page.waitForURL('**/webhooks')

    // Logout and login as Owner to verify ALL-branch monitoring vs operational branch guards
    await page.getByRole('button', { name: /Keluar|Sign Out/i }).click()
    await page.waitForURL('**/login')
    await loginAsOwner(page)

    await selectHeaderBranch(page, 'ALL')

    // Monitoring pages work in ALL-branch mode
    for (const monitorRoute of ['/dashboard', '/transactions', '/audit-logs', '/webhooks', '/ai-copilot']) {
      await page.goto(monitorRoute)
      await expect(page).toHaveURL(new RegExp(`${monitorRoute.replace('/', '\\/')}$`))
      await assertNoHorizontalOverflow(page)
    }

    // Operational pages prompt branch selection in ALL-branch mode
    await page.goto('/pos')
    await expect(page.getByText(/Pilih cabang|Select a branch/i).first()).toBeVisible()

    await page.goto('/shifts')
    await expect(page.getByText(/Pilih cabang|Select a branch/i).first()).toBeVisible()

    await page.goto('/inventory')
    await expect(page.getByText(/Pilih cabang|Select a branch/i).first()).toBeVisible()

    guards.assertClean({ ignoreStatuses: [401, 422] })
  })

  test('2. Inventory Restock (STOCK_IN), Stock Opname (OPNAME_ADJUSTMENT), Audit Diff & Webhook Inspector', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsOwner(page)
    await selectHeaderBranch(page, 'Cabang BSD')

    // Navigate to Inventory
    await page.goto('/inventory')
    await expect(page.getByRole('heading', { name: /Inventori & Mutasi Stok|Inventory & Stock Mutations/i })).toBeVisible()
    await expect(page.getByText('Kopi Susu Gula Aren').first()).toBeVisible()

    // 1. Restock (+10 preset)
    await page.getByRole('button', { name: /Catat Restock|Record Restock/i }).click()
    const restockDialog = page.getByRole('dialog')
    await expect(restockDialog).toBeVisible()
    await restockDialog.getByRole('button', { name: '+10' }).click()
    await restockDialog.getByRole('button', { name: /Simpan Restock|Save Restock/i }).click()
    await expect(restockDialog).toBeHidden()
    await expect(page.getByText(/berhasil ditambah|restocked/i).first()).toBeVisible()

    // Verify STOCK_IN in Mutation Ledger tab
    await page.getByRole('tab', { name: /Buku Besar Mutasi|Mutation Ledger/i }).click()
    await expect(page.getByText(/Restock Masuk|STOCK_IN/i).first()).toBeVisible()

    // 2. Stock Opname (-1 variance)
    await page.getByRole('tab', { name: /Stok Opname|Stock Opname/i }).click()
    const firstPhysicalInput = page.locator('table tbody tr').first().locator('input[type="number"]')
    await expect(firstPhysicalInput).toBeVisible()
    const currentVal = Number(await firstPhysicalInput.inputValue())
    await firstPhysicalInput.fill(String(Math.max(0, currentVal - 1)))
    await page.getByRole('button', { name: /Simpan Stok Opname|Submit Stock Opname/i }).click()

    const confirmDialog = page.getByRole('dialog')
    await expect(confirmDialog).toBeVisible()
    await confirmDialog.getByRole('button').last().click()
    await expect(page.getByText(/Stok Opname Tercatat|OPNAME_ADJUSTMENT|berhasil disimpan/i).first()).toBeVisible()

    // 3. Audit Logs & Diff Drawer
    await page.goto('/audit-logs')
    await expect(page.getByRole('heading', { name: /Log Audit Imutabel|Immutable Audit Logs/i })).toBeVisible()
    await expect(page.getByText(/Stok Opname|STOCK_OPNAME/i).first()).toBeVisible()
    await page.getByRole('button', { name: /Lihat Diff|Inspect Diff/i }).first().click()
    await expect(page.getByText(/Status Sebelum \(Before\)|Before State/i)).toBeVisible()
    await expect(page.getByText(/Status Sesudah \(After\)|After State/i)).toBeVisible()
    await page.keyboard.press('Escape')

    // 4. Webhook Logs & Payload Drawer + Screenshot
    await page.goto('/webhooks')
    await expect(page.getByRole('heading', { name: /Inspektor Webhook|Webhook & Idempotency Inspector/i })).toBeVisible()
    await expect(page.locator('table').getByText(/Terverifikasi|VERIFIED/i).first()).toBeVisible()
    await expect(page.locator('table').getByText(/Duplikat Idempoten Diabaikan|Duplicate Ignored/i).first()).toBeVisible()
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '05-webhooks-inspector.png') })

    await page.getByRole('button', { name: /Lihat Payload|Inspect Payload/i }).first().click()
    await expect(page.getByText(/Request Payload \(JSON\)/i)).toBeVisible()
    await expect(page.getByText(/Response Payload \(JSON\)/i)).toBeVisible()

    await assertNoHorizontalOverflow(page)
    guards.assertClean()
  })

  test('3. Owner Profit Dashboard (Light & Dark ECharts), Exports (.xlsx & .pdf), and Screenshots', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsOwner(page)
    await selectHeaderBranch(page, 'ALL')

    await page.goto('/dashboard')
    await expect(page.getByText(/Total Omzet|Total Revenue/i).first()).toBeVisible()
    await expect(page.getByText(/Laba Kotor|Gross Profit/i).first()).toBeVisible()
    await expect(page.getByText(/Margin Kotor|Gross Margin/i).first()).toBeVisible()

    // Wait for ECharts canvases to render with non-zero dimensions
    const canvases = page.locator('canvas')
    await expect(canvases.first()).toBeVisible()
    const canvasCount = await canvases.count()
    expect(canvasCount).toBeGreaterThanOrEqual(2)
    for (let i = 0; i < canvasCount; i++) {
      const box = await canvases.nth(i).boundingBox()
      expect(box?.width ?? 0).toBeGreaterThan(100)
      expect(box?.height ?? 0).toBeGreaterThan(100)
    }

    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '04-owner-dashboard.png') })

    // Verify Dark Mode ECharts rendering cleanly
    await page.getByRole('button', { name: /Switch to dark mode|Ganti ke mode gelap/i }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.waitForTimeout(300)
    await expect(canvases.first()).toBeVisible()

    // Switch back to Light mode
    await page.getByRole('button', { name: /Switch to light mode|Ganti ke mode terang/i }).click()
    await expect(page.locator('html')).not.toHaveClass(/dark/)

    // Verify Excel (.xlsx) and PDF (.pdf) exports download cleanly
    const excelDownloadPromise = page.waitForEvent('download')
    await page.getByRole('button', { name: /Ekspor Excel/i }).click()
    const excelDownload = await excelDownloadPromise
    expect(excelDownload.suggestedFilename()).toMatch(/\.xlsx$/i)

    const pdfDownloadPromise = page.waitForEvent('download')
    await page.getByRole('button', { name: /Ekspor PDF/i }).click()
    const pdfDownload = await pdfDownloadPromise
    expect(pdfDownload.suggestedFilename()).toMatch(/\.pdf$/i)

    // Also capture POS & Table Map screenshots in clean Light desktop view
    await selectHeaderBranch(page, 'Cabang BSD')
    await page.goto('/pos')
    await expect(page.getByText('Kopi Susu Gula Aren').first()).toBeVisible()
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '02-pos-counter.png') })

    await page.goto('/tables')
    await expect(page.getByText(/Peta Meja|Table Map/i).first()).toBeVisible()
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '03-table-map.png') })

    await assertNoHorizontalOverflow(page)
    guards.assertClean()
  })

  test('4. AI Store Manager Copilot: Dashboard Anomaly Deep-Link, SQL Trace, Chart, Action Card & Fallback', async ({
    page,
  }) => {
    const guards = attachRuntimeGuards(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await loginAsOwner(page)
    await selectHeaderBranch(page, 'Cabang BSD')

    // Click Anomaly Card -> Investigate with AI
    await page.goto('/dashboard')
    const investigateBtn = page.getByRole('button', { name: /Investigasi dengan AI|Investigate with AI/i })
    await expect(investigateBtn).toBeVisible()
    await investigateBtn.click()

    await page.waitForURL('**/ai-copilot**')
    await expect(page.getByRole('heading', { name: /AI Store Manager Copilot/i })).toBeVisible()

    // Wait for auto-submitted response & collapsible agent trace
    const traceBtn = page.getByRole('button', { name: /Lihat Proses Agent|Show Agent Trace/i }).first()
    await expect(traceBtn).toBeVisible({ timeout: 25_000 })
    await traceBtn.click()
    await expect(page.getByText(/Query SQL \(Read-Only\)/i)).toBeVisible()
    await expect(page.getByText(/SELECT/i).first()).toBeVisible()

    // Ask low-stock quick prompt to verify Action Card 1-click apply & double-click prevention
    await page.getByRole('button', { name: /Percakapan Baru|New Chat/i }).click()
    await page.getByRole('button', { name: /Produk apa yang stoknya menipis atau habis\?/i }).click()

    const applyBtn = page.getByRole('button', { name: /Draft Restock|Terapkan Promo/i }).first()
    await expect(applyBtn).toBeVisible({ timeout: 25_000 })
    await page.screenshot({ path: path.join(SCREENSHOT_DIR, '06-ai-copilot.png') })

    await applyBtn.click()
    await expect(page.getByText(/Sudah Diterapkan|Applied/i).first()).toBeVisible({ timeout: 15_000 })
    await expect(
      page.getByRole('button', { name: /Sudah Diterapkan|Applied/i }).first(),
    ).toBeDisabled()

    await assertNoHorizontalOverflow(page)
    guards.assertClean()
  })
})
