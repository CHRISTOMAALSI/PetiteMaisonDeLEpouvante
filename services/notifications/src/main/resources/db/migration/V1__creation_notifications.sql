-- Centres d'intérêt : les catégories qui intéressent chaque membre (US4)
CREATE TABLE centre_interet (
    membre_id VARCHAR(64) NOT NULL,                 -- identifiant Keycloak du membre (claim « sub »)
    categorie VARCHAR(30) NOT NULL,
    PRIMARY KEY (membre_id, categorie),
    CONSTRAINT ck_centre_interet_categorie CHECK (categorie IN
        ('FIGURINES', 'FILMS', 'BANDES_DESSINEES', 'JEUX_DE_SOCIETE', 'GOODIES', 'FANZINES'))
);

-- Trouver vite les membres intéressés par une catégorie, à chaque annonce publiée
CREATE INDEX idx_centre_interet_categorie ON centre_interet (categorie);

-- Notifications des nouvelles annonces (US5)
CREATE TABLE notification (
    id            UUID         PRIMARY KEY,
    membre_id     VARCHAR(64)  NOT NULL,
    annonce_id    UUID         NOT NULL,
    titre         VARCHAR(100) NOT NULL,
    categorie     VARCHAR(30)  NOT NULL,
    lue           BOOLEAN      NOT NULL DEFAULT FALSE,
    date_creation TIMESTAMPTZ  NOT NULL,
    -- Idempotence (CA5.5) : un événement reçu deux fois ne crée pas de doublon
    CONSTRAINT uk_notification_membre_annonce UNIQUE (membre_id, annonce_id)
);

-- Notifications d'un membre, les plus récentes d'abord, et nombre de non lues
CREATE INDEX idx_notification_membre_date ON notification (membre_id, date_creation DESC);
CREATE INDEX idx_notification_non_lues     ON notification (membre_id) WHERE NOT lue;
