package com.isletaayuda.backend.informes;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class InformesTemporalesTests {
    private final byte[] bytes = {1, 2, 3};

    @Test
    void caducaALosQuinceMinutosYRestringeElPropietario() {
        Clock reloj = mock(Clock.class);
        when(reloj.instant()).thenReturn(Instant.EPOCH);
        var almacen = new InformesTemporales(reloj);
        var id = almacen.guardar("1", bytes, bytes);
        assertThat(almacen.obtener(id, "1").pdf()).containsExactly(bytes);
        assertThatThrownBy(() -> almacen.obtener(id, "2")).isInstanceOf(ResponseStatusException.class);
        when(reloj.instant()).thenReturn(Instant.EPOCH.plusSeconds(900));
        assertThatThrownBy(() -> almacen.obtener(id, "1")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void limitaCantidadYTamanio() {
        var almacen = new InformesTemporales();
        var id = almacen.guardar("1", bytes, bytes);
        for (int i = 0; i < 3; i++) almacen.guardar("1", bytes, bytes);
        assertThatThrownBy(() -> almacen.obtener(id, "1")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> almacen.guardar("1", new byte[5242880], bytes))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(413));
    }

    @Test
    void conexionFallidaYSegundoIntentoInmediato() {
        var correo = new InformeCorreoService("127.0.0.1", "1", "", "", "test@example.invalid", "true");
        for (int esperado : new int[]{502, 429}) {
            assertThatThrownBy(() -> correo.enviar("1", "destino@example.invalid", bytes))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            e -> assertThat(e.getStatusCode().value()).isEqualTo(esperado));
        }
    }
}
