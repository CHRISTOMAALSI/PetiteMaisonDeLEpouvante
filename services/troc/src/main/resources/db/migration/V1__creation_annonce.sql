-- Annonces d'échange et de don (US1 à US3)
CREATE TABLE annonce (
    id               UUID          PRIMARY KEY,
    titre            VARCHAR(100)  NOT NULL,
    description      VARCHAR(2000) NOT NULL,
    categorie        VARCHAR(30)   NOT NULL,
    type             VARCHAR(10)   NOT NULL,
    recherche        VARCHAR(200),
    auteur_id        VARCHAR(64)   NOT NULL,
    auteur_pseudo    VARCHAR(255)  NOT NULL,
    date_publication TIMESTAMPTZ   NOT NULL,
    statut           VARCHAR(10)   NOT NULL,
    -- Traçabilité de la modération (CA3.1)
    motif_retrait    VARCHAR(500),
    date_retrait     TIMESTAMPTZ,
    moderateur_id    VARCHAR(64),
    version          BIGINT        NOT NULL,

    CONSTRAINT ck_annonce_categorie CHECK (categorie IN
        ('FIGURINES', 'FILMS', 'BANDES_DESSINEES', 'JEUX_DE_SOCIETE', 'GOODIES', 'FANZINES')),
    CONSTRAINT ck_annonce_type      CHECK (type IN ('ECHANGE', 'DON')),
    CONSTRAINT ck_annonce_statut    CHECK (statut IN ('PUBLIEE', 'RETIREE')),
    -- Une annonce retirée a toujours un motif, une date et un modérateur
    CONSTRAINT ck_annonce_retrait   CHECK (
        (statut = 'PUBLIEE' AND motif_retrait IS NULL AND date_retrait IS NULL AND moderateur_id IS NULL)
     OR (statut = 'RETIREE' AND motif_retrait IS NOT NULL AND date_retrait IS NOT NULL AND moderateur_id IS NOT NULL)),
    -- Le champ « recherché en échange » n'a de sens que pour un échange
    CONSTRAINT ck_annonce_recherche CHECK (type = 'ECHANGE' OR recherche IS NULL)
);

-- Consultation publique : annonces publiées, les plus récentes d'abord, avec ou sans filtre
CREATE INDEX idx_annonce_statut_date           ON annonce (statut, date_publication DESC);
CREATE INDEX idx_annonce_statut_categorie_date ON annonce (statut, categorie, date_publication DESC);
