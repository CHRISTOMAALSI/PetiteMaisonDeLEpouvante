-- Décision du catalogue pour chaque commande reçue (saga, US9) : réservée ou refusée.
-- Une ligne par commande : la clé primaire garantit qu'une commande n'est traitée
-- qu'une fois, même si l'événement CommandeCreee arrive deux fois (CA9.6).
-- Les réservations acceptées servent aussi à calculer la limite par client (CA9.4).
CREATE TABLE reservation (
    commande_id UUID         PRIMARY KEY,
    produit_id  UUID         NOT NULL,              -- pas de clé étrangère : le produit peut être inconnu (CA9.3)
    client_id   VARCHAR(100) NOT NULL,
    quantite    INTEGER      NOT NULL,
    motif_refus VARCHAR(30),                        -- NULL : stock réservé
    date        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_reservation_quantite CHECK (quantite BETWEEN 1 AND 10),
    CONSTRAINT ck_reservation_motif CHECK (motif_refus IN ('RUPTURE', 'PRODUIT_INCONNU', 'LIMITE_PAR_CLIENT'))
);

-- Total déjà réservé par un client pour un produit (limite par client)
CREATE INDEX idx_reservation_client_produit ON reservation (client_id, produit_id) WHERE motif_refus IS NULL;
