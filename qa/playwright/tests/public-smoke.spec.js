import { test, expect } from '@playwright/test';

test('public homepage responds successfully', async ({ page }) => {
  const response = await page.goto('/');
  expect(response, 'homepage should return an HTTP response').not.toBeNull();
  expect(response.status()).toBe(200);
  await expect(page).toHaveTitle(/.+/);
});

test('login page route responds successfully', async ({ page }) => {
  const response = await page.goto('/login.html');
  expect(response, 'login route should return an HTTP response').not.toBeNull();
  expect(response.status()).toBe(200);
  await expect(page.locator('body')).not.toBeEmpty();
});
