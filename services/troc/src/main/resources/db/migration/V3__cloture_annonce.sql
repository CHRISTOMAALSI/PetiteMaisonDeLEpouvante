-- US12 : l'auteur clôture son annonce quand l'objet a trouvé preneur.
-- La clôture est distincte du retrait, qui reste un acte de modération tracé.
ALTER TABLE annonce ADD COLUMN date_cloture TIMESTAMPTZ;

ALTER TABLE annonce DROP CONSTRAINT ck_annonce_statut;
ALTER TABLE annonce ADD CONSTRAINT ck_annonce_statut CHECK (statut IN ('PUBLIEE', 'RETIREE', 'CLOTUREE'));

-- Chaque état porte exactement ses propres données :
-- une annonce retirée a sa trace de modération, une annonce clôturée sa date de clôture
ALTER TABLE annonce DROP CONSTRAINT ck_annonce_retrait;
ALTER TABLE annonce ADD CONSTRAINT ck_annonce_etat CHECK (
    (statut = 'PUBLIEE'
        AND motif_retrait IS NULL AND date_retrait IS NULL AND moderateur_id IS NULL AND date_cloture IS NULL)
 OR (statut = 'RETIREE'
        AND motif_retrait IS NOT NULL AND date_retrait IS NOT NULL AND moderateur_id IS NOT NULL
        AND date_cloture IS NULL)
 OR (statut = 'CLOTUREE'
        AND motif_retrait IS NULL AND date_retrait IS NULL AND moderateur_id IS NULL AND date_cloture IS NOT NULL));

-- « Mes annonces » : toutes les annonces d'un auteur, les plus récentes d'abord
CREATE INDEX idx_annonce_auteur_date ON annonce (auteur_id, date_publication DESC);
