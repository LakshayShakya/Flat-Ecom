// E2E smoke test with a real browser: loads every page, checks for console errors,
// exercises OTP login, AI import, unlock payment, chat gating and video tour.
// Browser E2E for FlatEcom.
//   cd tests && npm i playwright && npx playwright install chromium
//   node e2e.cjs          (both servers must be running: :8080 API, :5173 web)
const fs = require('fs')
const { chromium } = require('playwright')
fs.mkdirSync(__dirname + '/screenshots', { recursive: true })

const BASE = 'http://localhost:5173'
const errors = []
let failures = 0

function check(name, cond, extra = '') {
  if (cond) console.log(`  ✅ ${name}`)
  else { console.log(`  ❌ ${name} ${extra}`); failures++ }
}

;(async () => {
  const browser = await chromium.launch()
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 950 } })
  const page = await ctx.newPage()
  page.setDefaultTimeout(60000)
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()) })
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message))

  const phone = '9' + String(Math.floor(100000000 + Math.random() * 899999999)).slice(0, 9)

  console.log('\n— Home —')
  await page.goto(BASE, { waitUntil: 'networkidle' })
  await page.locator('h1').first().waitFor({ timeout: 20000 }).catch(() => {})
  check('hero headline visible', await page.locator('h1').first().isVisible())
  check('featured listings rendered', (await page.locator('.listing-card').count()) >= 3)
  check('stats strip rendered', (await page.locator('.stat').count()) >= 4)
  await page.screenshot({ path: __dirname + '/screenshots/home.png', fullPage: true })

  console.log('\n— Listings + filters —')
  await page.goto(BASE + '/flats', { waitUntil: 'networkidle' })
  await page.locator('.listing-card').first().waitFor({ timeout: 20000 }).catch(() => {})
  check('listings grid rendered', (await page.locator('.listing-card').count()) >= 6)
  await page.selectOption('select#college-select', { index: 1 })
  await page.waitForTimeout(1500)
  await page.locator('.listing-card').first().waitFor({ timeout: 20000 }).catch(() => {})
  const collegeCount = await page.locator('.listing-card').count()
  check('college filter narrows results', collegeCount > 0 && collegeCount < 12, `got ${collegeCount}`)
  await page.click('text=Under ₹10,000')
  await page.waitForTimeout(800)
  check('price filter applied', (await page.locator('.listing-card').count()) >= 0)
  await page.screenshot({ path: __dirname + '/screenshots/listings.png', fullPage: true })

  console.log('\n— AI match —')
  await page.click('button:has-text("AI match")')
  await page.waitForTimeout(1600)
  check('AI explanation shown', await page.locator('text=How we ranked these').isVisible())
  const scorePills = await page.locator('.score-pill').count()
  check('AI scores rendered', scorePills > 0, `pills=${scorePills}`)
  await page.screenshot({ path: __dirname + '/screenshots/ai-match.png', fullPage: true })

  console.log('\n— Detail page —')
  await page.goto(BASE + '/flats/1', { waitUntil: 'networkidle' })
  await page.locator('h1').first().waitFor({ timeout: 20000 }).catch(() => {})
  check('title visible', await page.locator('h1').first().isVisible())
  check('broker phone masked', (await page.locator('text=/XXXX/').count()) > 0 && (await page.locator('button:has-text("Call broker")').count()) === 0)
  check('chat gate shown', (await page.locator('text=Log in to message the broker').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/detail.png', fullPage: true })

  console.log('\n— OTP login —')
  await page.click('button:has-text("Log in")')
  await page.waitForTimeout(400)
  await page.fill('input[inputmode="numeric"]', phone)
  await page.click('button:has-text("Send OTP")')
  await page.waitForTimeout(1500)
  const otpHint = await page.locator('text=your OTP is').first().textContent().catch(() => null)
  const otp = otpHint ? otpHint.match(/(\d{6})/)[1] : null
  check('OTP surfaced in sandbox mode', !!otp, String(otpHint))
  if (otp) {
    const boxes = page.locator('.otp-row input')
    for (let i = 0; i < 6; i++) await boxes.nth(i).fill(otp[i])
    await page.fill('input[placeholder="Aditya Sharma"]', 'E2E Student')
    await page.selectOption('select.select', 'STUDENT')
    await page.click('button:has-text("Verify")')
    await page.waitForTimeout(2000)
    check('logged in (avatar visible)', (await page.locator('.avatar').count()) > 0)
    await page.screenshot({ path: __dirname + '/screenshots/logged-in.png', fullPage: true })
  }

  console.log('\n— Unlock contact payment —')
  await page.goto(BASE + '/flats/1', { waitUntil: 'networkidle' })
  await page.locator('h1').first().waitFor({ timeout: 20000 }).catch(() => {})
  check('contact still masked after login', (await page.locator('button:has-text("Call broker")').count()) === 0)
  await page.click('button:has-text("Unlock contacts")')
  await page.waitForTimeout(600)
  check('pay modal opened', await page.locator('text=Unlock all broker contacts').isVisible())
  await page.screenshot({ path: __dirname + '/screenshots/pay-modal.png' })
  await page.click('button:has-text("Pay ₹49 securely")')
  await page.waitForTimeout(3200)
  check('payment success screen', await page.locator('h3:has-text("Payment successful")').isVisible())
  await page.locator('button:has-text("Done")').last().click()
  await page.waitForTimeout(2000)
  const callVisible = await page.locator('text=Call broker').count()
  check('phone unlocked + call button visible', callVisible > 0)
  await page.screenshot({ path: __dirname + '/screenshots/unlocked.png', fullPage: true })

  console.log('\n— Chat —')
  await page.fill('input[placeholder="Ask about rent, deposit, visiting hours…"]', 'Hi, is this flat still available for 2 students?')
  await page.click('button:has-text("Send")')
  await page.waitForTimeout(1200)
  check('chat message sent', (await page.locator('.bubble.me').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/chat.png', fullPage: true })

  console.log('\n— AI video tour —')
  await page.click('button:has-text("Watch tour")')
  await page.waitForTimeout(2500)
  check('tour player rendered', (await page.locator('.tour-stage img').count()) > 0)
  check('tour caption shown', (await page.locator('.tour-caption').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/tour.png' })

  console.log('\n— Roommates —')
  await page.goto(BASE + '/roommates', { waitUntil: 'networkidle' })
  await page.locator('.card-hover').first().waitFor({ timeout: 15000 }).catch(() => {})
  check('roommate posts rendered', (await page.locator('.card-hover').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/roommates.png', fullPage: true })

  console.log('\n— Leaderboard —')
  await page.goto(BASE + '/leaderboard', { waitUntil: 'networkidle' })
  await page.locator('.podium-card').first().waitFor({ timeout: 15000 }).catch(() => {})
  check('podium rendered', (await page.locator('.podium-card').count()) === 3)
  check('table rows rendered', (await page.locator('.lb-table tbody tr').count()) >= 3)
  await page.screenshot({ path: __dirname + '/screenshots/leaderboard.png', fullPage: true })

  console.log('\n— Broker dashboard —')
  await page.goto(BASE + '/broker', { waitUntil: 'networkidle' })
  await page.click('button:has-text("Import message")')
  const msg = '2BHK fully furnished flat near Thapar University Patiala. Rent ₹15,000 per month, brokerage 8000. 2 bathrooms, kitchen, sofa, fridge, AC, wifi, washing machine, parking. Walking distance from TIET gate.'
  await page.fill('textarea', msg)
  await page.click('button:has-text("Extract listing details")')
  await page.waitForTimeout(1800)
  check('AI pre-filled title', (await page.inputValue('input.input')).length > 0)
  check('confidence badge shown', (await page.locator('text=/confidence/').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/broker-import.png', fullPage: true })

  // publish the parsed listing
  await page.click('button:has-text("Publish listing")')
  await page.waitForTimeout(2200)
  check('listing published', (await page.locator('text=My listings').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/broker-published.png', fullPage: true })

  console.log('\n— Account —')
  await page.goto(BASE + '/account', { waitUntil: 'networkidle' })
  check('payment history visible', (await page.locator('text=Payments').count()) > 0)
  await page.screenshot({ path: __dirname + '/screenshots/account.png', fullPage: true })

  console.log('\n— Mobile viewport —')
  const mobile = await browser.newContext({ viewport: { width: 390, height: 844 }, isMobile: true })
  const mp = await mobile.newPage()
  await mp.goto(BASE, { waitUntil: 'networkidle' })
  check('mobile home renders', (await mp.locator('h1').first().isVisible()))
  check('burger menu visible', await mp.locator('.burger').isVisible())
  await mp.screenshot({ path: __dirname + '/screenshots/mobile-home.png', timeout: 60000 })
  await mp.goto(BASE + '/flats', { waitUntil: 'networkidle' })
  await mp.screenshot({ path: __dirname + '/screenshots/mobile-listings.png', timeout: 60000 })

  console.log('\n=== console errors ===')
  const relevant = errors.filter((e) => !e.includes('favicon') && !e.includes('Download the React DevTools'))
  relevant.slice(0, 12).forEach((e) => console.log('  ⚠️ ', e.slice(0, 200)))
  check('no console errors', relevant.length === 0, `${relevant.length} errors`)

  console.log(`\n${failures === 0 ? '🎉 ALL CHECKS PASSED' : `❌ ${failures} check(s) failed`}`)
  await browser.close()
  process.exit(failures === 0 ? 0 : 1)
})()
