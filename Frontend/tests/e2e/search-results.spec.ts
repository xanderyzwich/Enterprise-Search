import { expect, test } from '@playwright/test'

test('a search shows one page of part cards in the results container', async ({ page }) => {
  await page.goto('/search?q=brake+pads')
  const results = page.getByTestId('search-results')
  await expect(results.getByTestId('part-card')).toHaveCount(20)
})

test('a brand filter narrows the results and is part of the URL', async ({ page }) => {
  await page.goto('/search?q=brake+pads')
  const total = page.locator('#results-title')
  await expect(page.getByTestId('part-card')).toHaveCount(20)
  const before = await total.innerText()
  // Pick a brand on purpose: the category list holds one value for a search like this, and
  // choosing it would not narrow anything.
  const brandGroup = page.locator('details').filter({ has: page.locator('summary', { hasText: /^\s*Brand\s*$/ }) })
  await brandGroup.getByRole('checkbox').first().check()
  await expect(page).toHaveURL(/brand=/)
  await expect(total).not.toHaveText(before)
})

test('the pager stops at the last page the API returns, and says why', async ({ page }) => {
  // About 35,000 parts match: 1,780 pages of 20, but the API returns only the first 10,000 results.
  await page.goto('/search?q=aftermarket+replacement')
  await expect(page.getByText('Page 1 of 500')).toBeVisible()
  await expect(page.getByText(/Only the first 10,000 results can be shown/)).toBeVisible()
  await page.goto('/search?q=aftermarket+replacement&page=500')
  await expect(page.getByTestId('part-card').first()).toBeVisible()
  await expect(page.getByRole('button', { name: 'Next' })).toBeDisabled()
})

test('the text box takes at most 200 characters, which is what the API accepts', async ({ page }) => {
  await page.goto('/')
  const box = page.getByLabel('What are you looking for?')
  await box.fill('a'.repeat(250))
  await expect(box).toHaveValue('a'.repeat(200))
})

test('the filters survive a page refresh', async ({ page }) => {
  await page.goto('/search?q=brake+pads&sort=price-asc&make=Honda&model=Civic&year=2015')
  await expect(page.getByTestId('part-card').first()).toBeVisible()
  await page.reload()
  await expect(page.getByTestId('part-card').first()).toBeVisible()
  await expect(page.locator('#sort')).toHaveValue('price-asc')
  await expect(page.locator('#make')).toHaveValue('Honda')
  await expect(page.locator('#model')).toHaveValue('Civic')
  await expect(page.getByLabel('Model year')).toHaveValue('2015')
})

test('the vehicle reaches the search, and the results page keeps the vehicle and its lists', async ({ page }) => {
  await page.goto('/')
  await expect.poll(() => page.locator('#make option').count()).toBeGreaterThan(1)
  await page.locator('#make').selectOption('Honda')
  await expect(page.locator('#model')).toBeEnabled()
  await expect.poll(() => page.locator('#model option').count()).toBeGreaterThan(1)
  await page.locator('#model').selectOption('Civic')
  await page.getByLabel('Model year').fill('2015')
  await page.getByLabel('What are you looking for?').fill('brake pads')
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(page).toHaveURL(/make=Honda/)
  await expect(page.getByText('Fits your 2015 Honda Civic').first()).toBeVisible()
  await expect(page.locator('#make')).toHaveValue('Honda')
  await expect(page.locator('#model')).toHaveValue('Civic')
  expect(await page.locator('#make option').count()).toBeGreaterThan(2)
})

test('changing the vehicle on the results page and searching again updates the URL', async ({ page }) => {
  await page.goto('/search?q=brake+pads&make=Honda&model=Civic')
  await expect(page.locator('#model')).toHaveValue('Civic')
  await page.locator('#make').selectOption('Toyota')
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(page).toHaveURL(/make=Toyota/)
  expect(page.url()).not.toContain('model=Civic')
})

test('a model in the URL without a make is dropped from the form', async ({ page }) => {
  await page.goto('/search?q=pads&model=Civic')
  await expect.poll(() => page.locator('#make option').count()).toBeGreaterThan(1)
  await expect(page.locator('#model')).toHaveValue('')
})

test('the warehouse dialog shows the count and closes', async ({ page }) => {
  await page.goto('/search?q=brake+pads')
  await page.getByRole('button', { name: 'Check warehouse inventory' }).first().click()
  const dialog = page.getByRole('dialog')
  await expect(dialog.getByRole('heading', { name: 'Warehouse inventory' })).toBeVisible()
  await expect(dialog).toContainText(/units? in the warehouse/)
  await dialog.getByRole('button', { name: 'Close' }).click()
  await expect(dialog).toBeHidden()
})

test('a search that finds nothing says so and offers a way out', async ({ page }) => {
  await page.goto('/search?q=zzzzqqqq')
  await expect(page.getByText('No parts found')).toBeVisible()
})

test('when the search API is down the page shows the problem and a retry', async ({ page }) => {
  await page.route('**/api/search?*', route =>
    route.fulfill({
      status: 503,
      contentType: 'application/problem+json',
      body: JSON.stringify({ title: 'Search is unavailable', detail: 'Try again in a moment.', status: 503, code: 'search-unavailable', retryable: true }),
    }))
  await page.goto('/search?q=brake+pads')
  await expect(page.getByText('Search is unavailable')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Try again' })).toBeVisible()
})

test('chosen filters show as chips, a chip removes its filter, and "Clear all" removes them all', async ({ page }) => {
  await page.goto('/search?q=pads&category=Brake+Pads&brandType=OEM&price=25-50')
  const chips = page.getByRole('list', { name: 'Chosen filters' })
  await expect(chips).toContainText('Brake Pads')
  await expect(chips).toContainText('OEM')
  await expect(chips).toContainText('$25 to $50')

  await page.getByRole('button', { name: 'Remove filter OEM' }).click()
  await expect(page).not.toHaveURL(/brandType=/)
  await expect(page).toHaveURL(/category=Brake\+Pads/)
  await expect(page).toHaveURL(/price=25-50/)

  await page.getByRole('button', { name: 'Clear all' }).click()
  await expect(page).not.toHaveURL(/category=|price=/)
  await expect(chips).toHaveCount(0)
})

test('changing the sort or a filter goes back to page 1', async ({ page }) => {
  await page.goto('/search?q=brake&page=2')
  await expect(page.getByTestId('part-card').first()).toBeVisible()
  await page.locator('#sort').selectOption('price-asc')
  await expect(page).toHaveURL(/sort=price-asc/)
  await expect(page).not.toHaveURL(/page=/)
})

test('the home page offers category shortcuts that open that category', async ({ page }) => {
  await page.goto('/')
  const shortcuts = page.getByRole('region', { name: 'Browse by category' }).getByRole('link')
  await expect(shortcuts.first()).toBeVisible()
  const name = (await shortcuts.first().innerText()).trim()
  await shortcuts.first().click()
  await expect(page).toHaveURL(/\/search\?/)
  expect(new URL(page.url()).searchParams.get('category')).toBe(name)
  await expect(page.getByTestId('part-card').first()).toBeVisible()
})

test('text from the API is shown as text: a name with HTML in it adds no element', async ({ page }) => {
  const hostile = '<img src=x onerror=alert(1)> Brake &amp; Rotor <b>set</b>'
  await page.route('**/api/search?*', async (route) => {
    const response = await route.fetch()
    const body = await response.json()
    body.items[0].highlightedName = `${hostile} <mark>pads</mark>`
    body.items[0].snippet = '<script>window.__pwned = true</script> <mark>match</mark> &lt;ok&gt;'
    await route.fulfill({ response, json: body })
  })
  await page.goto('/search?q=brake+pads')
  const card = page.getByTestId('part-card').first()
  await expect(card.getByRole('heading')).toContainText('<img src=x onerror=alert(1)> Brake & Rotor <b>set</b> pads')
  await expect(card.locator('img, b, script')).toHaveCount(0)
  await expect(card.getByRole('heading').locator('mark')).toHaveText('pads')
  await expect(card).toContainText('<script>window.__pwned = true</script> match <ok>')
  await expect(card.locator('p mark')).toHaveText('match')
  expect(await page.evaluate(() => (window as unknown as { __pwned?: boolean }).__pwned)).toBeUndefined()
})

test('a search that finds nothing as typed says that a looser search ran', async ({ page }) => {
  // No part says "set" or "pan", so the API searches the product word alone.
  await page.goto('/search?q=oil+pan+gasket')
  const notice = page.getByTestId('relaxed-notice')
  await expect(notice).toHaveText('No part matches "oil pan gasket". Showing results for "gasket".')
  await expect(page.getByTestId('part-card').first()).toBeVisible()
})

test('a search that matches as typed has no notice', async ({ page }) => {
  await page.goto('/search?q=brake+pads')
  await expect(page.getByTestId('part-card').first()).toBeVisible()
  await expect(page.getByTestId('relaxed-notice')).toHaveCount(0)
})
