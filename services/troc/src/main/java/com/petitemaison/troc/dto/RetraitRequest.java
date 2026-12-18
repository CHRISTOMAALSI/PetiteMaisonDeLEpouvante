package com.petitemaison.troc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Retrait d'une annonce par la modération (US3) : le motif est obligatoire. */
public record RetraitRequest(
        @NotBlank @Size(min = 10, max = 500) String motif
) {
}
