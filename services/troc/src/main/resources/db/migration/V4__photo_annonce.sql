-- US13 : une photo facultative par annonce (ADR 003). Comme pour les produits du catalogue,
-- la photo est à part, pour que lister les annonces ne charge jamais ses octets.
-- Une photo ne change jamais : une nouvelle photo reçoit un nouvel identifiant.
CREATE TABLE image_annonce (
    id            UUID         PRIMARY KEY,
    type_contenu  VARCHAR(30)  NOT NULL,
    taille        INTEGER      NOT NULL,
    contenu       BYTEA        NOT NULL,
    date_creation TIMESTAMPTZ  NOT NULL,

    CONSTRAINT ck_image_annonce_type   CHECK (type_contenu = 'image/jpeg'),
    CONSTRAINT ck_image_annonce_taille CHECK (taille > 0 AND taille = octet_length(contenu))
);

ALTER TABLE annonce ADD COLUMN image_id UUID REFERENCES image_annonce (id) ON DELETE SET NULL;

-- Une photo n'est servie que si son annonce est publiée (CA13.4) : recherche de l'annonce par sa photo
CREATE UNIQUE INDEX idx_annonce_image ON annonce (image_id) WHERE image_id IS NOT NULL;
