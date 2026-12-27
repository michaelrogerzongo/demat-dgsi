import { numeroDossier } from './numero';

describe('numeroDossier', () => {
  it('accepte le numéro écrit de plusieurs façons', () => {
    expect(['61', 'd61', ' D-0061 ', 'd 0061'].map(numeroDossier)).toEqual(Array(4).fill('D-0061'));
    expect(numeroDossier('D-12345')).toBe('D-12345');
  });

  it('laisse le reste tel quel', () => {
    expect(numeroDossier('abc')).toBe('ABC');
    expect(numeroDossier('  ')).toBe('');
  });
});
