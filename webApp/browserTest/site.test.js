// The web app's production build in a real browser, served by the image production runs (dev/web-hosting; scripts/web-browser-test.sh).
// The app draws to a canvas, so these read what it tells the browser: the page's title, its accessibility tree and its stored files. The
// site is built for a host that doesn't exist, and every request off it is answered here, so nothing leaves the machine.
import assert from 'node:assert/strict'
import { after, afterEach, before, beforeEach, test } from 'node:test'
import { chromium } from 'playwright-core'

const SITE = process.env.SITE_URL ?? 'http://127.0.0.1:18080'
const DID = 'did:plc:aaaaaaaaaaaaaaaaaaaaaaaa'
const DRAWN = { timeout: 60_000 }

let browser, context, page, problems, outside

before(async () => {
  // The browser already installed, here and on GitHub's runners, so the test downloads none.
  browser = await chromium.launch({ channel: 'chrome' })
})
after(() => browser?.close())

beforeEach(async () => {
  problems = []
  outside = []
  context = await browser.newContext()
  await context.exposeBinding('reportBlocked', (_, blocked) => problems.push(`blocked: ${blocked}`))
  await context.addInitScript(() =>
    document.addEventListener('securitypolicyviolation', (e) => window.reportBlocked(`${e.effectiveDirective} ${e.blockedURI}`)),
  )
  await context.route((url) => url.origin !== SITE, (route) => {
    outside.push(route.request().url())
    return route.fulfill({
      status: 404,
      headers: { 'access-control-allow-origin': '*', 'access-control-allow-headers': '*' },
      json: { error: 'NotFound', message: 'Not found' },
    })
  })
  page = await context.newPage()
  page.on('pageerror', (e) => problems.push(`error: ${e}`))
})
afterEach(() => context.close())

/** Opens [path] and waits until the app has drawn over index.html's spinner. */
async function open(path) {
  const response = await page.goto(SITE + path)
  await page.waitForFunction(() => !document.getElementById('loading') && document.querySelector('compose-component'), null, DRAWN)
  return response
}

const said = (text) => page.getByText(text).first().waitFor({ state: 'attached', ...DRAWN })

/** The size of the app's database in the browser's private file system, or 0 when there is none. */
const databaseSize = () =>
  page.evaluate(async () => {
    const root = await navigator.storage.getDirectory()
    const file = await root.getFileHandle('activity-tracker.db').catch(() => null)
    return file ? (await file.getFile()).size : 0
  })

test('the app starts, and its policy blocks nothing of its own', async () => {
  await open('/')
  await said('Your activities live in your account')
  assert.equal(await page.evaluate(() => crossOriginIsolated), true)
  assert.deepEqual(problems, [])
})

test('the database is kept across a reload', async () => {
  await open('/')
  await page.waitForFunction(async () => {
    const root = await navigator.storage.getDirectory()
    return root.getFileHandle('activity-tracker.db').then(async (f) => (await f.getFile()).size > 0, () => false)
  }, null, DRAWN)
  const size = await databaseSize()
  await open('/')
  await said('Your activities live in your account')
  assert.ok((await databaseSize()) >= size)
  assert.deepEqual(problems, [])
})

// What Safari and Firefox do in a private window; Chrome gives one the files, so it is made to refuse them.
test('a browser that keeps no data for the app is told so, and the app does not start', async () => {
  await page.addInitScript(() => {
    StorageManager.prototype.getDirectory = () => Promise.reject(new DOMException('Security error', 'SecurityError'))
  })
  await page.goto(SITE)
  await page.getByRole('alert').getByText('Open this page in a regular window').waitFor({ state: 'visible', ...DRAWN })
  await page.waitForTimeout(2_000)
  assert.equal(await page.locator('compose-component, #loading').count(), 0)
  assert.deepEqual(problems, [])
})

test("a link's own path opens the app, which asks the AppView it was built for", async () => {
  const asked = page.waitForRequest((r) => r.url().includes('/xrpc/app.activitytracker.feed.getActivity?'), DRAWN)
  const response = await open(`/profile/${DID}/activity/3kaaaaaaaaaaa`)
  assert.equal(response.status(), 200)
  assert.equal(new URL((await asked).url()).protocol, 'https:')
  assert.deepEqual(outside.filter((url) => !url.startsWith('https://')), [])
  assert.deepEqual(problems, [])
})

test('a script that is not ours does not run', async () => {
  await open('/')
  await page.evaluate(() => {
    const inline = document.createElement('script')
    inline.textContent = 'window.injected = true'
    const remote = document.createElement('script')
    remote.src = 'https://elsewhere.example.test/evil.js'
    document.body.append(inline, remote)
  })
  await page.waitForTimeout(500)
  assert.equal(await page.evaluate(() => window.injected), undefined)
  assert.equal(problems.filter((p) => p.startsWith('blocked: script-src')).length, 2, problems.join('\n'))
  assert.deepEqual(outside.filter((url) => url.includes('elsewhere')), [])
})

test('files are served compressed, and kept only when their name changes with them', async () => {
  const wasm = page.waitForResponse((r) => r.url().endsWith('.wasm'), DRAWN)
  const index = await open('/')
  const headers = (await wasm).headers()
  assert.equal(headers['content-type'], 'application/wasm')
  assert.equal(headers['content-encoding'], 'br')
  assert.match(headers['cache-control'], /immutable/)
  assert.equal(index.headers()['cache-control'], 'no-cache')
  assert.equal(index.headers()['x-robots-tag'], 'noindex')
  for (const missing of ['/gone.wasm', '/gone.js', '/composeResources/gone.cvr']) {
    const answer = await page.request.get(SITE + missing)
    assert.equal(answer.status(), 404, missing)
  }
})
