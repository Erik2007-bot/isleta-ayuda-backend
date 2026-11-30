package com.isletaayuda.backend.recursos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record RecursoRequest(
        @NotBlank @Size(max = 150) String nombre,
        @NotBlank String descripcion,
        @Size(max = 255) String direccion,
        @Size(max = 25) String telefono,
        @Size(max = 255) String web,
        @Size(max = 150) String horario,
        @NotNull Boolean activo,
        @NotNull @Positive Integer idOrganizacion,
        Set<@NotNull @Positive Integer> idsCategorias) {

    public RecursoRequest {
        if (idsCategorias == null) {
            idsCategorias = Set.of();
        }
    }
}
