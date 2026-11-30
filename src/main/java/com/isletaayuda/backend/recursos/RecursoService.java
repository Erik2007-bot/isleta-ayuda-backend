package com.isletaayuda.backend.recursos;

import com.isletaayuda.backend.model.Categoria;
import com.isletaayuda.backend.model.Recurso;
import com.isletaayuda.backend.recursos.dto.CategoriaResponse;
import com.isletaayuda.backend.recursos.dto.OrganizacionResponse;
import com.isletaayuda.backend.recursos.dto.RecursoRequest;
import com.isletaayuda.backend.recursos.dto.RecursoResponse;
import com.isletaayuda.backend.repository.CategoriaRepository;
import com.isletaayuda.backend.repository.OrganizacionRepository;
import com.isletaayuda.backend.repository.RecursoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;

@Service
public class RecursoService {

    private final RecursoRepository recursos;
    private final OrganizacionRepository organizaciones;
    private final CategoriaRepository categorias;

    public RecursoService(RecursoRepository recursos, OrganizacionRepository organizaciones,
                          CategoriaRepository categorias) {
        this.recursos = recursos;
        this.organizaciones = organizaciones;
        this.categorias = categorias;
    }

    @Transactional(readOnly = true)
    public List<RecursoResponse> listarActivos() {
        return recursos.findActivosConRelaciones().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RecursoResponse consultarActivo(Integer id) {
        return recursos.findById(id).filter(Recurso::isActivo).map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recurso no encontrado"));
    }

    @Transactional
    public RecursoResponse crear(RecursoRequest solicitud) {
        Recurso recurso = new Recurso();
        aplicarDatos(recurso, solicitud);
        return toResponse(recursos.save(recurso));
    }

    @Transactional
    public RecursoResponse actualizar(Integer id, RecursoRequest solicitud) {
        Recurso recurso = buscar(id);
        aplicarDatos(recurso, solicitud);
        return toResponse(recurso);
    }

    @Transactional
    public void eliminar(Integer id) {
        recursos.delete(buscar(id));
    }

    private Recurso buscar(Integer id) {
        return recursos.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recurso no encontrado"));
    }

    private void aplicarDatos(Recurso recurso, RecursoRequest solicitud) {
        var organizacion = organizaciones.findById(solicitud.idOrganizacion())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "La organización no existe"));
        List<Categoria> categoriasElegidas = categorias.findAllById(solicitud.idsCategorias());
        if (categoriasElegidas.size() != solicitud.idsCategorias().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hay categorías que no existen");
        }

        recurso.setNombre(solicitud.nombre());
        recurso.setDescripcion(solicitud.descripcion());
        recurso.setDireccion(solicitud.direccion());
        recurso.setTelefono(solicitud.telefono());
        recurso.setWeb(solicitud.web());
        recurso.setHorario(solicitud.horario());
        recurso.setActivo(solicitud.activo());
        recurso.setOrganizacion(organizacion);
        recurso.getCategorias().clear();
        recurso.getCategorias().addAll(categoriasElegidas);
    }

    private RecursoResponse toResponse(Recurso recurso) {
        var organizacion = recurso.getOrganizacion();
        var categorias = recurso.getCategorias().stream()
                .sorted(Comparator.comparing(Categoria::getNombre).thenComparing(Categoria::getIdCategoria))
                .map(categoria -> new CategoriaResponse(categoria.getIdCategoria(), categoria.getNombre(),
                        categoria.getSlug()))
                .toList();
        return new RecursoResponse(recurso.getIdRecurso(), recurso.getNombre(), recurso.getDescripcion(),
                recurso.getDireccion(), recurso.getTelefono(), recurso.getWeb(), recurso.getHorario(),
                new OrganizacionResponse(organizacion.getIdOrganizacion(), organizacion.getNombre()), categorias);
    }
}
