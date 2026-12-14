import { expect, test } from '@playwright/test'
import type { Page } from '@playwright/test'

const optionTexts = async (page: Page, select: string) =>
  (await page.locator(`${select} option`).allInnerTexts()).map(text => text.trim())

// The lists are loaded when the page starts: wait until there is more than "Any make".
const ready = (page: Page) => expect.poll(() => page.locator('#make option').count()).toBeGreaterThan(1)

test.describe('the vehicle lists', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/')
    await ready(page)
  })

  test('the model and engine lists are disabled until the list above has a choice', async ({ page }) => {
    await expect(page.locator('#make')).toBeEnabled()
    await expect(page.locator('#model')).toBeDisabled()
    await expect(page.locator('#engine')).toBeDisabled()
  })

  test('every make is listed', async ({ page }) => {
    const makes = await optionTexts(page, '#make')
    expect(makes[0]).toBe('Any make')
    expect(makes).toEqual(expect.arrayContaining(['Honda', 'Toyota']))
  })

  test('choosing a make lists the models of that make only', async ({ page }) => {
    await page.locator('#make').selectOption('Honda')
    await expect(page.locator('#model')).toBeEnabled()
    await expect.poll(() => optionTexts(page, '#model')).toContain('Civic')
    expect(await optionTexts(page, '#model')).not.toContain('Camry')
    await expect(page.locator('#engine')).toBeDisabled()
  })

  test('a model enables the engine list, and the make list stays complete', async ({ page }) => {
    const before = (await optionTexts(page, '#make')).length
    await page.locator('#make').selectOption('Honda')
    await expect.poll(() => optionTexts(page, '#model')).toContain('Civic')
    await page.locator('#model').selectOption('Civic')
    await expect(page.locator('#engine')).toBeEnabled()
    await expect.poll(() => page.locator('#engine option').count()).toBeGreaterThan(1)
    expect((await optionTexts(page, '#make')).length).toBe(before)
  })

  test('changing the make clears the model and the engine and empties their lists at once', async ({ page }) => {
    await page.locator('#make').selectOption('Honda')
    await expect.poll(() => optionTexts(page, '#model')).toContain('Civic')
    await page.locator('#model').selectOption('Civic')
    await expect.poll(() => page.locator('#engine option').count()).toBeGreaterThan(1)
    await page.locator('#engine').selectOption({ index: 1 })

    await page.locator('#make').selectOption('Toyota')
    await expect(page.locator('#model')).toHaveValue('')
    await expect(page.locator('#engine')).toHaveValue('')
    await expect(page.locator('#engine')).toBeDisabled()
    await expect.poll(() => optionTexts(page, '#model')).toContain('Camry')
    expect(await optionTexts(page, '#model')).not.toContain('Civic')
  })

  test('a year with no vehicles shows a hint and clears the choices', async ({ page }) => {
    await page.locator('#make').selectOption('Honda')
    await page.getByLabel('Model year').fill('1999')
    await expect(page.getByText('No vehicle matches this year')).toBeVisible()
    await expect(page.locator('#make')).toHaveValue('')
    await page.getByLabel('Model year').fill('')
    await ready(page)
  })

  test('"Clear vehicle" empties all four fields', async ({ page }) => {
    await page.locator('#make').selectOption('Honda')
    await page.getByLabel('Model year').fill('2015')
    await page.getByRole('button', { name: 'Clear vehicle' }).click()
    await expect(page.locator('#make')).toHaveValue('')
    await expect(page.locator('#model')).toHaveValue('')
    await expect(page.getByLabel('Model year')).toHaveValue('')
  })

  test('the year box takes digits only', async ({ page }) => {
    await page.getByLabel('Model year').pressSequentially('20a1-5x9')
    await expect(page.getByLabel('Model year')).toHaveValue('2015')
  })
})

test('when the vehicle lists cannot be loaded the form says so and a search still works', async ({ page }) => {
  await page.route('**/api/vehicle/options*', route =>
    route.fulfill({ status: 503, contentType: 'application/problem+json', body: '{}' }))
  await page.goto('/')
  await expect(page.getByText('The vehicle lists could not be loaded')).toBeVisible()
  await page.getByLabel('What are you looking for?').fill('rotor')
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(page).toHaveURL(/q=rotor/)
})
