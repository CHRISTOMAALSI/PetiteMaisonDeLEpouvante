import { HttpErrorResponse } from '@angular/common/http';

import { traduireErreur } from './erreurs';

describe('traduireErreur', () => {
  const erreur = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

  it('reprend le message de chaque champ en erreur (réponse 400 au format RFC 9457)', () => {
    const resultat = traduireErreur(
      erreur(400, { detail: 'Requête invalide', erreurs: { titre: 'ne doit pas contenir de coordonnées' } }),
    );

    expect(resultat.message).toContain('à corriger');
    expect(resultat.champs).toEqual({ titre: 'ne doit pas contenir de coordonnées' });
  });

  it.each([
    [0, 'injoignable'],
    [401, 'reconnectez-vous'],
    [403, 'droits'],
    [404, "n'existe pas"],
    [429, 'patientez'],
    [500, 'Réessayez plus tard'],
  ])('traduit le statut %i en message compréhensible', (status, attendu) => {
    const resultat = traduireErreur(erreur(status));

    expect(resultat.message).toContain(attendu);
    expect(resultat.champs).toEqual({});
  });

  it('ne réaffiche jamais le détail technique du serveur', () => {
    const resultat = traduireErreur(erreur(500, { detail: 'NullPointerException at ...' }));

    expect(resultat.message).not.toContain('NullPointer');
  });

  it('gère une erreur qui ne vient pas du réseau', () => {
    expect(traduireErreur(new Error('boum')).message).toContain('inattendue');
  });
});
