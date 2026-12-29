-- US15 : messagerie entre un membre intéressé et l'auteur d'une annonce.
-- Une conversation par annonce et par membre intéressé ; l'auteur est celui de l'annonce.
CREATE TABLE conversation (
    id                   UUID          PRIMARY KEY,
    annonce_id           UUID          NOT NULL REFERENCES annonce (id),
    interesse_id         VARCHAR(64)   NOT NULL,
    interesse_pseudo     VARCHAR(255)  NOT NULL,
    date_creation        TIMESTAMPTZ   NOT NULL,
    date_dernier_message TIMESTAMPTZ   NOT NULL,
    -- Début du dernier message, pour la liste des conversations
    apercu               VARCHAR(100)  NOT NULL,
    -- Date du dernier message lu par chacun (null : rien lu)
    lu_par_auteur        TIMESTAMPTZ,
    lu_par_interesse     TIMESTAMPTZ,

    CONSTRAINT uq_conversation_annonce_interesse UNIQUE (annonce_id, interesse_id)
);

CREATE TABLE message (
    id              UUID          PRIMARY KEY,
    conversation_id UUID          NOT NULL REFERENCES conversation (id),
    auteur_id       VARCHAR(64)   NOT NULL,
    texte           VARCHAR(1000) NOT NULL,
    date_envoi      TIMESTAMPTZ   NOT NULL
);

-- « Mes messages » côté membre intéressé (côté auteur : index existant sur annonce.auteur_id)
CREATE INDEX idx_conversation_interesse ON conversation (interesse_id, date_dernier_message DESC);
-- Fil d'une conversation, dans l'ordre d'envoi
CREATE INDEX idx_message_conversation_date ON message (conversation_id, date_envoi);
