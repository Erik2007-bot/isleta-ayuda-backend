package com.isletaayuda.backend;

import com.isletaayuda.backend.model.Categoria;
import com.isletaayuda.backend.informes.InformeService;
import com.isletaayuda.backend.informes.InformeCsvService;
import com.isletaayuda.backend.informes.InformesTemporales;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import com.isletaayuda.backend.informes.JsReportClient;
import com.isletaayuda.backend.informes.dto.InformeFiltros;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.web.server.ResponseStatusException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.isletaayuda.backend.model.Organizacion;
import com.isletaayuda.backend.model.Recurso;
import com.isletaayuda.backend.repository.CategoriaRepository;
import com.isletaayuda.backend.repository.OrganizacionRepository;
import com.isletaayuda.backend.repository.RecursoRepository;
import com.isletaayuda.backend.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.location=classpath:persistence-test.properties",
        "spring.datasource.url=jdbc:h2:mem:informes_test;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.jpa.open-in-view=false",
        "jsreport.url=http://127.0.0.1:5489",
        "MAIL_HOST="
})
@AutoConfigureMockMvc
@Transactional
class InformesTests extends SeguridadTestSupport {

    private static final String RUTA = "/api/informes/recursos/datos";

    @Autowired private MockMvc mvc;
    @Autowired private InformeService informes;
    @Autowired private InformesTemporales temporales;
    @Autowired private InformeCsvService csv;
    private static final String PDF = "/api/informes/recursos";
    @Autowired private JwtService jwt;
    @Autowired private DataSource dataSource;
    @Autowired private RecursoRepository recursos;
    @Autowired private CategoriaRepository categorias;
    @Autowired private OrganizacionRepository organizaciones;

    @BeforeEach
    void comprobarAislamiento() throws SQLException {
        try (var conexion = dataSource.getConnection()) {
            assertThat(conexion.getMetaData().getURL()).isEqualTo("jdbc:h2:mem:informes_test");
        }
    }

    @Test
    void cuentaCadaActivoUnaVezYActualizaLosResultados() throws Exception {
        var centro = organizacion("Centro");
        var salud = categoria("Salud");
        var empleo = categoria("Empleo");
        guardar("A", centro, true, salud, empleo);
        guardar("B", centro, true, salud);
        guardar("C", centro, false, empleo);

        consultar("USER", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.recursos.length()").value(2))
                .andExpect(jsonPath("$.totalRecursos").value(2))
                .andExpect(jsonPath("$.totalCategorias").value(2))
                .andExpect(jsonPath("$.porCategoria[0].nombre").value("Salud"))
                .andExpect(jsonPath("$.porCategoria[0].cantidad").value(2))
                .andExpect(jsonPath("$.porCategoria[1].porcentaje").value(50.0));

        guardar("D", organizacion("Norte"), true);
        consultar("ADMIN", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecursos").value(3))
                .andExpect(jsonPath("$.sinCategoria").value(1))
                .andExpect(jsonPath("$.totalOrganizaciones").value(2))
                .andExpect(jsonPath("$.porOrganizacion[0].cantidad").value(2))
                .andExpect(jsonPath("$.porCategoria[0].porcentaje").value(66.67));
    }

    @Test
    void combinaLosTresFiltrosYConservaTodasLasCategoriasDeLaFila() throws Exception {
        var centro = organizacion("Centro");
        var salud = categoria("Salud");
        guardar("Orientación", centro, true, salud, categoria("Empleo"));
        guardar("Orientación norte", organizacion("Norte"), true, salud);
        guardar("Orientación general", centro, true);
        guardar("Comedor", centro, true, salud);

        consultar("USER", """
                {"idCategoria": %d, "idOrganizacion": %d, "busqueda": "  ORIENTACION "}
                """.formatted(salud.getIdCategoria(), centro.getIdOrganizacion()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filtros.busqueda").value("ORIENTACION"))
                .andExpect(jsonPath("$.totalRecursos").value(1))
                .andExpect(jsonPath("$.recursos[0].nombre").value("Orientación"))
                .andExpect(jsonPath("$.totalCategorias").value(2))
                .andExpect(jsonPath("$.porCategoria[1].porcentaje").value(100.0));
    }

    @Test
    void buscaPorDescripcionYAdmiteResultadosVacios() throws Exception {
        guardar("Centro", organizacion("Sur"), true);
        consultar("USER", """
                {"busqueda":"informacion"}
                """).andExpect(jsonPath("$.totalRecursos").value(1));
        consultar("USER", """
                {"busqueda":"inexistente"}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecursos").value(0))
                .andExpect(jsonPath("$.recursos").isEmpty())
                .andExpect(jsonPath("$.porCategoria").isEmpty())
                .andExpect(jsonPath("$.porOrganizacion").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"idCategoria\":0}", "{\"idOrganizacion\":-1}"})
    void rechazaIdentificadoresNoPositivos(String filtros) throws Exception {
        consultar("USER", filtros).andExpect(status().isBadRequest());
    }

    @Test
    void rechazaBusquedaDemasiadoLarga() throws Exception {
        consultar("USER", "{\"busqueda\":\"" + "a".repeat(151) + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void exigeAutenticacionYRolPermitido() throws Exception {
        mvc.perform(post(RUTA).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        consultar("OTRO", "{}").andExpect(status().isForbidden());
    }

    private ResultActions consultar(String rol, String filtros) throws Exception {
        return solicitar(RUTA, rol, filtros);
    }

    private ResultActions solicitar(String ruta, String rol, String filtros) throws Exception {
        return mvc.perform(post(ruta).contentType(APPLICATION_JSON).content(filtros)
                .header("Authorization", bearer("1", rol)));
    }

    private String bearer(String id, String rol) {
        var usuario = UsernamePasswordAuthenticationToken.authenticated(id, null,
                AuthorityUtils.createAuthorityList("ROLE_" + rol));
        return "Bearer " + jwt.emitir(usuario).token();
    }

    @Test
    void csvEscapaComillasSaltosYFormulas() {
        guardar("  =1+1", organizacion("Centro; \"Sur\""), true, categoria("Formación"));
        var datos = informes.generarDatos(new InformeFiltros(null, null, null));
        assertThat(new String(csv.generar(datos), java.nio.charset.StandardCharsets.UTF_8))
                .startsWith("\uFEFFRecurso;Organización;Categorías;Dirección\r\n")
                .contains("\"'  =1+1\";\"Centro; \"\"Sur\"\"\";\"Formación\"");
    }

    @Test
    void protegeAmbasAccionesYRechazaInformesAjenosOInexistentes() throws Exception {
        String base = PDF + "/" + temporales.guardar("2", new byte[1], new byte[1]);
        mvc.perform(get(base + "/csv")).andExpect(status().isUnauthorized());
        mvc.perform(post(base + "/correo")).andExpect(status().isUnauthorized());
        mvc.perform(get(base + "/csv").header("Authorization", bearer("2", "OTRO"))).andExpect(status().isForbidden());
        mvc.perform(get(base + "/csv").header("Authorization", bearer("1", "ADMIN"))).andExpect(status().isNotFound());
        solicitar(base + "/correo", "USER", "{\"email\":\"test@example.invalid\"}").andExpect(status().isNotFound());
        mvc.perform(get(PDF + "/" + java.util.UUID.randomUUID() + "/csv")
                .header("Authorization", bearer("1", "USER"))).andExpect(status().isNotFound());
    }

    @Test
    void validaDestinatarioYControlaCorreoSinConfigurar() throws Exception {
        String ruta = PDF + "/" + temporales.guardar("1", new byte[1], new byte[1]) + "/correo";
        solicitar(ruta, "USER", "{\"email\":\"invalido\"}").andExpect(status().isBadRequest());
        solicitar(ruta, "USER", "{\"email\":\"a@b.es,c@d.es\"}").andExpect(status().isBadRequest());
        solicitar(ruta, "ADMIN", "{\"email\":\"test@example.invalid\"}").andExpect(status().isServiceUnavailable());
    }

    @Test
    void protegeElPdfYValidaAntesDeRenderizar() throws Exception {
        mvc.perform(post(PDF).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        solicitar(PDF, "OTRO", "{}").andExpect(status().isForbidden());
        solicitar(PDF, "USER", "{\"idCategoria\":0}").andExpect(status().isBadRequest());
    }

    @Test
    void motorInaccesibleDevuelve503() {
        var cliente = new JsReportClient("http://127.0.0.1:0");
        var datos = informes.generarDatos(new InformeFiltros(null, null, null));
        assertThatThrownBy(() -> cliente.generarPdf(datos))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode().value()).isEqualTo(503));
    }

    @Test
    @EnabledIfSystemProperty(named = "probarJsReport", matches = "true")
    void generaPdfConJsReportRealDesdeH2() throws Exception {
        var centro = organizacion("Centro vecinal");
        var red = organizacion("Red de apoyo");
        var empleo = categoria("Empleo");
        var salud = categoria("Salud");
        var formacion = categoria("Formación");
        var vivienda = categoria("Vivienda");
        guardar("Aula de informática", centro, true, formacion, empleo);
        guardar("Orientación laboral", centro, true, empleo);
        guardar("Asesoría de alquiler", red, true, vivienda);
        guardar("Taller de bienestar", red, true, salud, formacion);
        guardar("Punto de información", red, true);
        guardar("Recurso inactivo", centro, false, empleo);
        renderizar("sin_filtros", "USER", "{}");
        renderizar("con_filtros", "ADMIN", "{\"idCategoria\":" + empleo.getIdCategoria() + "}");
        renderizar("combinado", "USER", """
                {"idCategoria":%d,"idOrganizacion":%d,"busqueda":"orientacion"}
                """.formatted(empleo.getIdCategoria(), centro.getIdOrganizacion()));
        renderizar("sin_resultados", "USER", "{\"busqueda\":\"inexistente\"}");
        guardar("Consulta de hábitos saludables", red, true, salud);
        renderizar("despues", "USER", "{}");
        for (int i = 1; i <= 65; i++) {
            guardar("Taller de competencias digitales " + i, centro, true, empleo, formacion);
        }
        renderizar("multipagina", "ADMIN", "{}");
    }

    private void renderizar(String caso, String rol, String filtros) throws Exception {
        var respuesta = solicitar(PDF, rol, filtros)
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"informe-recursos.pdf\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse();
        byte[] pdf = respuesta.getContentAsByteArray();
        String id = respuesta.getHeader("X-Informe-Id");
        var exportado = mvc.perform(get(PDF + "/" + id + "/csv").header("Authorization", bearer("1", rol)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsString();
        if (caso.equals("sin_filtros")) assertThat(exportado.lines().count()).isEqualTo(6);
        if (caso.equals("sin_resultados")) assertThat(exportado.lines().count()).isEqualTo(1);
        if (caso.equals("con_filtros")) assertThat(exportado).contains("Aula de informática", "Orientación laboral")
                .doesNotContain("Asesoría", "Taller", "inactivo");
        if (caso.equals("combinado")) assertThat(exportado.lines().count()).isEqualTo(2);
        assertThat(temporales.obtener(java.util.UUID.fromString(id), "1").pdf()).isEqualTo(pdf);
        assertThat(pdf).startsWith((byte) '%', (byte) 'P', (byte) 'D', (byte) 'F');
        Path carpeta = Files.createDirectories(Path.of("target", "informes-h2"));
        Files.write(carpeta.resolve("informe_" + caso + ".pdf"), pdf);
        System.out.println("H2 + jsReport / " + caso + " / HTTP 200 / PDF bytes: " + pdf.length);
    }

    private Organizacion organizacion(String nombre) {
        var organizacion = new Organizacion();
        organizacion.setNombre(nombre);
        return organizaciones.save(organizacion);
    }

    private Categoria categoria(String nombre) {
        var categoria = new Categoria();
        categoria.setNombre(nombre);
        categoria.setSlug(nombre.toLowerCase());
        return categorias.save(categoria);
    }

    private void guardar(String nombre, Organizacion organizacion, boolean activo, Categoria... grupos) {
        var recurso = new Recurso();
        recurso.setNombre(nombre);
        recurso.setDescripcion("Información de prueba");
        if (grupos.length > 0) {
            recurso.setDireccion("Calle de prueba, 12");
        }
        recurso.setOrganizacion(organizacion);
        recurso.setActivo(activo);
        recurso.getCategorias().addAll(List.of(grupos));
        recursos.saveAndFlush(recurso);
    }
}
