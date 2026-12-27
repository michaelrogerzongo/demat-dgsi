import { TestBed } from '@angular/core/testing';
import { PanneauVariablesComponent } from './panneau-variables.component';

describe('PanneauVariablesComponent', () => {
  const groupes = [
    { categorie: 'Soumission', variables: [{ code: 'NOM', libelle: 'Nom' }] },
    { categorie: 'Dépôt', variables: [{ code: 'QUARTIER', libelle: 'Quartier' }] }
  ];

  function creer(actif: boolean) {
    const fixture = TestBed.createComponent(PanneauVariablesComponent);
    fixture.componentRef.setInput('groupes', groupes);
    fixture.componentRef.setInput('actif', actif);
    fixture.componentRef.setInput('raisonInactif', 'Le modèle est ouvert en lecture seule.');
    fixture.componentRef.setInput('analyse', { connues: [groupes[0].variables[0]], inconnues: ['nom_pere'] });
    fixture.detectChanges();
    return fixture;
  }

  it('affiche les variables par catégorie, et un clic envoie la balise à insérer', () => {
    const fixture = creer(true);
    const el: HTMLElement = fixture.nativeElement;
    expect([...el.querySelectorAll('h3')].map(h => h.textContent?.trim())).toEqual(['Soumission', 'Dépôt']);

    const inseres: string[] = [];
    fixture.componentInstance.inserer.subscribe(t => inseres.push(t));
    (el.querySelector('[data-code="QUARTIER"]') as HTMLButtonElement).click();
    expect(inseres).toEqual(['{QUARTIER}']);
  });

  it('au glisser, la carte porte la balise en texte', () => {
    const fixture = creer(true);
    let glisse = false;
    fixture.componentInstance.glisser.subscribe(v => glisse = v);
    const donnees = new Map<string, string>();
    const evenement = { dataTransfer: { setData: (t: string, v: string) => donnees.set(t, v), effectAllowed: '' } } as unknown as DragEvent;

    fixture.componentInstance.commencer(evenement, groupes[1].variables[0]);

    expect(donnees.get('text/plain')).toBe('{QUARTIER}');
    expect(glisse).toBe(true);
  });

  it('inactif : les cartes sont désactivées et la raison est affichée', () => {
    const el: HTMLElement = creer(false).nativeElement;
    const boutons = [...el.querySelectorAll<HTMLButtonElement>('button.variable')];
    expect(boutons.every(b => b.disabled)).toBe(true);
    expect(el.textContent).toContain('Le modèle est ouvert en lecture seule.');
  });

  it('signale en rouge les variables inconnues du modèle', () => {
    const el: HTMLElement = creer(true).nativeElement;
    expect(el.querySelector('.inconnue')?.textContent).toContain('{nom_pere}');
  });

  it('filtre la liste', () => {
    const fixture = creer(true);
    fixture.componentInstance.filtre.set('quart');
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    expect([...el.querySelectorAll('h3')].map(h => h.textContent?.trim())).toEqual(['Dépôt']);
  });

  it('sans procédure, aucune variable : seulement le message', () => {
    const fixture = creer(true);
    fixture.componentRef.setInput('sansVariables', 'Ouvrez ce modèle depuis sa procédure pour insérer ses champs.');
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelectorAll('button.variable').length).toBe(0);
    expect(el.querySelector('input[type=search]')).toBeNull();
    expect(el.textContent).toContain('Ouvrez ce modèle depuis sa procédure');
  });
});
