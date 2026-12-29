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
import { sleep } from 'k6';
import {
  appel, horodatage, jetonValide, ms, pseudoMembre, seuilsRespectes, valeur as stat,
} from './commun.js';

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

// État propre à chaque utilisateur virtuel
let abonne = false;

const pause = () => AVEC_PAUSES && sleep(1 + Math.random() * 2); // 1 à 3 s, comme un humain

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
      titre: `Test de charge : fanzine de ${pseudoMembre()}`,
      description: 'Annonce créée par le test de charge, supprimée à la fin de la campagne.',
      categorie: 'FANZINES',
      type: 'DON',
    });
    pause();
  }
}

/** Résumé : verdict I4 à l'écran, détail complet en JSON pour le rapport. */
export function handleSummary(donnees) {
  const valeur = (nom, s) => stat(donnees, nom, s);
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
    `  verdict                                   : ${seuilsRespectes(donnees) ? 'seuils respectés' : 'SEUILS DÉPASSÉS'}`,
    '',
  ];
  return {
    stdout: lignes.join('\n'),
    [`/resultats/${PROFIL}-${horodatage()}.json`]: JSON.stringify(donnees, null, 2),
  };
}
