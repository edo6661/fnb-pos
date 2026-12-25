import { existsSync, readdirSync, readFileSync } from 'node:fs'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = fileURLToPath(new URL('.', import.meta.url))
const localesRoot = resolve(__dirname, '../src/i18n/locales')
const baseLocales = ['id', 'en']

function flattenKeys(obj, prefix = '') {
  const keys = []
  for (const [key, value] of Object.entries(obj)) {
    const fullKey = prefix ? `${prefix}.${key}` : key
    if (value !== null && typeof value === 'object' && !Array.isArray(value)) {
      keys.push(...flattenKeys(value, fullKey))
    } else {
      keys.push(fullKey)
    }
  }
  return keys.sort()
}

function loadLocaleMap(locale) {
  const dir = join(localesRoot, locale)
  const files = readdirSync(dir)
    .filter((f) => f.endsWith('.json'))
    .sort()
  const result = new Map()
  for (const file of files) {
    const raw = readFileSync(join(dir, file), 'utf-8')
    const json = JSON.parse(raw)
    result.set(file, flattenKeys(json))
  }
  return result
}

const [idMap, enMap] = baseLocales.map(loadLocaleMap)
let hasErrors = false

const allFiles = new Set([...idMap.keys(), ...enMap.keys()])

for (const file of allFiles) {
  const idKeys = idMap.get(file)
  const enKeys = enMap.get(file)

  if (!idKeys) {
    console.error(`[i18n:check] Missing file in 'id': ${file}`)
    hasErrors = true
    continue
  }
  if (!enKeys) {
    console.error(`[i18n:check] Missing file in 'en': ${file}`)
    hasErrors = true
    continue
  }

  const idSet = new Set(idKeys)
  const enSet = new Set(enKeys)

  const missingInEn = idKeys.filter((k) => !enSet.has(k))
  const missingInId = enKeys.filter((k) => !idSet.has(k))

  if (missingInEn.length > 0) {
    console.error(`[i18n:check] Keys in id/${file} missing from en/${file}:`, missingInEn)
    hasErrors = true
  }
  if (missingInId.length > 0) {
    console.error(`[i18n:check] Keys in en/${file} missing from id/${file}:`, missingInId)
    hasErrors = true
  }
}

// every error code the backend throws needs a text, or users see the raw english message
// (skipped when only the frontend folder is present, as in the docker build)
const backendRoot = resolve(__dirname, '../../backend/src/main/java')
if (existsSync(backendRoot)) {
  const errorKeys = new Set(idMap.get('common.json').filter((k) => k.startsWith('errors.')))
  const missing = new Set()
  for (const file of readdirSync(backendRoot, { recursive: true })) {
    if (!String(file).endsWith('.java')) continue
    const source = readFileSync(join(backendRoot, String(file)), 'utf-8')
    for (const [, code] of source.matchAll(/new \w+Exception\(\s*"([A-Z]+(?:_[A-Z]+)*)"/g)) {
      if (!errorKeys.has(`errors.${code}`)) missing.add(code)
    }
  }
  if (missing.size > 0) {
    console.error('[i18n:check] Backend error codes without a translation:', [...missing])
    hasErrors = true
  }
}

if (hasErrors) {
  process.exit(1)
}

console.log(`[i18n:check] OK — ${allFiles.size} locale namespace(s) verified with 100% id/en key parity.`)
