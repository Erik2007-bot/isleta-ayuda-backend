package com.isletaayuda.backend.categorias.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoriaRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String slug,
        String descripcion) {
}
