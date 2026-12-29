// =============================================================================
// Test de charge « figurine exclusive » (incrément 2, CA9.5) : la mise en vente d'une
// figurine Evil Ed en quantité limitée, commandée par tous les membres au même instant.
//
// Lancement : scripts/test-charge.sh exclusive  (voir tests/charge/README.md)
//
// 1. Préparation : le compte charge-gestionnaire crée la figurine (STOCK exemplaires,
//    2 par client au plus) et envoie sa photo.
// 2. Avant l'ouverture : les MEMBRES membres de test se connectent, étalés sur une minute
//    (la connexion n'est pas mesurée par les seuils : ils attendent la vente déjà connectés).
// 3. À l'ouverture, tous dans la même demi-seconde : fiche du produit, photo, commande
//    d'un exemplaire, puis suivi de la commande jusqu'à son statut final, comme le front.
// 4. Fin : le stock restant est relu.
//
// Attendu : exactement STOCK commandes confirmées, MEMBRES − STOCK refusées pour rupture,
// aucune sans réponse, et l'indicateur I4 respecté sur les appels de l'API.
// =============================================================================
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Gauge, Trend } from 'k6/metrics';
import {
  API, COMPTES, appel, autorisation, horodatage, jetonValide, ms, seuilsRespectes, valeur as stat,
} from './commun.js';

const MEMBRES = Number(__ENV.MEMBRES || COMPTES);
const STOCK = Number(__ENV.STOCK || 50);
const GESTIONNAIRE = 'charge-gestionnaire';
const ETALEMENT_CONNEXIONS_S = 60;
const OUVERTURE_APRES_S = ETALEMENT_CONNEXIONS_S + 20;
const SUIVI_MAX_S = 60;
const PHOTO = open('./figurine-exclusive.jpg', 'b');

if (MEMBRES > COMPTES) {
  // La limite par client est cumulée par compte : deux utilisateurs virtuels sur le même
  // compte fausseraient le décompte attendu
  throw new Error(`MEMBRES doit être inférieur ou égal à ${COMPTES} (un compte par membre)`);
}

const confirmees = new Counter('commandes_confirmees');
const refuseesRupture = new Counter('commandes_refusees_rupture');
const refuseesAutre = new Counter('commandes_refusees_autre_motif');
const sansStatutFinal = new Counter('commandes_sans_statut_final');
const nonPassees = new Counter('commandes_non_passees');
const dureeSaga = new Trend('duree_saga', true);
const attenteClient = new Trend('attente_client', true);
const stockFinal = new Gauge('stock_final');

export const options = {
  scenarios: {
    mise_en_vente: { executor: 'per-vu-iterations', vus: MEMBRES, iterations: 1, maxDuration: '5m' },
  },
  setupTimeout: '1m',
  thresholds: {
    // CA9.5 : ni survente, ni commande perdue
    commandes_confirmees: [`count==${Math.min(STOCK, MEMBRES)}`],
    commandes_refusees_rupture: [`count==${Math.max(0, MEMBRES - STOCK)}`],
    commandes_refusees_autre_motif: ['count==0'],
    commandes_sans_statut_final: ['count==0'],
    commandes_non_passees: ['count==0'],
    stock_final: [`value==${Math.max(0, STOCK - MEMBRES)}`],
    // Indicateur I4 sur les appels de l'API pendant la vente
    'http_req_duration{type:api}': ['p(95)<500'],
    'http_req_failed{type:api}': ['rate<0.01'],
    reponses_429: ['count==0'],
    // Affichés dans le résumé, sans seuil bloquant
    'http_req_duration{name:POST /commandes}': ['max>=0'],
    'http_req_duration{name:GET /catalogue/produits/{id}}': ['max>=0'],
    'http_req_duration{name:GET /catalogue/images/{id}}': ['max>=0'],
    'http_req_duration{name:GET /commandes/{id}}': ['max>=0'],
    'http_req_duration{type:connexion}': ['max>=0'],
    duree_saga: ['max>=0'],
    attente_client: ['max>=0'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'max'],
};

/** Préparation : la figurine est créée par le gestionnaire de test, avec sa photo. */
export async function setup() {
  if (!(await jetonValide(GESTIONNAIRE))) throw new Error(`Connexion impossible avec ${GESTIONNAIRE}`);
  const tags = { type: 'preparation' };
  const creation = http.post(`${API}/catalogue/produits`, JSON.stringify({
    nom: `Test de charge : figurine exclusive Evil Ed ${horodatage()}`,
    description: 'Figurine créée par le test de charge « figurine exclusive », supprimée à la fin de la campagne.',
    categorie: 'FIGURINES',
    prixCentimes: 8990,
    stock: STOCK,
    exclusif: true,
    limiteParClient: 2,
  }), { headers: { ...autorisation(), 'Content-Type': 'application/json' }, tags });
  if (creation.status !== 201) throw new Error(`Création de la figurine refusée : ${creation.status} ${creation.body}`);
  const produitId = creation.json('id');

  const photo = http.put(`${API}/catalogue/produits/${produitId}/image`,
    { image: http.file(PHOTO, 'figurine-exclusive.jpg', 'image/jpeg') },
    { headers: autorisation(), tags });
  if (photo.status !== 200) throw new Error(`Photo refusée : ${photo.status} ${photo.body}`);

  return { produitId, imageId: photo.json('imageId'), ouverture: Date.now() + OUVERTURE_APRES_S * 1000 };
}

export default async function ({ produitId, imageId, ouverture }) {
  [confirmees, refuseesRupture, refuseesAutre, sansStatutFinal, nonPassees].forEach((c) => c.add(0));

  // Connexions étalées avant l'ouverture, comme des clients qui attendent la vente
  sleep(((__VU - 1) * ETALEMENT_CONNEXIONS_S) / MEMBRES);
  if (!(await jetonValide())) {
    nonPassees.add(1);
    return;
  }
  // Ouverture de la vente : tout le monde clique dans la même demi-seconde
  sleep(Math.max(0, (ouverture - Date.now()) / 1000) + Math.random() * 0.5);

  appel('GET', `/catalogue/produits/${produitId}`, 'GET /catalogue/produits/{id}');
  appel('GET', `/catalogue/images/${imageId}`, 'GET /catalogue/images/{id}');

  const clic = Date.now();
  const passee = appel('POST', '/commandes', 'POST /commandes', { produitId, quantite: 1 });
  if (!check(passee, { 'commande enregistrée en attente': (r) => r.status === 202 && r.json('statut') === 'EN_ATTENTE' })) {
    nonPassees.add(1);
    return;
  }

  // Suivi de la commande jusqu'à la fin de la saga (le front interroge toutes les 2 s)
  const id = passee.json('id');
  for (let essai = 0; essai < SUIVI_MAX_S; essai++) {
    sleep(1);
    const suivi = appel('GET', `/commandes/${id}`, 'GET /commandes/{id}');
    if (suivi.status !== 200 || suivi.json('statut') === 'EN_ATTENTE') continue;

    const commande = suivi.json();
    attenteClient.add(Date.now() - clic);
    dureeSaga.add(Date.parse(commande.dateMiseAJour) - Date.parse(commande.dateCreation));
    if (commande.statut === 'CONFIRMEE') confirmees.add(1);
    else if (commande.motifRefus === 'RUPTURE') refuseesRupture.add(1);
    else refuseesAutre.add(1);
    return;
  }
  sansStatutFinal.add(1);
}

/** Fin : stock restant, lu comme un visiteur. */
export function teardown({ produitId }) {
  const produit = http.get(`${API}/catalogue/produits/${produitId}`, { tags: { type: 'preparation' } });
  if (check(produit, { 'stock relu': (r) => r.status === 200 })) stockFinal.add(produit.json('stock'));
}

/** Résumé : verdict à l'écran, détail complet en JSON pour le rapport. */
export function handleSummary(donnees) {
  const valeur = (nom, s) => stat(donnees, nom, s);
  const nombre = (nom) => valeur(nom, 'count') || 0;
  const lignes = [
    '',
    `Test de charge « figurine exclusive » : ${MEMBRES} membres, ${STOCK} exemplaires`,
    `  commandes confirmées                      : ${nombre('commandes_confirmees')}  (attendu : ${Math.min(STOCK, MEMBRES)})`,
    `  commandes refusées pour rupture           : ${nombre('commandes_refusees_rupture')}  (attendu : ${Math.max(0, MEMBRES - STOCK)})`,
    `  refusées pour un autre motif              : ${nombre('commandes_refusees_autre_motif')}`,
    `  sans statut final après ${SUIVI_MAX_S} s             : ${nombre('commandes_sans_statut_final')}`,
    `  non passées (connexion ou commande)       : ${nombre('commandes_non_passees')}`,
    `  stock final                               : ${valeur('stock_final', 'value') ?? '-'}  (attendu : ${Math.max(0, STOCK - MEMBRES)})`,
    `  p95 API                                   : ${ms(valeur('http_req_duration{type:api}', 'p(95)'))}  (seuil I4 : 500 ms)`,
    `  erreurs API                               : ${((valeur('http_req_failed{type:api}', 'rate') || 0) * 100).toFixed(2)} %  (seuil I4 : 1 %)`,
    `  réponses 429                              : ${nombre('reponses_429')}`,
    ...['POST /commandes', 'GET /catalogue/produits/{id}', 'GET /catalogue/images/{id}', 'GET /commandes/{id}']
      .map((nom) => `  p95 ${nom.padEnd(38)}: ${ms(valeur(`http_req_duration{name:${nom}}`, 'p(95)'))}`),
    `  saga (création → statut final) p95 / max  : ${ms(valeur('duree_saga', 'p(95)'))} / ${ms(valeur('duree_saga', 'max'))}`,
    `  attente du client (clic → statut) p95     : ${ms(valeur('attente_client', 'p(95)'))}`,
    `  p95 connexion Keycloak (avant la vente)   : ${ms(valeur('http_req_duration{type:connexion}', 'p(95)'))}`,
    `  verdict                                   : ${seuilsRespectes(donnees) ? 'seuils respectés' : 'SEUILS DÉPASSÉS'}`,
    '',
  ];
  return {
    stdout: lignes.join('\n'),
    [`/resultats/exclusive-${horodatage()}.json`]: JSON.stringify(donnees, null, 2),
  };
}
