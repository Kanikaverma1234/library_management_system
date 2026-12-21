
import { test, expect } from '@playwright/test';

test('Supreme Library application opens successfully', async ({ page }) => {
  await page.goto('/');

  // Check that the application is visible.
  await expect(page.locator('body')).toBeVisible();

  // Check that the application displays its name.
  await expect(page.locator('body')).toContainText(/Supreme Library/i);
});



test('Staff login page opens successfully', async ({ page }) => {
  await page.goto('/');

  // Find Staff login specifically in the top navigation.
  await page
    .getByRole('navigation', { name: 'Sign in' })
    .getByRole('link', { name: 'Staff login' })
    .click();

  // Verify that the login page opens.
  await expect(page).toHaveURL(/#\/login/);

  await expect(page.locator('body')).toBeVisible();
});



