import { Motif } from '../../shared/illustration/illustration';

/**
 * US14 : actualités et articles de fond, accessibles à tout internaute (épopée E6).
 * Pour le prototype, les articles sont écrits dans le front : un service éditorial avec back-office
 * n'apporterait rien de plus à la démonstration (décision du 29/12/2026, voir le backlog).
 */
export type Rubrique = 'Actualité' | 'Dossier' | 'Conseils';

export interface Section {
  intertitre?: string;
  paragraphes: string[];
}

export interface Article {
  /** Identifiant lisible, utilisé dans l'adresse : /articles/{slug} */
  slug: string;
  titre: string;
  rubrique: Rubrique;
  /** Date de parution, au format AAAA-MM-JJ */
  date: string;
  auteur: string;
  /** Chapeau : résumé affiché dans les listes et en tête de l'article */
  chapo: string;
  motif: Motif;
  corps: Section[];
}

/** Articles du plus récent au plus ancien */
export const ARTICLES: Article[] = [
  {
    slug: 'petit-festival-cinquieme-edition',
    titre: "Le Petit Festival de l'Épouvante fête sa cinquième édition",
    rubrique: 'Actualité',
    date: '2026-12-15',
    auteur: 'La rédaction',
    chapo:
      'Projections, masterclasses, tournois de jeux de plateau et ventes exclusives : retour sur cinq années de frissons partagés.',
    motif: 'pellicule',
    corps: [
      {
        paragraphes: [
          "Il y a cinq ans, nous avions loué une petite salle, installé un projecteur et croisé les doigts. Cette année, le Petit Festival de l'Épouvante a accueilli plus de monde que jamais, venu de toute la France et même d'outre-Manche grâce à nos amis de The Little House of Thrill.",
          "Le principe n'a pas changé : réunir celles et ceux qui aiment avoir peur, autour de films rares, de rencontres et de parties endiablées.",
        ],
      },
      {
        intertitre: 'Des projections et des rencontres',
        paragraphes: [
          "Le cœur du festival reste la salle obscure : classiques restaurés, premiers films de jeunes réalisateurs et séances de minuit. Entre deux projections, les masterclasses ont permis d'échanger avec des maquilleurs, des scénaristes et des créateurs d'effets spéciaux.",
        ],
      },
      {
        intertitre: 'Les jeux de plateau à l’honneur',
        paragraphes: [
          'Les tournois de jeux de plateau affichaient complet dès le premier jour. Enquêtes dans des manoirs hantés, survie face aux créatures : de quoi prolonger les frissons bien après le générique.',
        ],
      },
      {
        intertitre: 'Et maintenant ?',
        paragraphes: [
          "Nous réfléchissons à proposer certaines séances en ligne, en nombre de places limité et à horaires fixes, pour garder l'esprit du festival. Rendez-vous l'an prochain pour la sixième édition !",
        ],
      },
    ],
  },
  {
    slug: 'evil-ed-l-orc',
    titre: "Evil Ed tourne « L'Orc », sa première web série",
    rubrique: 'Actualité',
    date: '2026-11-20',
    auteur: 'La rédaction',
    chapo:
      "Notre collectif de production et d'édition lance sa première web série, financée par la communauté, accompagnée d'une bande dessinée dans le même univers.",
    motif: 'epee',
    corps: [
      {
        paragraphes: [
          "Evil Ed est né d'une envie simple : produire nous-mêmes les histoires que nous aimerions voir. Grâce au financement participatif, le collectif a pu lancer le tournage de « L'Orc », une web série de genre qui mêle horreur et heroic fantasy.",
        ],
      },
      {
        intertitre: 'Une série et une bande dessinée',
        paragraphes: [
          "En parallèle du tournage, une bande dessinée se prépare dans le même univers. Elle explorera des personnages et des lieux que la série ne fait qu'effleurer.",
          'Deux autres séries sont déjà en préproduction. Nous vous en dirons plus très bientôt.',
        ],
      },
      {
        intertitre: 'Des figurines exclusives',
        paragraphes: [
          'Evil Ed prépare aussi sa propre gamme de figurines, vendues en exclusivité sur ce site et en quantité limitée. Pensez à activer vos notifications pour ne pas manquer leur sortie.',
        ],
      },
    ],
  },
  {
    slug: 'riflesso-restauration',
    titre: 'Un giallo oublié bientôt restauré en Blu-ray',
    rubrique: 'Dossier',
    date: '2026-10-31',
    auteur: 'La rédaction',
    chapo:
      "Jamais sorti en France, « Riflesso di un coltello nella notte » renaît grâce au travail de restauration d'Evil Ed. Plongée dans les coulisses.",
    motif: 'lune',
    corps: [
      {
        paragraphes: [
          "Le giallo, ce thriller italien aux couleurs vives et aux meurtres stylisés, a marqué toute une génération de cinéphiles. Beaucoup de ces films restent pourtant introuvables, faute d'éditeur ou de copies en bon état.",
          "« Riflesso di un coltello nella notte » faisait partie de ces films perdus. Il n'était jamais sorti en France.",
        ],
      },
      {
        intertitre: 'Restaurer image par image',
        paragraphes: [
          "La restauration commence par la numérisation des bobines, puis vient un long travail de nettoyage : poussières, rayures, couleurs passées. Chaque plan est repris pour retrouver l'éclat d'origine, sans trahir le grain de la pellicule.",
        ],
      },
      {
        intertitre: 'Une édition pour les collectionneurs',
        paragraphes: [
          "L'authoring du Blu-ray est bien avancé : menus, sous-titres français, bonus. L'édition sera disponible dans nos magasins et dans la boutique en ligne.",
        ],
      },
    ],
  },
  {
    slug: 'debuter-collection-figurines',
    titre: 'Débuter une collection de figurines : nos conseils',
    rubrique: 'Conseils',
    date: '2026-09-12',
    auteur: "L'équipe du magasin de Lyon",
    chapo:
      'Choisir un thème, vérifier une édition limitée, protéger ses pièces de la lumière : les bons réflexes pour bien commencer.',
    motif: 'figurine',
    corps: [
      {
        intertitre: 'Choisir un fil conducteur',
        paragraphes: [
          "Une collection qui a du sens vaut mieux qu'une étagère remplie au hasard. Un réalisateur, une saga, un type de créature : choisissez ce qui vous fait vraiment frissonner.",
        ],
      },
      {
        intertitre: 'Vérifier les éditions limitées',
        paragraphes: [
          "Une édition limitée est généralement numérotée et accompagnée d'un certificat. Conservez la boîte d'origine : elle compte beaucoup pour la valeur d'une pièce.",
        ],
      },
      {
        intertitre: 'Protéger ses pièces',
        paragraphes: [
          'La lumière du soleil fait pâlir les peintures et jaunir les résines claires. Une vitrine fermée, loin des fenêtres, protège aussi de la poussière.',
          "Et si une figurine ne vous fait plus d'effet, pensez au troc : elle fera sûrement le bonheur d'un autre passionné.",
        ],
      },
    ],
  },
  {
    slug: 'troc-et-dons',
    titre: 'Troc et dons : offrez une seconde vie à vos trésors',
    rubrique: 'Conseils',
    date: '2026-06-21',
    auteur: 'La rédaction',
    chapo:
      "L'espace de troc permet d'échanger ou de donner goodies, films et bandes dessinées entre passionnés. Mode d'emploi.",
    motif: 'echange',
    corps: [
      {
        paragraphes: [
          'Nous avons tous un Blu-ray en double, une figurine qui ne trouve plus sa place ou une bande dessinée déjà lue trois fois. Plutôt que de les laisser prendre la poussière, proposez-les à la communauté.',
        ],
      },
      {
        intertitre: 'Échanger ou donner',
        paragraphes: [
          'Une annonce peut proposer un échange, en précisant ce que vous recherchez en retour, ou un simple don. Ajoutez une photo : les annonces illustrées trouvent preneur bien plus vite.',
        ],
      },
      {
        intertitre: 'Être prévenu des bonnes affaires',
        paragraphes: [
          "Dans votre espace, choisissez vos centres d'intérêt : vous recevrez une notification dès qu'une annonce de ces catégories est publiée.",
          'Nos modérateurs veillent à ce que les annonces restent conformes, pour que le troc reste un plaisir.',
        ],
      },
    ],
  },
  {
    slug: 'notre-histoire',
    titre: 'Presque dix ans de frissons : notre histoire',
    rubrique: 'Dossier',
    date: '2026-03-06',
    auteur: 'Les fondateurs',
    chapo:
      'Un fanzine photocopié, cinq passionnés, puis des magasins à Angoulême, Aix-en-Provence, Lyon et Londres : retour sur nos débuts.',
    motif: 'maison',
    corps: [
      {
        paragraphes: [
          "Tout a commencé il y a un peu moins de dix ans, autour d'une table et de piles de cassettes vidéo. Nous étions cinq passionnés d'horreur, dont deux venaient de l'informatique, et nous avions envie de partager nos coups de cœur.",
        ],
      },
      {
        intertitre: 'Au début était le fanzine',
        paragraphes: [
          "Notre première aventure a été un fanzine consacré à l'horreur. Il s'est vite ouvert au fantastique et à l'heroic fantasy. Aujourd'hui, il paraît quatre fois par an, en version papier et numérique, sur abonnement.",
        ],
      },
      {
        intertitre: 'Des magasins pour se retrouver',
        paragraphes: [
          'Les lecteurs voulaient un lieu pour se rencontrer : nous avons ouvert des magasins à Angoulême, à Aix-en-Provence et à Lyon. On y trouve des goodies, des films en DVD et Blu-ray, des bandes dessinées et des jeux de société.',
          "L'an dernier, nous avons traversé la Manche pour ouvrir notre magasin de Londres : The Little House of Thrill.",
        ],
      },
      {
        intertitre: 'Et demain',
        paragraphes: [
          'Ce site est notre nouvelle maison : une boutique en ligne, un espace de troc entre passionnés et, bientôt, le fanzine numérique. Bienvenue chez vous, et faites de beaux cauchemars.',
        ],
      },
    ],
  },
];

export function trouverArticle(slug: string): Article | undefined {
  return ARTICLES.find((a) => a.slug === slug);
}

/** Durée de lecture estimée, à 200 mots par minute (une minute au moins) */
export function minutesDeLecture(article: Article): number {
  const mots = [article.chapo, ...article.corps.flatMap((s) => s.paragraphes)]
    .join(' ')
    .split(/\s+/).length;
  return Math.max(1, Math.round(mots / 200));
}
