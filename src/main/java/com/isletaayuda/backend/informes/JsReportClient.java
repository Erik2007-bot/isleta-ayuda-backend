package com.isletaayuda.backend.informes;

import com.isletaayuda.backend.informes.dto.InformeRecursosDto;
import com.isletaayuda.backend.informes.dto.InformeRecursosDto.Recuento;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Component
public class JsReportClient {

    private final RestClient cliente;

    public JsReportClient(@Value("${jsreport.url:http://127.0.0.1:5489}") String url) {
        var peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(3000);
        peticiones.setReadTimeout(65000);
        cliente = RestClient.builder().baseUrl(url).requestFactory(peticiones).build();
    }

    public byte[] generarPdf(InformeRecursosDto informe) {
        var filtros = informe.filtros();
        var fecha = ZonedDateTime.now(ZoneId.of("Atlantic/Canary"))
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm"));
        var datos = Map.of("informe", informe, "fecha", fecha,
                "categoria", etiqueta(filtros.idCategoria(), informe.porCategoria()),
                "organizacion", etiqueta(filtros.idOrganizacion(), informe.porOrganizacion()));
        var solicitud = Map.of("template", Map.of("name", "/IsletaAyuda/recursos"), "data", datos);

        try {
            byte[] pdf = cliente.post().uri("/api/report")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(solicitud)
                    .retrieve().body(byte[].class);
            if (pdf == null || pdf.length < 5 || pdf[0] != '%' || pdf[1] != 'P'
                    || pdf[2] != 'D' || pdf[3] != 'F' || pdf[4] != '-') {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El informe recibido no es un PDF");
            }
            return pdf;
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "jsReport no está disponible");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo generar el PDF");
        }
    }

    private String etiqueta(Integer id, List<Recuento> grupos) {
        if (id == null) {
            return "Todas";
        }
        return grupos.stream().filter(grupo -> grupo.id().equals(id))
                .map(Recuento::nombre).findFirst().orElse("ID " + id);
    }
}
