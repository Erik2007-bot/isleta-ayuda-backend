package com.isletaayuda.backend;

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
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.config.location=classpath:persistence-test.properties",
        "spring.datasource.url=jdbc:h2:mem:categorias_test;MODE=MariaDB;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class CategoriasTests extends SeguridadTestSupport {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CategoriaRepository categorias;

    @Autowired
    private RecursoRepository recursos;

    @Autowired
    private OrganizacionRepository organizaciones;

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
    void adminCreaActualizaYEliminaYLasConsultasSonPublicas() throws Exception {
        String ruta = crearCategoria("Vivienda", "vivienda");
        mvc.perform(get("/api/categorias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Vivienda"))
                .andExpect(jsonPath("$[0].slug").value("vivienda"));
        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Descripción de prueba"));

        mvc.perform(put(ruta).header("Authorization", bearer("ADMIN")).contentType(APPLICATION_JSON)
                        .content(solicitud("Alojamiento", "alojamiento")))
                .andExpect(status().isOk());
        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Alojamiento"))
                .andExpect(jsonPath("$.slug").value("alojamiento"));

        mvc.perform(delete(ruta).header("Authorization", bearer("ADMIN"))).andExpect(status().isNoContent());
        mvc.perform(get(ruta)).andExpect(status().isNotFound());
        assertThat(categorias.count()).isZero();
    }

    @Test
    void devuelve404AlActualizarOEliminarUnaCategoriaInexistente() throws Exception {
        String ruta = "/api/categorias/1";
        mvc.perform(put(ruta).header("Authorization", bearer("ADMIN")).contentType(APPLICATION_JSON)
                        .content(solicitud("Vivienda", "vivienda")))
                .andExpect(status().isNotFound());
        mvc.perform(delete(ruta).header("Authorization", bearer("ADMIN"))).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"nombre\":\"  \",\"slug\":\"  \"}"})
    void exigeNombreYSlug(String body) throws Exception {
        mvc.perform(post("/api/categorias").header("Authorization", bearer("ADMIN"))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.slug").exists());
        assertThat(categorias.count()).isZero();
    }

    @Test
    void limitaNombreYSlugA100CaracteresAlActualizar() throws Exception {
        String ruta = crearCategoria("Vivienda", "vivienda");
        mvc.perform(put(ruta).header("Authorization", bearer("ADMIN")).contentType(APPLICATION_JSON)
                        .content(solicitud("a".repeat(101), "b".repeat(101))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.slug").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nombre", "slug"})
    void devuelve409SiElNombreOSlugYaExiste(String campo) throws Exception {
        crearCategoria("Vivienda", "vivienda");
        String ruta = crearCategoria("Alimentos", "alimentos");
        String body = solicitud(campo.equals("nombre") ? "Vivienda" : "Otro nombre",
                campo.equals("slug") ? "vivienda" : "otro-slug");
        mvc.perform(post("/api/categorias").header("Authorization", bearer("ADMIN"))
                        .contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(put(ruta).header("Authorization", bearer("ADMIN")).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(get(ruta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Alimentos"))
                .andExpect(jsonPath("$.slug").value("alimentos"));
        assertThat(categorias.count()).isEqualTo(2);
    }

    @Test
    void impideEliminarUnaCategoriaAsociadaInclusoAUnRecursoInactivo() throws Exception {
        String ruta = crearCategoria("Vivienda", "vivienda");
        var categoria = categorias.findAll().getFirst();
        Organizacion organizacion = new Organizacion();
        organizacion.setNombre("Asociación");
        Recurso recurso = new Recurso();
        recurso.setNombre("Alojamiento");
        recurso.setDescripcion("Alojamiento temporal");
        recurso.setActivo(false);
        recurso.setOrganizacion(organizaciones.saveAndFlush(organizacion));
        recurso.getCategorias().add(categoria);
        Integer idRecurso = recursos.saveAndFlush(recurso).getIdRecurso();

        mvc.perform(delete(ruta).header("Authorization", bearer("ADMIN"))).andExpect(status().isConflict());
        mvc.perform(get(ruta)).andExpect(status().isOk());
        assertThat(recursos.existsByCategorias_IdCategoria(categoria.getIdCategoria())).isTrue();

        recursos.deleteById(idRecurso);
        mvc.perform(delete(ruta).header("Authorization", bearer("ADMIN"))).andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "DELETE"})
    void escrituraRequiereJwtDeAdmin(String metodo) throws Exception {
        String ruta = metodo.equals("POST") ? "/api/categorias" : "/api/categorias/1";
        mvc.perform(request(HttpMethod.valueOf(metodo), ruta)).andExpect(status().isUnauthorized());
        mvc.perform(request(HttpMethod.valueOf(metodo), ruta).header("Authorization", bearer("USER")))
                .andExpect(status().isForbidden());
    }

    private String crearCategoria(String nombre, String slug) throws Exception {
        var respuesta = mvc.perform(post("/api/categorias").header("Authorization", bearer("ADMIN"))
                        .contentType(APPLICATION_JSON).content(solicitud(nombre, slug)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value(nombre))
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(header().exists("Location"))
                .andReturn().getResponse();
        return respuesta.getHeader("Location");
    }

    private String solicitud(String nombre, String slug) {
        return json.writeValueAsString(Map.of("nombre", nombre, "slug", slug, "descripcion", "Descripción de prueba"));
    }

    private String bearer(String rol) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated("1", null,
                AuthorityUtils.createAuthorityList("ROLE_" + rol));
        return "Bearer " + jwtService.emitir(authentication).token();
    }
}
