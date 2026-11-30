package com.isletaayuda.backend.categorias;

import com.isletaayuda.backend.categorias.dto.CategoriaRequest;
import com.isletaayuda.backend.categorias.dto.CategoriaResponse;
import com.isletaayuda.backend.model.Categoria;
import com.isletaayuda.backend.repository.CategoriaRepository;
import com.isletaayuda.backend.repository.RecursoRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CategoriaService {

    private final CategoriaRepository categorias;
    private final RecursoRepository recursos;

    public CategoriaService(CategoriaRepository categorias, RecursoRepository recursos) {
        this.categorias = categorias;
        this.recursos = recursos;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categorias.findAll(Sort.by("nombre", "idCategoria")).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse consultar(Integer id) {
        return toResponse(buscar(id));
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest solicitud) {
        return guardar(new Categoria(), solicitud);
    }

    @Transactional
    public CategoriaResponse actualizar(Integer id, CategoriaRequest solicitud) {
        return guardar(buscar(id), solicitud);
    }

    @Transactional
    public void eliminar(Integer id) {
        Categoria categoria = buscar(id);
        String mensaje = "La categoría está asociada a recursos";
        if (recursos.existsByCategorias_IdCategoria(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
        }
        try {
            categorias.delete(categoria);
            categorias.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensaje, exception);
        }
    }

    private Categoria buscar(Integer id) {
        return categorias.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoría no encontrada"));
    }

    private CategoriaResponse guardar(Categoria categoria, CategoriaRequest solicitud) {
        categoria.setNombre(solicitud.nombre());
        categoria.setSlug(solicitud.slug());
        categoria.setDescripcion(solicitud.descripcion());
        try {
            return toResponse(categorias.saveAndFlush(categoria));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre o el slug de la categoría ya existe",
                    exception);
        }
    }

    private CategoriaResponse toResponse(Categoria categoria) {
        return new CategoriaResponse(categoria.getIdCategoria(), categoria.getNombre(), categoria.getSlug(),
                categoria.getDescripcion());
    }
}
