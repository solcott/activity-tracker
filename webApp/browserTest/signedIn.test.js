// What an athlete does, signed in, on the web app's production build (dev/web-hosting; scripts/web-browser-test.sh --signed-in): a whole
// network of its own (stack/) stands behind the made-up hosts, so nothing leaves the machine. BROWSER is chromium (the Chrome installed
// here), or firefox or webkit, Playwright's own copies.
import assert from 'node:assert/strict'
import { mkdtemp, readFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { after, before, test } from 'node:test'
import * as playwright from 'playwright-core'
import { startProxy } from './network.js'

const SITE = 'https://web.at.internal'
const PDS_PAGE = 'https://pds.example.test'
const BROWSER = process.env.BROWSER ?? 'chromium'
const PASSWORD = process.env.TEST_PASSWORD
const HANDLE = `${BROWSER}-${Date.now().toString(36)}.test`
const READY = { timeout: 60_000 }
// An export lists some 60 kinds of record one after another, over half a second each on GitHub's runners, which draw without a GPU.
const EXPORTED = { timeout: 150_000 }

let proxy, profile, context, page
const problems = []

before(async () => {
  const made = await fetch(`http://${process.env.PDS}/xrpc/com.atproto.server.createAccount`, {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ handle: HANDLE, email: `${HANDLE}@example.test`, password: PASSWORD }),
  })
  assert.equal(made.status, 200, await made.text())

  proxy = await startProxy(process.env.GATEWAY)
  // A profile on disk: WebKit gives a temporary one no private file system, where the app's database is.
  profile = await mkdtemp(join(tmpdir(), 'activity-tracker-browser-test-'))
  context = await playwright[BROWSER].launchPersistentContext(profile, {
    ...(BROWSER === 'chromium' ? { channel: 'chrome' } : {}),
    ignoreHTTPSErrors: true,
    proxy: { server: proxy.url },
    // Tall enough that nothing the test uses needs scrolling to.
    viewport: { width: 1280, height: 2400 },
  })
  // Bluesky's handle resolver, answered by the PDS. Browsers let no certificate but a real one stand for a .app host.
  await context.route('https://public.api.bsky.app/**', async (route) => {
    const { pathname, search } = new URL(route.request().url())
    const answer = await fetch(`http://${process.env.PDS}${pathname}${search}`)
    return route.fulfill({
      status: answer.status,
      headers: { 'access-control-allow-origin': '*', 'content-type': 'application/json' },
      body: await answer.text(),
    })
  })
  // The map, with nothing on it.
  await context.route('https://tiles.openfreemap.org/**', (route) =>
    route.fulfill({ headers: { 'access-control-allow-origin': '*' }, json: { version: 8, sources: {}, layers: [] } }),
  )
  await context.exposeBinding('reportBlocked', (_, blocked) => problems.push(`blocked: ${blocked}`))
  await context.addInitScript((site) => {
    if (location.origin !== site) return
    document.addEventListener('securitypolicyviolation', (e) => window.reportBlocked(`${e.effectiveDirective} ${e.blockedURI}`))
  }, SITE)
  page = context.pages()[0] ?? (await context.newPage())
  // Playwright's WebKit keeps a site's private files across profiles, an earlier run's database among them. So run one at a time.
  await page.goto(`${SITE}/startup.js`)
  await page.evaluate(async () => {
    const root = await navigator.storage.getDirectory()
    for await (const name of root.keys()) await root.removeEntry(name, { recursive: true })
  })
  page.on('pageerror', (e) => problems.push(`error: ${e}`))
  page.on('console', (message) => {
    // A picture that didn't load shows nothing and throws nothing.
    if (message.text().includes('RealImageLoader')) problems.push(`picture: ${message.text()}`)
  })
})
after(async () => {
  await context?.close()
  await proxy?.stop()
  if (profile) await rm(profile, { recursive: true, force: true })
})

/** What the app tells a screen reader it shows, which is all there is to find: it draws to a canvas. */
const shown = (text) => {
  const tree = page.locator('#cmp_a11y_root')
  return tree.getByText(text, { exact: true }).or(tree.getByLabel(text, { exact: true }))
}
const sees = (text, within = READY) => shown(text).first().waitFor({ state: 'attached', ...within })

/** Clicks what [text] names, the last of them unless [nth] says which, once it has stopped moving. The canvas takes the click, so by its place. */
async function tap(text, nth = -1) {
  const target = shown(text).nth(nth)
  await target.waitFor({ state: 'attached', ...READY })
  let box
  for (let before; ; before = box) {
    box = await target.boundingBox()
    if (before && box && before.x === box.x && before.y === box.y) break
    await page.waitForTimeout(150)
  }
  await page.mouse.click(box.x + box.width / 2, box.y + box.height / 2)
}

/** Picks [item] from the activity's menu. A click while the page before it is still leaving opens nothing, so it is made again. */
async function pick(item) {
  for (let tries = 0; tries < 5; tries++) {
    await tap('More')
    if (await shown(item).first().waitFor({ state: 'attached', timeout: 3_000 }).then(() => true, () => false)) break
  }
  await tap(item)
}

/** Does [action] and answers the file chooser it opens with [file]. */
async function choose(action, file) {
  const chooser = page.waitForEvent('filechooser', READY)
  await action()
  await (await chooser).setFiles(file)
}

/** Does [action] and returns the file it downloads. */
async function download(action) {
  const started = page.waitForEvent('download', READY)
  await action()
  const file = await started
  return { name: file.suggestedFilename(), bytes: await readFile(await file.path()) }
}

/** A half-hour loop, a point every 3 seconds. */
function loop() {
  const start = Date.now() - 86_400_000
  const points = Array.from({ length: 601 }, (_, i) => {
    const turn = (i / 600) * 2 * Math.PI
    const [lat, lon] = [40.52 + 0.01 * Math.sin(turn), -111.83 + 0.013 * (1 - Math.cos(turn))]
    return `<trkpt lat="${lat.toFixed(6)}" lon="${lon.toFixed(6)}"><ele>1500</ele><time>${new Date(start + i * 3000).toISOString()}</time></trkpt>`
  })
  return Buffer.from(
    `<?xml version="1.0"?><gpx version="1.1" creator="test" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Test loop</name>` +
      `<type>running</type><trkseg>${points.join('')}</trkseg></trk></gpx>`,
  )
}

test('an athlete signs in, imports an activity with a photo, edits and exports it, and signs out', async (t) => {
  const gpx = loop()
  // Each step needs the one before it, so the first that fails ends the test, with what the page reported.
  const step = async (name, run) => {
    let finished = false
    await t.test(name, async () => {
      // What the page looked like says more than the text a step waited for.
      await run().catch(async (e) => {
        if (process.env.SCREENSHOTS) await page.screenshot({ path: join(process.env.SCREENSHOTS, `${BROWSER}.png`) })
        throw e
      })
      assert.deepEqual(problems, [])
      finished = true
    })
    if (!finished) throw new Error(`stopped at "${name}"; the page reported: ${problems.join('\n') || 'nothing'}`)
  }

  await step('signs in at their own server', async () => {
    await page.goto(SITE)
    // Its help is read out after its label.
    await tap(/^Handle/)
    await page.keyboard.type(HANDLE, { delay: 50 })
    await page.keyboard.press('Enter')
    await page.waitForURL(`${PDS_PAGE}/**`, READY)
    await page.getByTitle('Password').fill(PASSWORD)
    await page.locator('button[type=submit]').click()
    await page.getByRole('button', { name: 'Authorize' }).click()
    await page.waitForURL(`${SITE}/**`, READY)
    await sees('Add activity')
  })

  await step('imports a file with a photo', async () => {
    await tap('Add activity')
    await tap('Import activity file')
    await choose(() => tap('Choose files'), { name: 'loop.gpx', mimeType: 'application/gpx+xml', buffer: gpx })
    await sees(/^Saves to your log/)
    await choose(() => tap('Add photos'), { name: 'photo.png', mimeType: 'image/png', buffer: await page.screenshot() })
    await sees('1 of 10 photos')
    await tap('Save')
    await page.waitForURL(/\/activity\//, READY)
    // Served by the AppView, which heard of it from the PDS through the relay.
    await sees('Photo of Test loop')
  })

  await step('renames it', async () => {
    await pick('Edit')
    await tap(/^Title and description/)
    await tap('Title')
    await page.keyboard.press('End')
    await page.keyboard.type(' again', { delay: 50 })
    await tap('Save')
    await page.waitForURL((url) => !url.pathname.endsWith('/edit'), READY)
    await sees('Test loop again')
  })

  await step('downloads the file they imported', async () => {
    await pick('Export')
    const original = await download(() => tap('Download'))
    assert.equal(original.name, 'loop.gpx')
    assert.ok(original.bytes.equals(gpx))
  })

  await step('exports everything as a zip', async () => {
    await page.goto(`${SITE}/settings/account`)
    await sees('Sign out and forget this account')
    // The page's button; the footer has a link of the same name.
    await tap('Export your data', 0)
    await sees('Your export is ready.', EXPORTED)
    const zip = await download(() => tap('Save'))
    assert.match(zip.name, /\.zip$/)
    // A zip holds its files' names as they are.
    for (const held of ['PK\x03\x04', 'loop.gpx', 'app.activitytracker.feed.activity']) assert.ok(zip.bytes.includes(held), held)
  })

  await step('signs out, for good', async () => {
    await tap('Sign out')
    await sees('Your activities live in your account')
    await page.reload()
    await sees('Your activities live in your account')
  })
})
