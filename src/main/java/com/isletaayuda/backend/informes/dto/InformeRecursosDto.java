package com.isletaayuda.backend.informes.dto;

import com.isletaayuda.backend.recursos.dto.RecursoResponse;

import java.util.List;

public record InformeRecursosDto(InformeFiltros filtros, List<RecursoResponse> recursos,
                                 int totalRecursos, int totalCategorias, int totalOrganizaciones,
                                 int sinCategoria, List<Recuento> porCategoria,
                                 List<Recuento> porOrganizacion) {

    public record Recuento(Integer id, String nombre, int cantidad, double porcentaje) {}
}
