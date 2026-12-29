package com.petitemaison.troc.unit;

import com.petitemaison.troc.dto.AnnonceRequest;
import com.petitemaison.troc.dto.AnnonceResponse;
import com.petitemaison.troc.evenement.AnnoncePubliee;
import com.petitemaison.troc.evenement.Outbox;
import com.petitemaison.troc.exception.AnnonceIntrouvableException;
import com.petitemaison.troc.image.TraitementImage;
import com.petitemaison.troc.model.Annonce;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.StatutAnnonce;
import com.petitemaison.troc.model.TypeAnnonce;
import com.petitemaison.troc.repository.AnnonceRepository;
import com.petitemaison.troc.repository.ImageAnnonceRepository;
import com.petitemaison.troc.service.AnnonceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Logique du service, avec un dépôt simulé et une horloge fixe. */
class AnnonceServiceTest {

    private static final Instant MAINTENANT = Instant.parse("2026-10-31T20:00:00Z");

    private AnnonceRepository repository;
    private Outbox outbox;
    private AnnonceService service;

    @BeforeEach
    void preparer() {
        repository = mock(AnnonceRepository.class);
        outbox = mock(Outbox.class);
        service = new AnnonceService(repository, mock(ImageAnnonceRepository.class), mock(TraitementImage.class), outbox,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    @Test
    void publierNettoieLesEspacesEtDateLAnnonce() {
        when(repository.save(any(Annonce.class))).thenAnswer(appel -> appel.getArgument(0));
        AnnonceRequest demande = new AnnonceRequest("  Masque de Ghostface  ", "  Masque officiel, jamais porté  ",
                Categorie.GOODIES, TypeAnnonce.DON, "   ");

        AnnonceResponse reponse = service.publier(demande, "id-lucie", "lucie");

        assertThat(reponse.titre()).isEqualTo("Masque de Ghostface");
        assertThat(reponse.description()).isEqualTo("Masque officiel, jamais porté");
        assertThat(reponse.recherche()).isNull();
        assertThat(reponse.auteur()).isEqualTo("lucie");
        assertThat(reponse.datePublication()).isEqualTo(MAINTENANT);
    }

    @Test
    void publierEnregistreLEvenementAnnoncePublieeDansLOutbox() {
        when(repository.save(any(Annonce.class))).thenAnswer(appel -> appel.getArgument(0));
        AnnonceRequest demande = new AnnonceRequest("Figurine Chucky", "Poupée de collection, 30 cm",
                Categorie.FIGURINES, TypeAnnonce.ECHANGE, "Une figurine Annabelle");

        AnnonceResponse reponse = service.publier(demande, "id-lucie", "lucie");

        ArgumentCaptor<AnnoncePubliee> evenement = ArgumentCaptor.forClass(AnnoncePubliee.class);
        verify(outbox).annoncePubliee(evenement.capture(), eq(MAINTENANT));
        assertThat(evenement.getValue().annonceId()).isEqualTo(reponse.id());
        assertThat(evenement.getValue().evenementId()).isNotNull().isNotEqualTo(reponse.id());
        assertThat(evenement.getValue().titre()).isEqualTo("Figurine Chucky");
        assertThat(evenement.getValue().categorie()).isEqualTo(Categorie.FIGURINES);
        assertThat(evenement.getValue().type()).isEqualTo(TypeAnnonce.ECHANGE);
        assertThat(evenement.getValue().auteurId()).isEqualTo("id-lucie");
        assertThat(evenement.getValue().date()).isEqualTo(MAINTENANT);
    }

    @Test
    void laTailleDePageEstBorneeA50() {
        when(repository.findByStatutOrderByDatePublicationDesc(eq(StatutAnnonce.PUBLIEE), any()))
                .thenReturn(Page.empty());

        service.lister(null, -3, 500);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByStatutOrderByDatePublicationDesc(eq(StatutAnnonce.PUBLIEE), page.capture());
        assertThat(page.getValue().getPageSize()).isEqualTo(AnnonceService.TAILLE_MAX);
        assertThat(page.getValue().getPageNumber()).isZero();
    }

    @Test
    void leFiltreParCategorieUtiliseLaRequeteDediee() {
        Annonce annonce = Annonce.publier("Coffret Evil Dead", "Trilogie en Blu-ray, état neuf",
                Categorie.FILMS, TypeAnnonce.ECHANGE, null, "id-victor", "victor", MAINTENANT);
        when(repository.findByStatutAndCategorieOrderByDatePublicationDesc(eq(StatutAnnonce.PUBLIEE),
                eq(Categorie.FILMS), any())).thenReturn(new PageImpl<>(List.of(annonce)));

        assertThat(service.lister(Categorie.FILMS, 0, 20).contenu())
                .extracting(AnnonceResponse::titre).containsExactly("Coffret Evil Dead");
    }

    @Test
    void retirerUneAnnonceAbsenteOuDejaRetireeLeveIntrouvable() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndStatut(id, StatutAnnonce.PUBLIEE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.retirer(id, "Motif de retrait suffisant", "id-moderateur"))
                .isInstanceOf(AnnonceIntrouvableException.class);
    }

    @Test
    void retirerTraceLeModerateurEtLaDate() {
        Annonce annonce = Annonce.publier("Coffret Evil Dead", "Trilogie en Blu-ray, état neuf",
                Categorie.FILMS, TypeAnnonce.DON, null, "id-victor", "victor", MAINTENANT.minusSeconds(3600));
        when(repository.findByIdAndStatut(annonce.getId(), StatutAnnonce.PUBLIEE)).thenReturn(Optional.of(annonce));

        service.retirer(annonce.getId(), "  Contrefaçon manifeste  ", "id-moderateur");

        assertThat(annonce.getStatut()).isEqualTo(StatutAnnonce.RETIREE);
        assertThat(annonce.getMotifRetrait()).isEqualTo("Contrefaçon manifeste");
        assertThat(annonce.getDateRetrait()).isEqualTo(MAINTENANT);
        assertThat(annonce.getModerateurId()).isEqualTo("id-moderateur");
    }
}
