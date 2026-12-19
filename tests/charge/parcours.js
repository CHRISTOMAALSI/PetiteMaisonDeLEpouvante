// =============================================================================
// Test de charge (indicateur I4) : consultation des annonces (US1) et publication (US2)
// par des membres connectés, sur le cluster Kubernetes.
//
// Lancement : scripts/test-charge.sh [charge|montee|rupture]  (voir tests/charge/README.md)
//
// Chaque utilisateur virtuel est un membre (charge-001 à charge-200) qui se connecte par
// le vrai parcours du front : page de connexion Keycloak, code d'autorisation, PKCE.
// Au-delà de 200 utilisateurs virtuels, un compte sert à plusieurs utilisateurs virtuels,
// comme un membre connecté sur plusieurs appareils.
// =============================================================================
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';
import encoding from 'k6/encoding';

const FRONT = 'https://petitemaison.local';
const API = 'https://api.petitemaison.local/api';
const REALM = 'https://auth.petitemaison.local/realms/petitemaison/protocol/openid-connect';
const CLIENT = 'petitemaison-front';
const COMPTES = 200;
const MOT_DE_PASSE = __ENV.MOT_DE_PASSE;
const PROFIL = __ENV.PROFIL || 'charge';

// Seuils de l'indicateur I4, appliqués aux appels de l'API (pas à la connexion Keycloak).
// Erreur = toute réponse hors 2xx/3xx, plus stricte que I4 (5xx et délais dépassés).
const SEUILS = {
  'http_req_duration{type:api}': ['p(95)<500'],
  'http_req_failed{type:api}': ['rate<0.01'],
  // Aucune limitation de débit attendue : chaque membre reste sous 10 requêtes/s
  reponses_429: ['count==0'],
  // Affichés dans le résumé, sans seuil bloquant
  'http_reqs{type:api}': ['count>=0'],
  'http_req_duration{type:connexion}': ['max>=0'],
  'http_req_duration{name:GET /troc/annonces}': ['max>=0'],
  'http_req_duration{name:GET /troc/annonces/{id}}': ['max>=0'],
  'http_req_duration{name:POST /troc/annonces}': ['max>=0'],
  'http_req_duration{name:GET /notifications/mes-notifications}': ['max>=0'],
};

// Profils : des utilisateurs qui marquent des pauses de 1 à 3 s, comme des humains,
// sauf « rupture » qui enchaîne les parcours sans pause à un débit croissant
const PROFILS = {
  // I4 : 50 membres simultanés pendant 4 minutes
  charge: {
    executor: 'ramping-vus', startVUs: 0, gracefulRampDown: '30s',
    stages: [{ duration: '1m', target: 50 }, { duration: '4m', target: 50 }, { duration: '30s', target: 0 }],
  },
  // Montée en charge réaliste : paliers de 1 minute à 50, 100, 150 et 200 membres
  montee: {
    executor: 'ramping-vus', startVUs: 0, gracefulRampDown: '30s',
    stages: [
      { duration: '1m', target: 50 }, { duration: '1m', target: 50 },
      { duration: '1m', target: 100 }, { duration: '1m', target: 100 },
      { duration: '1m', target: 150 }, { duration: '1m', target: 150 },
      { duration: '1m', target: 200 }, { duration: '1m', target: 200 },
      { duration: '30s', target: 0 },
    ],
  },
  // Point de rupture : parcours (environ 3 requêtes chacun) lancés à un débit imposé,
  // de 10 à 300 par seconde (environ 1 000 requêtes/s), jusqu'à ce que le système décroche
  rupture: {
    executor: 'ramping-arrival-rate', startRate: 10, timeUnit: '1s',
    preAllocatedVUs: 200, maxVUs: 600,
    stages: [
      { duration: '1m', target: 50 }, { duration: '1m', target: 50 },
      { duration: '1m', target: 100 }, { duration: '1m', target: 100 },
      { duration: '1m', target: 200 }, { duration: '1m', target: 200 },
      { duration: '1m', target: 300 }, { duration: '1m', target: 300 },
    ],
  },
};
const AVEC_PAUSES = PROFIL !== 'rupture';

export const options = {
  scenarios: { membres: PROFILS[PROFIL] },
  thresholds: SEUILS,
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'max'],
};

const reponses429 = new Counter('reponses_429');

// État propre à chaque utilisateur virtuel
let session = null; // { acces, renouvellement, expiration }
let abonne = false;

const aleatoire = (octets) => {
  const tableau = new Uint8Array(octets);
  crypto.getRandomValues(tableau);
  return encoding.b64encode(tableau.buffer, 'rawurl');
};
const pause = () => AVEC_PAUSES && sleep(1 + Math.random() * 2); // 1 à 3 s, comme un humain
const pseudo = () => `charge-${String(((__VU - 1) % COMPTES) + 1).padStart(3, '0')}`;

/** Connexion par le parcours du front : code d'autorisation avec PKCE. */
async function connexion() {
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

  const formulaire = http.post(action, { username: pseudo(), password: MOT_DE_PASSE, credentialId: '' },
    { redirects: 0, tags: { ...tags, name: 'connexion : identifiants' } });
  const code = /[?&]code=([^&]+)/.exec(formulaire.headers.Location || '')?.[1];
  if (!check(formulaire, { 'identifiants acceptés': () => Boolean(code) })) return false;

  return obtenirJetons({ grant_type: 'authorization_code', code, redirect_uri: retour, code_verifier: verificateur },
    'connexion : jetons');
}

function obtenirJetons(corps, nom) {
  const reponse = http.post(`${REALM}/token`, { client_id: CLIENT, ...corps }, { tags: { type: 'connexion', name: nom } });
  if (!check(reponse, { 'jetons obtenus': (r) => r.status === 200 })) return false;
  const jetons = reponse.json();
  session = {
    acces: jetons.access_token,
    renouvellement: jetons.refresh_token,
    expiration: Date.now() + jetons.expires_in * 1000,
  };
  return true;
}

/** Jeton d'accès valide : renouvelé 30 s avant son expiration (il dure 5 minutes). */
async function jetonValide() {
  if (session && Date.now() < session.expiration - 30_000) return true;
  if (session && obtenirJetons({ grant_type: 'refresh_token', refresh_token: session.renouvellement },
    'connexion : renouvellement')) return true;
  session = null;
  return connexion();
}

function appel(methode, chemin, nom, corps = null) {
  const parametres = {
    headers: { Authorization: `Bearer ${session.acces}`, 'Content-Type': 'application/json' },
    tags: { type: 'api', name: nom },
  };
  const reponse = http.request(methode, `${API}${chemin}`, corps && JSON.stringify(corps), parametres);
  if (reponse.status === 429) reponses429.add(1);
  check(reponse, { [`${nom} : succès`]: (r) => r.status >= 200 && r.status < 300 });
  return reponse;
}

export default async function () {
  if (!(await jetonValide())) {
    sleep(5);
    return;
  }
  if (!abonne) {
    // Abonnement à la catégorie des annonces de test : chaque publication produit des
    // notifications (chemin asynchrone par Kafka)
    appel('PUT', '/notifications/centres-interet', 'PUT /notifications/centres-interet', { categories: ['FANZINES'] });
    abonne = true;
  }

  // US1 : liste des annonces, parfois filtrée, puis détail de l'une d'elles
  const filtre = Math.random() < 0.5 ? '?categorie=FANZINES' : '';
  const liste = appel('GET', `/troc/annonces${filtre}`, 'GET /troc/annonces');
  pause();
  const annonces = liste.status === 200 ? liste.json('contenu') || [] : [];
  if (annonces.length > 0) {
    const annonce = annonces[Math.floor(Math.random() * annonces.length)];
    appel('GET', `/troc/annonces/${annonce.id}`, 'GET /troc/annonces/{id}');
    pause();
  }

  // US5 : notifications du membre
  appel('GET', '/notifications/mes-notifications', 'GET /notifications/mes-notifications');
  pause();

  // US2 : publication, une fois sur cinq
  if (Math.random() < 0.2) {
    appel('POST', '/troc/annonces', 'POST /troc/annonces', {
      titre: `Test de charge : fanzine de ${pseudo()}`,
      description: 'Annonce créée par le test de charge, supprimée à la fin de la campagne.',
      categorie: 'FANZINES',
      type: 'DON',
    });
    pause();
  }
}

/** Résumé : verdict I4 à l'écran, détail complet en JSON pour le rapport. */
export function handleSummary(donnees) {
  const m = donnees.metrics;
  const valeur = (nom, stat) => m[nom]?.values?.[stat];
  const ms = (v) => (v === undefined ? '-' : `${Math.round(v)} ms`);
  const seuilsOk = Object.entries(m).every(([, metrique]) =>
    Object.values(metrique.thresholds || {}).every((t) => t.ok));
  const lignes = [
    '',
    `Test de charge, profil « ${PROFIL} »`,
    `  requêtes API                              : ${valeur('http_reqs{type:api}', 'count')}`,
    `  p95 API                                   : ${ms(valeur('http_req_duration{type:api}', 'p(95)'))}  (seuil I4 : 500 ms)`,
    `  erreurs API                               : ${((valeur('http_req_failed{type:api}', 'rate') || 0) * 100).toFixed(2)} %  (seuil I4 : 1 %)`,
    `  réponses 429                              : ${valeur('reponses_429', 'count') || 0}`,
    `  p95 connexion Keycloak                    : ${ms(valeur('http_req_duration{type:connexion}', 'p(95)'))}`,
    ...['GET /troc/annonces', 'GET /troc/annonces/{id}', 'POST /troc/annonces', 'GET /notifications/mes-notifications']
      .map((nom) => `  p95 ${nom.padEnd(38)}: ${ms(valeur(`http_req_duration{name:${nom}}`, 'p(95)'))}`),
    `  utilisateurs virtuels max                 : ${valeur('vus_max', 'max')}`,
    `  verdict                                   : ${seuilsOk ? 'seuils respectés' : 'SEUILS DÉPASSÉS'}`,
    '',
  ];
  const horodatage = new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-');
  return {
    stdout: lignes.join('\n'),
    [`/resultats/${PROFIL}-${horodatage}.json`]: JSON.stringify(donnees, null, 2),
  };
}
