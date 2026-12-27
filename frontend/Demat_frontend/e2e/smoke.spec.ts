import { test, expect } from '@playwright/test';

const CITOYEN = { username: 'citoyen', password: 'Test1234!' };
const AGENT = { username: 'agent', password: 'Test1234!' };
const ADMIN = { username: 'admin', password: 'Test1234!' };

async function login(page: any, user: { username: string; password: string }) {
  await page.goto('/login');
  await page.fill('#username', user.username);
  await page.fill('#password', user.password);
  await page.click('button[type="submit"]');
  await page.waitForURL('**/dashboard', { timeout: 15_000 });
}

test.describe('Smoke', () => {
  test('page de login accessible', async ({ page }) => {
    await page.goto('/login');
    // Le h1 de la page login contient le branding DGSI (pas "connexion").
    // On verifie plutot la presence du formulaire de connexion.
    await expect(page.locator('#username')).toBeVisible();
    await expect(page.locator('#password')).toBeVisible();
    await expect(page.locator('button[type="submit"]')).toBeVisible();
  });

  test('login citoyen -> dashboard', async ({ page }) => {
    await login(page, CITOYEN);
    await expect(page).toHaveURL(/\/dashboard/);
  });

  test('login agent -> dashboard + menu Mes dossiers', async ({ page }) => {
    await login(page, AGENT);
    await expect(page.getByRole('link', { name: 'Mes dossiers', exact: true })).toBeVisible();
  });

  test('login admin -> menu Administration', async ({ page }) => {
    await login(page, ADMIN);
    await expect(page.getByText('Procédures', { exact: false }).first()).toBeVisible();
  });
});
