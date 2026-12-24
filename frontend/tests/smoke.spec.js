import { test, expect } from '@playwright/test';

test('homepage renders the main fabrication journey', async ({ page, isMobile }) => {
  const pageErrors = [];
  page.on('pageerror', error => pageErrors.push(error.message));

  const response = await page.goto('/');
  expect(response?.status()).toBe(200);
  await expect(page).toHaveTitle(/FabriTrack/);
  await expect(page.getByText('FABRICATION WORK, BETTER ORGANISED')).toBeVisible();
  if (isMobile) {
    await page.getByRole('button', { name: 'Toggle navigation' }).click();
  }
  const navigation = page.getByRole('navigation');
  await expect(navigation.getByRole('link', { name: /Live demo/i })).toBeVisible();
  await expect(navigation.getByRole('link', { name: /Customer login/i })).toBeVisible();
  expect(pageErrors).toEqual([]);
});

test('estimate calculator updates the total when quantity changes', async ({ page }) => {
  await page.goto('/#estimator');
  const quantity = page.locator('.estimate-card input[name="quantity"]');
  await expect(quantity).toBeVisible();
  await quantity.fill('2');
  await expect(page.locator('.estimate-result h3')).toContainText('30,396.8');
});

test('public enquiry form exposes required fields and native validation', async ({ page }) => {
  await page.goto('/#enquiry');
  const form = page.locator('#enquiry .lead-form');
  const name = form.locator('input[name="customerName"]');
  const phone = form.locator('input[name="phone"]');
  await expect(name).toBeVisible();
  await expect(phone).toHaveAttribute('required', '');
  await expect(phone).toHaveAttribute('pattern', '[+0-9() -]{7,20}');
  await expect(form.getByRole('button', { name: /Send project enquiry/i })).toBeVisible();
});

test('mobile navigation can be opened and closed', async ({ page, isMobile }) => {
  test.skip(!isMobile, 'Mobile navigation check runs on the mobile project only');
  await page.goto('/');
  const toggle = page.getByRole('button', { name: 'Toggle navigation' });
  await expect(toggle).toBeVisible();
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'true');
  await expect(page.getByRole('navigation').getByRole('link', { name: /Live demo/i })).toBeVisible();
  await toggle.click();
  await expect(toggle).toHaveAttribute('aria-expanded', 'false');
});

test('workshop partner call-to-action reaches the partner enquiry form', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('link', { name: /Become a Fabrication Partner/i }).click();
  await expect(page.locator('#partner-enquiry')).toBeVisible();
  await expect(page.locator('#partner-enquiry input[name="businessName"]')).toBeVisible();
});

test('interactive demo changes stage and estimate', async ({ page }) => {
  const response = await page.goto('/demo');
  expect(response?.status()).toBe(200);
  await expect(page.getByRole('heading', { name: /One project/i })).toBeVisible();
  await expect(page.getByText('In production').first()).toBeVisible();
  await page.getByRole('button', { name: /Next demo stage/i }).click();
  await expect(page.getByText('Ready for delivery').first()).toBeVisible();

  await page.getByRole('tab', { name: 'Estimate' }).click();
  await page.getByLabel('Number of units').fill('3');
  await expect(page.getByText(/₹94,433/)).toBeVisible();
  await page.getByRole('tab', { name: 'Timeline' }).click();
  await expect(page.getByRole('heading', { name: 'Progress timeline' })).toBeVisible();
});
