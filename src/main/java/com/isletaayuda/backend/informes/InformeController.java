package com.isletaayuda.backend.informes;

import com.isletaayuda.backend.informes.dto.InformeFiltros;
import com.isletaayuda.backend.informes.dto.InformeRecursosDto;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/informes")
public class InformeController {

    private final InformeService informes;

    private final JsReportClient jsReport;

    public InformeController(InformeService informes, JsReportClient jsReport) {
        this.informes = informes;
        this.jsReport = jsReport;
    }

    @PostMapping(value = "/recursos", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@Valid @RequestBody InformeFiltros filtros) {
        var datos = informes.generarDatos(filtros);
        return ResponseEntity.ok()
                .header("Content-Disposition", "inline; filename=\"informe-recursos.pdf\"")
                .header("Cache-Control", "no-store")
                .contentType(MediaType.APPLICATION_PDF)
                .body(jsReport.generarPdf(datos));
    }

    @PostMapping("/recursos/datos")
    public InformeRecursosDto datos(@Valid @RequestBody InformeFiltros filtros) {
        return informes.generarDatos(filtros);
    }
}
