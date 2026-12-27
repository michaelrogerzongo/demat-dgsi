import { test, expect } from '@playwright/test';

test('Accueil public : démarches visibles, puis connexion pour faire la demande', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toContainText(/démarches administratives/i);
  await expect(page.getByRole('button', { name: 'Se connecter' })).toBeVisible();

  const demander = page.getByRole('link', { name: /^Faire la demande/ }).first();
  await expect(demander).toBeVisible();
  const cible = await demander.getAttribute('href');

  await demander.click();
  await page.waitForSelector('#username');
  await page.fill('#username', 'citoyen');
  await page.fill('#password', 'Test1234!');
  await page.press('#password', 'Enter');

  // La personne arrive directement sur le formulaire de la démarche choisie.
  await page.waitForURL(u => u.pathname + u.search === cible);
  await expect(page.locator('app-dossier-form')).toBeVisible();
});

test('Une page protégée demande la connexion', async ({ page }) => {
  await page.goto('/dossiers');
  await expect(page.locator('#username')).toBeVisible();
});

test('Suivi public : un numéro inconnu est signalé sans demander de connexion', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('Numéro du dossier').fill('999999');
  await page.getByRole('button', { name: 'Suivre', exact: true }).click();
  await page.waitForURL('**/suivi/D-999999');
  await expect(page.getByRole('alert')).toContainText(/aucun dossier/i);
});
