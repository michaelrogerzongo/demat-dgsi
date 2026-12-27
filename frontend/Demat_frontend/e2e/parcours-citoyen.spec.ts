import { test, expect } from '@playwright/test';

const CITOYEN = { username: 'citoyen', password: 'Test1234!' };

async function login(page: any, user: { username: string; password: string }) {
  await page.goto('/login');
  await page.fill('#username', user.username);
  await page.fill('#password', user.password);
  await page.click('button[type="submit"]');
  await page.waitForURL('**/dashboard', { timeout: 15_000 });
}

test('Citoyen : créer un dossier Casier judiciaire complet', async ({ page }) => {
  await login(page, CITOYEN);

  await page.goto('/dossiers/nouveau');
  await expect(page.locator('h1')).toContainText('Nouvelle demande');

  await page.selectOption('#procedure', 'CASIER_JUD');
  await expect(page.getByText('Informations à renseigner')).toBeVisible({ timeout: 10_000 });

  // Champs du formulaire principal (nom + email usager)
  await page.fill('#nom', 'TestE2E Citoyen');
  await page.fill('#email', 'test.e2e@example.bf');

  // Remplir les champs obligatoires
  await page.fill('#champ-TYPE_DEMANDEUR', 'PHYSIQUE').catch(() => {});
  await page.selectOption('#champ-TYPE_DEMANDEUR', 'PHYSIQUE');

  await page.fill('#champ-NOM', 'Test');
  await page.fill('#champ-PRENOMS', 'Citoyen');
  await page.fill('#champ-DATE_NAISSANCE', '1990-01-01');
  await page.fill('#champ-LIEU_NAISSANCE', 'Ouagadougou');
  await page.selectOption('#champ-NATIONALITE', 'BURKINABE');
  await page.fill('#champ-NUM_PIECE_IDENTITE', 'B1234567');
  await page.selectOption('#champ-TYPE_BULLETIN', 'B3');
  await page.fill('#champ-EMAIL', 'test.e2e@example.bf');

  // Cliquer sur "Vérifier et créer"
  await page.getByRole('button', { name: /vérifier et créer/i }).click();
  await page.waitForTimeout(500);

  // Diagnostic : si le formulaire est invalide, remonter les erreurs
  const nbErreurs = await page.locator('.error').count();
  if (nbErreurs > 0) {
    const messages = await page.locator('.error').allTextContents();
    throw new Error(`Validation échouée (${nbErreurs} erreurs) : ${messages.join(' | ')}`);
  }

  // Attendre le modal de confirmation
  await expect(page.getByText('Confirmez votre demande')).toBeVisible({ timeout: 5_000 });

  // Confirmer
  await page.getByRole('button', { name: /confirmer et créer/i }).click();

  // Attendre la redirection vers le detail, avec diagnostic si echec
  try {
    await page.waitForURL(/\/dossiers\/D-\d+/, { timeout: 15_000 });
  } catch (e) {
    // Diagnostic : recuperer l'URL, les erreurs affichees, et les champs visibles
    const url = page.url();
    const erreurs = await page.locator('.alert-error, .alert-danger, .error').allTextContents().catch(() => []);
    const titre = await page.locator('h1').textContent().catch(() => '');
    const champsVisibles = await page.locator('#champ-NOM, #champ-PRENOMS').count().catch(() => 0);
    const modalVisible = await page.locator('.modal-backdrop').count().catch(() => 0);
    throw new Error(
      `Echec creation dossier. URL=${url}. Titre="${titre}". ` +
      `Erreurs=${JSON.stringify(erreurs)}. ` +
      `Champs formulaire visibles=${champsVisibles}. Modal visible=${modalVisible}.`
    );
  }
  await expect(page.locator('h1')).not.toBeEmpty();
});
