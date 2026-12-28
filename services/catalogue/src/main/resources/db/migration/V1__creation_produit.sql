-- Images des produits (ADR 003) : à part, pour que lister les produits ne charge jamais leurs octets.
-- Une image ne change jamais : une nouvelle photo reçoit un nouvel identifiant (cache immuable).
CREATE TABLE image_produit (
    id            UUID         PRIMARY KEY,
    type_contenu  VARCHAR(30)  NOT NULL,
    taille        INTEGER      NOT NULL,
    contenu       BYTEA        NOT NULL,
    date_creation TIMESTAMPTZ  NOT NULL,

    CONSTRAINT ck_image_produit_type   CHECK (type_contenu = 'image/jpeg'),
    CONSTRAINT ck_image_produit_taille CHECK (taille > 0 AND taille = octet_length(contenu))
);

-- Produits de la boutique (US6, US7)
CREATE TABLE produit (
    id                UUID          PRIMARY KEY,
    nom               VARCHAR(100)  NOT NULL,
    description       VARCHAR(2000) NOT NULL,
    categorie         VARCHAR(30)   NOT NULL,
    -- En centimes, pour éviter les erreurs d'arrondi : de 1 centime à 10 000 €
    prix_centimes     INTEGER       NOT NULL,
    stock             INTEGER       NOT NULL,
    exclusif          BOOLEAN       NOT NULL,
    -- Quantité maximale par client, toutes commandes confondues
    limite_par_client INTEGER       NOT NULL,
    image_id          UUID          REFERENCES image_produit (id) ON DELETE SET NULL,
    date_creation     TIMESTAMPTZ   NOT NULL,
    version           BIGINT        NOT NULL,

    CONSTRAINT ck_produit_categorie CHECK (categorie IN
        ('FIGURINES', 'FILMS', 'BANDES_DESSINEES', 'JEUX_DE_SOCIETE', 'GOODIES', 'FANZINES')),
    CONSTRAINT ck_produit_prix      CHECK (prix_centimes BETWEEN 1 AND 1000000),
    -- Dernier rempart contre la survente : le stock ne peut jamais être négatif
    CONSTRAINT ck_produit_stock     CHECK (stock >= 0),
    CONSTRAINT ck_produit_limite    CHECK (limite_par_client BETWEEN 1 AND 10)
);

-- Consultation publique : les plus récents d'abord, avec ou sans filtre
CREATE INDEX idx_produit_date           ON produit (date_creation DESC);
CREATE INDEX idx_produit_categorie_date ON produit (categorie, date_creation DESC);
