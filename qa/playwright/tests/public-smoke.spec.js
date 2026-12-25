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

test('customer portal loads its sign-in and registration forms', async ({ page }) => {
  const response = await page.goto('/customer.html');
  expect(response, 'customer portal should return an HTTP response').not.toBeNull();
  expect(response.status()).toBe(200);
  await expect(page).toHaveTitle(/Customer Portal/i);
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  await expect(page.locator('#loginForm input[name="email"]')).toBeVisible();
  await expect(page.locator('#loginForm input[name="password"]')).toBeVisible();

  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.locator('#registerForm')).toBeVisible();
  await expect(page.locator('#registerForm input[name="fullName"]')).toBeVisible();
  await expect(page.locator('#registerForm input[name="phone"]')).toBeVisible();
});

test('customer portal JavaScript asset is served successfully', async ({ request }) => {
  const response = await request.get('/customer.js');
  expect(response.status()).toBe(200);
  expect(response.headers()['content-type']).toContain('javascript');
});

test('private customer API endpoints reject anonymous requests', async ({ request }) => {
  const privateEndpoints = [
    '/api/customer/me',
    '/api/customer/enquiries',
    '/api/customer/projects',
    '/api/customer/quotations',
    '/api/customer/payments',
    '/api/customer/feedback',
    '/api/customer/projects/0/updates',
    '/api/customer/quotations/0/pdf'
  ];

  for (const endpoint of privateEndpoints) {
    const response = await request.get(endpoint);
    expect(
      response.status(),
      `anonymous access to ${endpoint} should be rejected`
    ).toBe(401);
  }
});
