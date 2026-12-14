import { expect, test } from '@playwright/test'

test.describe('the type-ahead', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/')
  })

  const search = (page: import('@playwright/test').Page) => page.getByLabel('What are you looking for?')

  test('shows suggestions in groups shortly after typing stops', async ({ page }) => {
    await search(page).pressSequentially('brake pa', { delay: 30 })
    await expect(page.getByRole('option', { name: /Brake Pads/ }).first()).toBeVisible()
    const list = page.getByRole('listbox')
    await expect(list).toContainText('Categories')
    await expect(list).toContainText('Parts')
  })

  test('an old name completes to what the catalog calls the part', async ({ page }) => {
    // The catalog says "Wiper Blade"; a customer says "windshield wiper".
    await search(page).pressSequentially('windshield', { delay: 30 })
    const list = page.getByRole('listbox')
    await expect(list.getByRole('option', { name: /Wiper Blades/ }).first()).toBeVisible()
    await expect(list).toContainText('Categories')
    await expect(list).toContainText('Parts')

    await list.getByRole('option', { name: /Wiper Blades/ }).first().click()
    await expect(page).toHaveURL(/\/search\?/)
    await expect(page.getByTestId('part-card').first()).toContainText(/wiper blade/i)
  })

  test('Enter picks the highlighted first suggestion and searches for it', async ({ page }) => {
    await search(page).pressSequentially('brake pa', { delay: 30 })
    await expect(page.getByRole('option', { name: /Brake Pads/ }).first()).toBeVisible()
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL(/\/search\?/)
    expect(new URL(page.url()).searchParams.get('q')).toBe('Brake Pads')
  })

  test('the arrow keys move to another suggestion, and Enter picks that one', async ({ page }) => {
    await search(page).pressSequentially('brake pa', { delay: 30 })
    await expect(page.getByRole('option', { name: /Brake Pads/ }).first()).toBeVisible()
    await page.keyboard.press('ArrowDown')
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL(/\/search\?/)
    const q = new URL(page.url()).searchParams.get('q')
    expect(q).toBeTruthy()
    expect(q).not.toBe('Brake Pads')
  })

  test('Escape closes the list and keeps the text, and Enter then searches that text', async ({ page }) => {
    await search(page).pressSequentially('wiper blade', { delay: 30 })
    await expect(page.getByRole('option', { name: /Wiper/ }).first()).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(search(page)).toHaveAttribute('aria-expanded', 'false')
    await expect(search(page)).toHaveValue('wiper blade')
    await page.keyboard.press('Enter')
    await expect(page).toHaveURL(/\/search\?/)
    expect(new URL(page.url()).searchParams.get('q')).toBe('wiper blade')
  })

  test('clicking a part suggestion searches for it', async ({ page }) => {
    await search(page).pressSequentially('hon-bp', { delay: 30 })
    await page.getByRole('option').filter({ hasText: /HON-BP/ }).first().click()
    await expect(page).toHaveURL(/\/search\?/)
    await expect(page.getByTestId('part-card').first()).toBeVisible()
  })

  test('when the suggestions cannot be loaded the box works as a plain text box', async ({ page }) => {
    await page.route('**/api/search/suggestions*', route =>
      route.fulfill({ status: 503, contentType: 'application/problem+json', body: '{}' }))
    await search(page).pressSequentially('rotor', { delay: 30 })
    await expect(page.getByRole('listbox')).toHaveCount(0)
    await page.getByRole('button', { name: 'Search' }).click()
    await expect(page).toHaveURL(/q=rotor/)
  })
})
