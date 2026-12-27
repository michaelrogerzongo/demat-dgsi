/** « 61 », « d61 » ou « D-0061 » désignent le même dossier. */
export function numeroDossier(saisie: string): string {
  const propre = saisie.trim().toUpperCase();
  const m = /^D?[-\s]*(\d+)$/.exec(propre);
  return m ? 'D-' + m[1].padStart(4, '0') : propre;
}
