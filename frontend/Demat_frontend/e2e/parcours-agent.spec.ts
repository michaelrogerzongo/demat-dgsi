import { test, expect } from '@playwright/test';

const AGENT = { username: 'agent', password: 'Test1234!' };

async function login(page: any, user: { username: string; password: string }) {
  await page.goto('/login');
  await page.fill('#username', user.username);
  await page.fill('#password', user.password);
  await page.click('button[type="submit"]');
  await page.waitForURL('**/dashboard', { timeout: 15_000 });
}

test('Agent : traiter un dossier SOUMIS', async ({ page }) => {
  await login(page, AGENT);

  // Aller sur la file d'attente
  await page.goto('/agent/queue');
  await expect(page.locator('h1')).toContainText(/mes dossiers/i);

  // S'il y a des dossiers SOUMIS, en ouvrir un
  const dossiers = page.locator('a[href*="/agent/dossier/"]');
  const count = await dossiers.count();
  if (count === 0) {
    test.skip(true, 'Aucun dossier SOUMIS à traiter');
    return;
  }

  await dossiers.first().click();
  await page.waitForURL(/\/agent\/dossier\/D-\d+/);
  await expect(page.locator('h1')).not.toBeEmpty();
});
