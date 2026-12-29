// =============================================================================
// Éléments communs aux scénarios k6 : adresses du cluster, connexion des comptes de test
// par le vrai parcours du front (page de connexion Keycloak, code d'autorisation, PKCE)
// et appels authentifiés de l'API.
// =============================================================================
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import encoding from 'k6/encoding';

export const FRONT = 'https://petitemaison.local';
export const API = 'https://api.petitemaison.local/api';
const REALM = 'https://auth.petitemaison.local/realms/petitemaison/protocol/openid-connect';
const CLIENT = 'petitemaison-front';
export const COMPTES = 200;
const MOT_DE_PASSE = __ENV.MOT_DE_PASSE;

export const reponses429 = new Counter('reponses_429');

// État propre à chaque utilisateur virtuel (chaque utilisateur virtuel a sa copie du module)
let session = null; // { pseudo, acces, renouvellement, expiration }

const aleatoire = (octets) => {
  const tableau = new Uint8Array(octets);
  crypto.getRandomValues(tableau);
  return encoding.b64encode(tableau.buffer, 'rawurl');
};

/** Compte de test de l'utilisateur virtuel : charge-001 à charge-200, réutilisés au-delà. */
export const pseudoMembre = () => `charge-${String(((__VU - 1) % COMPTES) + 1).padStart(3, '0')}`;

/** Connexion par le parcours du front : code d'autorisation avec PKCE. */
async function connexion(pseudo) {
  const verificateur = aleatoire(32);
  const empreinte = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verificateur));
  const retour = `${FRONT}/`;
  const tags = { type: 'connexion' };

  const page = http.get(`${REALM}/auth?client_id=${CLIENT}&response_type=code&scope=openid`
    + `&redirect_uri=${encodeURIComponent(retour)}&state=${aleatoire(16)}`
    + `&code_challenge=${encoding.b64encode(empreinte, 'rawurl')}&code_challenge_method=S256`,
  { tags: { ...tags, name: 'connexion : page' } });
  const action = page.html().find('#kc-form-login').attr('action');
  if (!check(page, { 'page de connexion affichée': () => Boolean(action) })) return false;

  const formulaire = http.post(action, { username: pseudo, password: MOT_DE_PASSE, credentialId: '' },
    { redirects: 0, tags: { ...tags, name: 'connexion : identifiants' } });
  const code = /[?&]code=([^&]+)/.exec(formulaire.headers.Location || '')?.[1];
  if (!check(formulaire, { 'identifiants acceptés': () => Boolean(code) })) return false;

  return obtenirJetons(pseudo, { grant_type: 'authorization_code', code, redirect_uri: retour, code_verifier: verificateur },
    'connexion : jetons');
}

function obtenirJetons(pseudo, corps, nom) {
  const reponse = http.post(`${REALM}/token`, { client_id: CLIENT, ...corps }, { tags: { type: 'connexion', name: nom } });
  if (!check(reponse, { 'jetons obtenus': (r) => r.status === 200 })) return false;
  const jetons = reponse.json();
  session = {
    pseudo,
    acces: jetons.access_token,
    renouvellement: jetons.refresh_token,
    expiration: Date.now() + jetons.expires_in * 1000,
  };
  return true;
}

/** Jeton d'accès valide pour ce compte : renouvelé 30 s avant son expiration (il dure 5 minutes). */
export async function jetonValide(pseudo = pseudoMembre()) {
  if (session?.pseudo === pseudo && Date.now() < session.expiration - 30_000) return true;
  if (session?.pseudo === pseudo && obtenirJetons(pseudo,
    { grant_type: 'refresh_token', refresh_token: session.renouvellement }, 'connexion : renouvellement')) return true;
  session = null;
  return connexion(pseudo);
}

/** En-tête d'autorisation de la session en cours. */
export const autorisation = () => ({ Authorization: `Bearer ${session.acces}` });

/** Appel JSON de l'API, compté comme « api » ; succès attendu : réponse 2xx. */
export function appel(methode, chemin, nom, corps = null) {
  const parametres = {
    headers: { ...autorisation(), 'Content-Type': 'application/json' },
    tags: { type: 'api', name: nom },
  };
  const reponse = http.request(methode, `${API}${chemin}`, corps && JSON.stringify(corps), parametres);
  if (reponse.status === 429) reponses429.add(1);
  check(reponse, { [`${nom} : succès`]: (r) => r.status >= 200 && r.status < 300 });
  return reponse;
}

/** Valeur d'une statistique du résumé k6, et mise en forme en millisecondes. */
export const valeur = (donnees, nom, stat) => donnees.metrics[nom]?.values?.[stat];
export const ms = (v) => (v === undefined ? '-' : `${Math.round(v)} ms`);
export const seuilsRespectes = (donnees) => Object.values(donnees.metrics).every((metrique) =>
  Object.values(metrique.thresholds || {}).every((t) => t.ok));
export const horodatage = () => new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-');
