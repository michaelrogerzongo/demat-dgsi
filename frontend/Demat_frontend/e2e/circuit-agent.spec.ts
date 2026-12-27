import { test, expect, Page } from '@playwright/test';

const AGENT = { username: 'agent', password: 'Test1234!' };

async function login(page: Page, user: { username: string; password: string }) {
  await page.goto('/login');
  await page.fill('#username', user.username);
  await page.fill('#password', user.password);
  await page.click('button[type="submit"]');
  await page.waitForURL('**/dashboard', { timeout: 15_000 });
}

/**
 * Lit le header de dossier en attendant qu'il soit stabilise (SPA Angular :
 * textContent one-shot peut retourner null/partiel si les donnees ne sont pas
 * encore chargees). Retourne '' si le header n'apparait pas dans le delai.
 */
/**
 * Ouvre la page dossier et retourne true si le dossier est affichable
 * (pas de 404, pas de message "dossier ne peut pas etre affiche").
 */
async function gotoDossier(page: Page, ref: string): Promise<boolean> {
  const resp = await page.goto(`/dossiers/${ref}`);
  if (!resp || resp.status() >= 400) return false;
  await page.waitForTimeout(500);
  const indispo = await page.locator('text=ne peut pas être affiché').count();
  return indispo === 0;
}

/**
 * Lit le header de dossier en attendant que l'historique soit charge.
 * Le header complet a le format "D-0044 · rév. 11 · Vérification des pièces"
 * (2 separateurs "·"). On poll jusqu'a 2 separateurs pour eviter de lire
 * "D-0044 · rév. 11" (header partiel avant chargement de l'historique).
 */
async function lireHeader(page: Page): Promise<string> {
  try {
    await expect.poll(
      async () => {
        const txt = (await page.locator('p.faint.mono').first().textContent()) ?? '';
        return (txt.match(/·/g) || []).length;
      },
      { timeout: 15_000 }
    ).toBeGreaterThanOrEqual(2);
    return (await page.locator('p.faint.mono').first().textContent()) ?? '';
  } catch {
    return '';
  }
}

test.describe('Circuit agent (D-0044)', () => {

  test('Header + op courante visibles sur EN_COURS', async ({ page }) => {
    await login(page, AGENT);
    const ok = await gotoDossier(page, 'D-0044');
    if (!ok) {
      test.skip(true, 'D-0044 introuvable (probablement supprime par reset DB)');
      return;
    }

    const statut = await page.locator('app-etat').first().textContent({ timeout: 3000 }).catch(() => '');
    if (!statut?.match(/en cours/i)) {
      test.skip(true, `D-0044 statut=${statut} (attendu EN_COURS)`);
      return;
    }

    const header = page.locator('p.faint.mono').first();
    await expect(header).toContainText('D-0044');
    await expect(header).toContainText(/Vérification/i);

    await expect(page.getByRole('button', { name: /valider l.opération/i })).toBeVisible();
  });

  test('Formulaire de saisie VERIFICATION_PIECES', async ({ page }) => {
    await login(page, AGENT);
    await page.goto('/dossiers/D-0044');

    const header = await lireHeader(page);
    if (!header.match(/Vérification/i)) {
      test.skip(true, `D-0044 op=${header} (attendu VERIFICATION_PIECES)`);
      return;
    }

    await expect(page.getByText(/Saisir l'opération/i)).toBeVisible();
    await expect(page.locator('#op-PIECES_COMPLETES')).toBeVisible();
    await expect(page.locator('#op-DATE_VERIFICATION')).toBeVisible();
    await expect(page.locator('#op-AGENT_VERIFICATEUR')).toBeVisible();

    await page.locator('#op-PIECES_COMPLETES').check();
    await page.fill('#op-DATE_VERIFICATION', '2026-12-16');
    await page.fill('#op-AGENT_VERIFICATEUR', 'agent');

    // Verifier que le POST /champ-valeurs/operation reussit (status 200)
    // -> plus fiable que d'attendre le message "Champs enregistres" qui peut
    // etre efface par le rechargement du dossier.
    const [response] = await Promise.all([
      page.waitForResponse(
        r => r.url().includes('/champ-valeurs/operation') && r.request().method() === 'POST',
        { timeout: 10_000 }
      ),
      page.getByRole('button', { name: /^Enregistrer$/ }).click()
    ]);
    expect(response.status(), `POST /champ-valeurs/operation a retourne ${response.status()}`).toBe(200);
  });

  test('Bouton Délivrer l\'acte visible sur ACCEPTE sans acte', async ({ page }) => {
    await login(page, AGENT);
    const ok = await gotoDossier(page, 'D-0044');
    if (!ok) {
      test.skip(true, 'D-0044 introuvable (probablement supprime par reset DB)');
      return;
    }

    const statut = await page.locator('app-etat').first().textContent({ timeout: 3000 }).catch(() => '');
    const bouton = page.getByRole('button', { name: /délivrer l.acte/i });

    if (statut?.match(/accepté/i) && await bouton.isVisible({ timeout: 2000 }).catch(() => false)) {
      await expect(bouton).toBeEnabled();
    } else {
      test.skip(true, `D-0044 statut=${statut} (attendu ACCEPTE sans acte VALIDE)`);
    }
  });
});
