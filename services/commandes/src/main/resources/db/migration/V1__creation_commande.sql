-- Commandes des clients (US8, US10). Une commande porte sur un seul produit (backlog, section 5).
-- Le nom, le prix et le montant sont fixés par le catalogue au moment de la réservation (ADR 002) :
-- ils restent vides tant que la commande est en attente.
CREATE TABLE commande (
    id                     UUID         PRIMARY KEY,
    client_id              VARCHAR(64)  NOT NULL,   -- identifiant Keycloak du client (claim « sub »)
    produit_id             UUID         NOT NULL,   -- produit du catalogue (pas de clé étrangère : autre base)
    quantite               INTEGER      NOT NULL,
    statut                 VARCHAR(10)  NOT NULL,
    nom_produit            VARCHAR(100),
    prix_unitaire_centimes INTEGER,
    montant_centimes       INTEGER,
    motif_refus            VARCHAR(20),
    date_creation          TIMESTAMPTZ  NOT NULL,
    date_mise_a_jour       TIMESTAMPTZ  NOT NULL,
    version                BIGINT       NOT NULL,

    CONSTRAINT ck_commande_quantite CHECK (quantite BETWEEN 1 AND 10),
    CONSTRAINT ck_commande_statut   CHECK (statut IN ('EN_ATTENTE', 'CONFIRMEE', 'REFUSEE')),
    CONSTRAINT ck_commande_motif    CHECK (motif_refus IS NULL
                                           OR motif_refus IN ('RUPTURE', 'PRODUIT_INCONNU', 'LIMITE_PAR_CLIENT')),
    -- Chaque statut porte exactement ses propres données
    CONSTRAINT ck_commande_etat CHECK (
        (statut = 'EN_ATTENTE'
            AND nom_produit IS NULL AND prix_unitaire_centimes IS NULL AND montant_centimes IS NULL
            AND motif_refus IS NULL)
     OR (statut = 'CONFIRMEE'
            AND nom_produit IS NOT NULL AND prix_unitaire_centimes > 0
            AND montant_centimes = prix_unitaire_centimes * quantite
            AND motif_refus IS NULL)
     OR (statut = 'REFUSEE'
            AND motif_refus IS NOT NULL
            AND prix_unitaire_centimes IS NULL AND montant_centimes IS NULL))
);

-- « Mes commandes » : celles d'un client, les plus récentes d'abord
CREATE INDEX idx_commande_client_date ON commande (client_id, date_creation DESC);
-- Supervision : commandes en attente depuis trop longtemps (saga bloquée)
CREATE INDEX idx_commande_en_attente ON commande (date_creation) WHERE statut = 'EN_ATTENTE';
