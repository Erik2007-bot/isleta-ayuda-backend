package com.isletaayuda.backend.informes.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record InformeFiltros(@Positive Integer idCategoria, @Positive Integer idOrganizacion,
                             @Size(max = 150) String busqueda) {

    public InformeFiltros {
        busqueda = busqueda == null ? "" : busqueda.strip();
    }
}
