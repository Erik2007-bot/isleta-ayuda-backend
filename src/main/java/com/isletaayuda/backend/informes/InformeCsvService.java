package com.isletaayuda.backend.informes;

import com.isletaayuda.backend.informes.dto.InformeRecursosDto;
import com.isletaayuda.backend.recursos.dto.CategoriaResponse;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

@Service
public class InformeCsvService {

    public byte[] generar(InformeRecursosDto informe) {
        // UTF-8 con BOM y separador habitual de Excel en español.
        var csv = new StringBuilder("\uFEFFRecurso;Organización;Categorías;Dirección\r\n");
        for (var recurso : informe.recursos()) {
            String categorias = recurso.categorias().stream()
                    .map(CategoriaResponse::nombre).collect(Collectors.joining(", "));
            csv.append(celda(recurso.nombre())).append(';')
                    .append(celda(recurso.organizacion().nombre())).append(';')
                    .append(celda(categorias)).append(';')
                    .append(celda(recurso.direccion())).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String celda(String valor) {
        if (valor == null) return "\"\"";
        // Las comillas por sí solas no impiden la interpretación de fórmulas.
        String inicio = valor.replaceFirst("^[\\p{Z}\\p{C}\\s]+", "");
        if (!inicio.isEmpty() && "=+-@＝＋－＠".indexOf(inicio.charAt(0)) >= 0) {
            valor = "'" + valor;
        }
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }
}
