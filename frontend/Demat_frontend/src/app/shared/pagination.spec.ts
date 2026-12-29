import { TestBed } from '@angular/core/testing';
import { paginer } from './pagination';
import { PaginationComponent } from './pagination.component';

describe('Pagination', () => {
  const monter = (total: number, page: number) => {
    const f = TestBed.createComponent(PaginationComponent);
    f.componentRef.setInput('position', paginer(Array.from({ length: total }), page));
    f.componentRef.setInput('nom', 'utilisateurs');
    f.detectChanges();
    return { f, el: f.nativeElement as HTMLElement };
  };

  it('ne montre rien tant que tout tient sur une page', () => {
    expect(monter(10, 1).el.querySelector('nav')).toBeNull();
  });

  it('indique la position et demande la page suivante', () => {
    const { f, el } = monter(23, 2);
    const demandes: number[] = [];
    f.componentInstance.aller.subscribe(n => demandes.push(n));
    expect(el.textContent).toContain('11 à 20 sur 23 utilisateurs');
    el.querySelectorAll('button').forEach(b => b.click());
    expect(demandes).toEqual([1, 3]);
  });

  it('bloque le bouton Suivant sur la dernière page', () => {
    const [precedent, suivant] = Array.from(monter(23, 3).el.querySelectorAll('button'));
    expect(precedent.disabled).toBe(false);
    expect(suivant.disabled).toBe(true);
  });
});
