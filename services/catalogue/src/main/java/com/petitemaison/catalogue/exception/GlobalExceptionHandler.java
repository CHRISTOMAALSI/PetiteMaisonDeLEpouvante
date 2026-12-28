package com.petitemaison.catalogue.exception;

import com.petitemaison.catalogue.image.ImageInvalideException;
import com.petitemaison.catalogue.image.ImageTropLourdeException;
import org.jspecify.annotations.Nullable;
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

    @ExceptionHandler(ProduitIntrouvableException.class)
    ProblemDetail introuvable(ProduitIntrouvableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** CA7.4 : type non accepté, image illisible ou trop grande. */
    @ExceptionHandler(ImageInvalideException.class)
    ProblemDetail imageInvalide(ImageInvalideException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** CA7.4 : fichier trop lourd (contrôle du service, en plus de la limite multipart → 413). */
    @ExceptionHandler(ImageTropLourdeException.class)
    ProblemDetail imageTropLourde(ImageTropLourdeException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, e.getMessage());
    }

    /** Deux modifications simultanées du même produit : la seconde est refusée. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail conflit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Le produit a été modifié entre-temps, recommencez");
    }

    /** CA7.2 : un message par champ en erreur, dans la propriété « erreurs ». */
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erreurs = new TreeMap<>();
        for (FieldError erreur : e.getBindingResult().getFieldErrors()) {
            erreurs.putIfAbsent(erreur.getField(), erreur.getDefaultMessage());
        }
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(status, "Demande invalide");
        probleme.setProperty("erreurs", erreurs);
        return handleExceptionInternal(e, probleme, headers, status, request);
    }
}
