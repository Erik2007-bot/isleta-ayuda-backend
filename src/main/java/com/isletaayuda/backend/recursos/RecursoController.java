package com.isletaayuda.backend.recursos;

import com.isletaayuda.backend.recursos.dto.RecursoRequest;
import com.isletaayuda.backend.recursos.dto.RecursoResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/recursos")
public class RecursoController {

    private final RecursoService recursoService;

    public RecursoController(RecursoService recursoService) {
        this.recursoService = recursoService;
    }

    @GetMapping
    public List<RecursoResponse> listar() {
        return recursoService.listarActivos();
    }

    @GetMapping("/{id}")
    public RecursoResponse consultar(@PathVariable Integer id) {
        return recursoService.consultarActivo(id);
    }

    @PostMapping
    public ResponseEntity<RecursoResponse> crear(@Valid @RequestBody RecursoRequest solicitud) {
        RecursoResponse recurso = recursoService.crear(solicitud);
        return ResponseEntity.created(URI.create("/api/recursos/" + recurso.id())).body(recurso);
    }

    @PutMapping("/{id}")
    public RecursoResponse actualizar(@PathVariable Integer id, @Valid @RequestBody RecursoRequest solicitud) {
        return recursoService.actualizar(id, solicitud);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Integer id) {
        recursoService.eliminar(id);
    }
}
