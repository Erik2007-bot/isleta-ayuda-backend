package com.isletaayuda.backend.informes;

import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.UUID;

@Service
@EnableScheduling
public class InformesTemporales {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private final LinkedHashMap<UUID, Informe> informes = new LinkedHashMap<>();
    private final Clock reloj;

    public record Informe(String propietario, Instant caduca, byte[] pdf, byte[] csv) {}

    public InformesTemporales() {
        this(Clock.systemUTC());
    }

    InformesTemporales(Clock reloj) {
        this.reloj = reloj;
    }

    public synchronized UUID guardar(String usuario, byte[] pdf, byte[] csv) {
        if ((long) pdf.length + csv.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        }
        limpiar();
        var propios = informes.entrySet().stream()
                .filter(e -> e.getValue().propietario().equals(usuario)).toList();
        if (propios.size() >= 3) informes.remove(propios.getFirst().getKey());
        if (informes.size() >= 20) informes.pollFirstEntry();
        UUID id = UUID.randomUUID();
        informes.put(id, new Informe(usuario, reloj.instant().plusSeconds(900), pdf, csv));
        return id;
    }

    public synchronized Informe obtener(UUID id, String usuario) {
        limpiar();
        Informe informe = informes.get(id);
        if (informe == null || !informe.propietario().equals(usuario)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return informe;
    }

    @Scheduled(fixedDelay = 60000)
    public synchronized void limpiar() {
        Instant ahora = reloj.instant();
        informes.values().removeIf(informe -> !informe.caduca().isAfter(ahora));
    }
}
