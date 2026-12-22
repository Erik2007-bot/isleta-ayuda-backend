package com.isletaayuda.backend.informes;

import com.isletaayuda.backend.informes.dto.InformeFiltros;
import com.isletaayuda.backend.informes.dto.EnviarInformeRequest;
import com.isletaayuda.backend.informes.dto.InformeRecursosDto;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/informes")
public class InformeController {

    private final InformeService informes;

    private final JsReportClient jsReport;

    private final InformesTemporales temporales;
    private final InformeCsvService csv;
    private final InformeCorreoService correo;

    public InformeController(InformeService informes, JsReportClient jsReport, InformesTemporales temporales,
                             InformeCsvService csv, InformeCorreoService correo) {
        this.informes = informes;
        this.jsReport = jsReport;
        this.temporales = temporales;
        this.csv = csv;
        this.correo = correo;
    }

    @PostMapping(value = "/recursos", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@Valid @RequestBody InformeFiltros filtros, Principal usuario) {
        var datos = informes.generarDatos(filtros);
        byte[] pdf = jsReport.generarPdf(datos);
        UUID id = temporales.guardar(usuario.getName(), pdf, csv.generar(datos));
        return ResponseEntity.ok()
                .header("X-Informe-Id", id.toString())
                .header("Content-Disposition", "inline; filename=\"informe-recursos.pdf\"")
                .header("Cache-Control", "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/recursos/{id}/csv")
    public ResponseEntity<byte[]> exportar(@PathVariable UUID id, Principal usuario) {
        var informe = temporales.obtener(id, usuario.getName());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Content-Disposition", "attachment; filename=\"informe-recursos.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(informe.csv());
    }

    @PostMapping("/recursos/{id}/correo")
    public ResponseEntity<Map<String, Boolean>> enviar(@PathVariable UUID id, Principal usuario,
                                                       @Valid @RequestBody EnviarInformeRequest solicitud) {
        var informe = temporales.obtener(id, usuario.getName());
        boolean pruebas = correo.enviar(usuario.getName(), solicitud.email(), informe.pdf());
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(Map.of("pruebas", pruebas));
    }

    @PostMapping("/recursos/datos")
    public InformeRecursosDto datos(@Valid @RequestBody InformeFiltros filtros) {
        return informes.generarDatos(filtros);
    }
}
