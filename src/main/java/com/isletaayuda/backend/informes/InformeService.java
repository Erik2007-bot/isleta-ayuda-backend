package com.isletaayuda.backend.informes;

import com.isletaayuda.backend.informes.dto.InformeFiltros;
import com.isletaayuda.backend.informes.dto.InformeRecursosDto;
import com.isletaayuda.backend.informes.dto.InformeRecursosDto.Recuento;
import com.isletaayuda.backend.recursos.RecursoService;
import com.isletaayuda.backend.recursos.dto.RecursoResponse;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class InformeService {

    private final RecursoService recursos;

    public InformeService(RecursoService recursos) {
        this.recursos = recursos;
    }

    public InformeRecursosDto generarDatos(InformeFiltros filtros) {
        String texto = normalizar(filtros.busqueda());
        List<RecursoResponse> filas = recursos.listarActivos().stream()
                .filter(r -> filtros.idOrganizacion() == null || r.organizacion().id().equals(filtros.idOrganizacion()))
                .filter(r -> filtros.idCategoria() == null || r.categorias().stream()
                        .anyMatch(c -> c.id().equals(filtros.idCategoria())))
                .filter(r -> texto.isEmpty() || normalizar(r.nombre()).contains(texto)
                        || normalizar(r.descripcion()).contains(texto))
                .toList();

        Map<Grupo, Integer> categorias = new HashMap<>();
        Map<Grupo, Integer> organizaciones = new HashMap<>();
        int sinCategoria = 0;
        // La consulta DISTINCT devuelve una fila por recurso. Cada categoría cuenta por separado.
        for (RecursoResponse fila : filas) {
            var organizacion = fila.organizacion();
            organizaciones.merge(new Grupo(organizacion.id(), organizacion.nombre()), 1, Integer::sum);
            if (fila.categorias().isEmpty()) {
                sinCategoria++;
            }
            for (var categoria : fila.categorias()) {
                categorias.merge(new Grupo(categoria.id(), categoria.nombre()), 1, Integer::sum);
            }
        }

        return new InformeRecursosDto(filtros, filas, filas.size(), categorias.size(), organizaciones.size(),
                sinCategoria, resumir(categorias, filas.size()), resumir(organizaciones, filas.size()));
    }

    private record Grupo(Integer id, String nombre) {}

    private List<Recuento> resumir(Map<Grupo, Integer> grupos, int total) {
        return grupos.entrySet().stream()
                .map(e -> new Recuento(e.getKey().id(), e.getKey().nombre(), e.getValue(),
                        Math.round(10000.0 * e.getValue() / total) / 100.0))
                .sorted(Comparator.comparingInt(Recuento::cantidad).reversed()
                        .thenComparing(Recuento::nombre).thenComparing(Recuento::id))
                .toList();
    }

    private String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
}
