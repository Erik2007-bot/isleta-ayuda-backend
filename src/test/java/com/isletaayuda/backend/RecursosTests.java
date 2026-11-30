package com.isletaayuda.backend;

import com.isletaayuda.backend.model.Categoria;
import com.isletaayuda.backend.model.Organizacion;
import com.isletaayuda.backend.model.Recurso;
import com.isletaayuda.backend.repository.CategoriaRepository;
import com.isletaayuda.backend.repository.OrganizacionRepository;
import com.isletaayuda.backend.repository.RecursoRepository;
import com.isletaayuda.backend.security.JwtService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Set;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.location=classpath:persistence-test.properties",
        "spring.datasource.url=jdbc:h2:mem:recursos_test;MODE=MariaDB;DB_CLOSE_DELAY=-1",
        "spring.jpa.open-in-view=false",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureMockMvc
class RecursosTests extends SeguridadTestSupport {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RecursoRepository recursos;

    @Autowired
    private OrganizacionRepository organizaciones;

    @Autowired
    private CategoriaRepository categorias;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private JwtService jwtService;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void limpiarDatos() {
        recursos.deleteAll();
        categorias.deleteAll();
        organizaciones.deleteAll();
    }

    @Test
    void listaActivosSinJwtConDtosYUnaSolaConsulta() throws Exception {
        Organizacion organizacion = guardarOrganizacion("Asociacion de ayuda");
        Categoria vivienda = guardarCategoria("Vivienda", "vivienda");
        Categoria alimentos = guardarCategoria("Alimentacion", "alimentacion");
        Recurso recurso = guardarRecurso("Comedor", true, organizacion, Set.of(vivienda, alimentos));
        guardarRecurso("Orientacion", true, guardarOrganizacion("Otra asociacion"), Set.of(vivienda));
        var estadisticas = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        estadisticas.clear();

        mvc.perform(get("/api/recursos"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].length()").value(9))
                .andExpect(jsonPath("$[0].id").value(recurso.getIdRecurso()))
                .andExpect(jsonPath("$[0].nombre").value("Comedor"))
                .andExpect(jsonPath("$[0].descripcion").value("Descripcion de Comedor"))
                .andExpect(jsonPath("$[0].direccion").value("Calle de prueba 1"))
                .andExpect(jsonPath("$[0].telefono").value("928123456"))
                .andExpect(jsonPath("$[0].web").value("https://example.invalid"))
                .andExpect(jsonPath("$[0].horario").value("Lunes a viernes"))
                .andExpect(jsonPath("$[0].organizacion.id").value(organizacion.getIdOrganizacion()))
                .andExpect(jsonPath("$[0].organizacion.nombre").value("Asociacion de ayuda"))
                .andExpect(jsonPath("$[0].categorias.length()").value(2))
                .andExpect(jsonPath("$[0].categorias[0].id").value(alimentos.getIdCategoria()))
                .andExpect(jsonPath("$[0].categorias[0].nombre").value("Alimentacion"))
                .andExpect(jsonPath("$[0].categorias[0].slug").value("alimentacion"))
                .andExpect(jsonPath("$[0].categorias[1].nombre").value("Vivienda"))
                .andExpect(cookie().doesNotExist("JSESSIONID"));

        assertThat(estadisticas.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void devuelveListaVaciaSinRecursos() throws Exception {
        mvc.perform(get("/api/recursos"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void excluyeRecursosInactivos() throws Exception {
        Organizacion organizacion = guardarOrganizacion("Asociacion");
        guardarRecurso("Inactivo", false, organizacion, Set.of());
        Recurso activo = guardarRecurso("Activo", true, organizacion, Set.of());

        mvc.perform(get("/api/recursos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(activo.getIdRecurso()))
                .andExpect(jsonPath("$[0].categorias").isEmpty());

        recursos.deleteById(activo.getIdRecurso());
        mvc.perform(get("/api/recursos"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void ordenaPorNombreYDesempataPorIdentificador() throws Exception {
        Organizacion organizacion = guardarOrganizacion("Asociacion");
        Recurso ultimo = guardarRecurso("Zeta", true, organizacion, Set.of());
        Recurso primero = guardarRecurso("Ayuda", true, organizacion, Set.of());
        Recurso segundo = guardarRecurso("Ayuda", true, organizacion, Set.of());
        primero.setDireccion(null);
        primero.setTelefono(null);
        primero.setWeb(null);
        primero.setHorario(null);
        recursos.saveAndFlush(primero);

        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(get("/api/recursos"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(3))
                    .andExpect(jsonPath("$[0].id").value(primero.getIdRecurso()))
                    .andExpect(jsonPath("$[1].id").value(segundo.getIdRecurso()))
                    .andExpect(jsonPath("$[2].id").value(ultimo.getIdRecurso()))
                    .andExpect(jsonPath("$[0].categorias").isEmpty());
        }
    }

    @Test
    void adminCreaActualizaYEliminaUnRecursoConRelaciones() throws Exception {
        String admin = bearer("ADMIN");
        Integer organizacion = guardarOrganizacion("Asociacion").getIdOrganizacion();
        Integer otraOrganizacion = guardarOrganizacion("Otra asociacion").getIdOrganizacion();
        Integer alimentos = guardarCategoria("Alimentos", "alimentos").getIdCategoria();
        Integer vivienda = guardarCategoria("Vivienda", "vivienda").getIdCategoria();

        var creado = mvc.perform(post("/api/recursos").header("Authorization", admin)
                        .contentType(APPLICATION_JSON)
                        .content(solicitud("Comedor", true, organizacion, Set.of(alimentos, vivienda))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Comedor"))
                .andExpect(jsonPath("$.organizacion.id").value(organizacion))
                .andExpect(jsonPath("$.categorias.length()").value(2))
                .andReturn().getResponse();
        int id = json.readTree(creado.getContentAsString()).get("id").asInt();
        String ruta = "/api/recursos/" + id;
        assertThat(creado.getHeader("Location")).isEqualTo(ruta);

        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categorias[0].id").value(alimentos))
                .andExpect(jsonPath("$.categorias[1].id").value(vivienda));

        mvc.perform(put(ruta).header("Authorization", admin).contentType(APPLICATION_JSON)
                        .content(solicitud("Alojamiento", true, otraOrganizacion, Set.of(vivienda))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nombre").value("Alojamiento"));
        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Alojamiento"))
                .andExpect(jsonPath("$.organizacion.id").value(otraOrganizacion))
                .andExpect(jsonPath("$.categorias.length()").value(1))
                .andExpect(jsonPath("$.categorias[0].id").value(vivienda));

        mvc.perform(delete(ruta).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get(ruta)).andExpect(status().isNotFound());
        assertThat(recursos.findById(id)).isEmpty();
        assertThat(organizaciones.count()).isEqualTo(2);
        assertThat(categorias.count()).isEqualTo(2);
    }

    @Test
    void detallePublicoOcultaInactivosYDevuelve404SiNoExiste() throws Exception {
        Organizacion organizacion = guardarOrganizacion("Asociacion");
        Recurso inactivo = guardarRecurso("Inactivo", false, organizacion, Set.of());
        mvc.perform(get("/api/recursos/{id}", inactivo.getIdRecurso())).andExpect(status().isNotFound());
        mvc.perform(get("/api/recursos/{id}", Integer.MAX_VALUE)).andExpect(status().isNotFound());
        mvc.perform(get("/api/recursos/no-es-un-id")).andExpect(status().isBadRequest());
    }

    @Test
    void validaCamposObligatoriosLongitudesEIdentificadores() throws Exception {
        String body = json.writeValueAsString(Map.of("nombre", "   ", "telefono", "1".repeat(26),
                "idOrganizacion", 0, "idsCategorias", Set.of(-1)));
        mvc.perform(post("/api/recursos").header("Authorization", bearer("ADMIN"))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.descripcion").exists())
                .andExpect(jsonPath("$.errores.telefono").exists())
                .andExpect(jsonPath("$.errores.activo").exists())
                .andExpect(jsonPath("$.errores.idOrganizacion").exists());
        assertThat(recursos.count()).isZero();
    }

    @Test
    void rechazaRelacionesInexistentesSinCambiarElRecurso() throws Exception {
        String admin = bearer("ADMIN");
        Organizacion organizacion = guardarOrganizacion("Asociacion");
        Categoria categoria = guardarCategoria("Vivienda", "vivienda");
        Recurso recurso = guardarRecurso("Original", true, organizacion, Set.of(categoria));
        String ruta = "/api/recursos/" + recurso.getIdRecurso();

        mvc.perform(post("/api/recursos").header("Authorization", admin)
                        .contentType(APPLICATION_JSON)
                        .content(solicitud("Nuevo", true, Integer.MAX_VALUE, Set.of())))
                .andExpect(status().isBadRequest());
        mvc.perform(put(ruta).header("Authorization", admin)
                        .contentType(APPLICATION_JSON)
                        .content(solicitud("Cambiado", true, organizacion.getIdOrganizacion(),
                                Set.of(categoria.getIdCategoria(), Integer.MAX_VALUE))))
                .andExpect(status().isBadRequest());

        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Original"))
                .andExpect(jsonPath("$.categorias[0].id").value(categoria.getIdCategoria()));
        assertThat(recursos.count()).isEqualTo(1);
    }

    @Test
    void devuelve404AlActualizarOEliminarUnRecursoInexistente() throws Exception {
        String admin = bearer("ADMIN");
        Integer organizacion = guardarOrganizacion("Asociacion").getIdOrganizacion();
        String ruta = "/api/recursos/" + Integer.MAX_VALUE;
        mvc.perform(put(ruta).header("Authorization", admin).contentType(APPLICATION_JSON)
                        .content(solicitud("Comedor", true, organizacion, Set.of())))
                .andExpect(status().isNotFound());
        mvc.perform(delete(ruta).header("Authorization", admin)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "DELETE"})
    void escrituraRequiereJwtDeAdmin(String metodo) throws Exception {
        String ruta = metodo.equals("POST") ? "/api/recursos" : "/api/recursos/1";
        mvc.perform(request(HttpMethod.valueOf(metodo), ruta))
                .andExpect(status().isUnauthorized());
        mvc.perform(request(HttpMethod.valueOf(metodo), ruta).header("Authorization", bearer("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsPermiteDeleteDesdeElOrigenConfigurado() throws Exception {
        mvc.perform(options("/api/recursos/1").header("Origin", FRONTEND)
                        .header("Access-Control-Request-Method", "DELETE")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONTEND));
    }

    private String solicitud(String nombre, boolean activo, Integer organizacion, Set<Integer> categorias) {
        return json.writeValueAsString(Map.of("nombre", nombre, "descripcion", "Descripcion de " + nombre,
                "activo", activo, "idOrganizacion", organizacion, "idsCategorias", categorias));
    }

    private String bearer(String rol) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated("1", null,
                AuthorityUtils.createAuthorityList("ROLE_" + rol));
        return "Bearer " + jwtService.emitir(authentication).token();
    }

    private Organizacion guardarOrganizacion(String nombre) {
        Organizacion organizacion = new Organizacion();
        organizacion.setNombre(nombre);
        return organizaciones.saveAndFlush(organizacion);
    }

    private Categoria guardarCategoria(String nombre, String slug) {
        Categoria categoria = new Categoria();
        categoria.setNombre(nombre);
        categoria.setSlug(slug);
        return categorias.saveAndFlush(categoria);
    }

    private Recurso guardarRecurso(String nombre, boolean activo, Organizacion organizacion,
                                   Set<Categoria> categoriasRecurso) {
        Recurso recurso = new Recurso();
        recurso.setNombre(nombre);
        recurso.setDescripcion("Descripcion de " + nombre);
        recurso.setDireccion("Calle de prueba 1");
        recurso.setTelefono("928123456");
        recurso.setWeb("https://example.invalid");
        recurso.setHorario("Lunes a viernes");
        recurso.setActivo(activo);
        recurso.setOrganizacion(organizacion);
        recurso.getCategorias().addAll(categoriasRecurso);
        return recursos.saveAndFlush(recurso);
    }
}
