package com.petitemaison.troc.exception;

import com.petitemaison.troc.image.ImageInvalideException;
import com.petitemaison.troc.image.ImageTropLourdeException;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;
import java.util.TreeMap;

/**
 * Erreurs renvoyées au format standard "problem+json" (RFC 9457).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(AnnonceIntrouvableException.class)
    ProblemDetail annonceIntrouvable(AnnonceIntrouvableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ConversationIntrouvableException.class)
    ProblemDetail conversationIntrouvable(ConversationIntrouvableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** CA15.2 : l'auteur ne se contacte pas lui-même. */
    @ExceptionHandler(ContactInterditException.class)
    ProblemDetail contactInterdit(ContactInterditException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** CA15.6 : annonce clôturée ou retirée, on ne répond plus. */
    @ExceptionHandler(ConversationFermeeException.class)
    ProblemDetail conversationFermee(ConversationFermeeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** Deux premiers contacts simultanés pour la même annonce : la contrainte d'unicité refuse le second. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail doublon() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Demande en double, recommencez");
    }

    @ExceptionHandler(PasAuteurException.class)
    ProblemDetail pasAuteur(PasAuteurException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /** CA13.2 : type non accepté, image illisible ou dimensions excessives. */
    @ExceptionHandler(ImageInvalideException.class)
    ProblemDetail imageInvalide(ImageInvalideException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** CA13.2 : fichier trop lourd (contrôle du service, en plus de la limite multipart → 413). */
    @ExceptionHandler(ImageTropLourdeException.class)
    ProblemDetail imageTropLourde(ImageTropLourdeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, e.getMessage());
    }

    /** Deux modifications simultanées de la même annonce : la seconde est refusée. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail conflit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "L'annonce a été modifiée entre-temps, recommencez");
    }

    /** CA2.3 : un message par champ en erreur, dans la propriété « erreurs ». */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erreurs = new TreeMap<>();
        for (FieldError erreur : e.getBindingResult().getFieldErrors()) {
            erreurs.putIfAbsent(erreur.getField(), erreur.getDefaultMessage());
        }
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(status, "Données invalides");
        probleme.setProperty("erreurs", erreurs);
        return handleExceptionInternal(e, probleme, headers, status, request);
    }
}
