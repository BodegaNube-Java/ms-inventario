package cl.duoc.ms_inventario;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integracion: levantan la app completa contra PostgreSQL
 * (en CI lo levanta el workflow; en local, docker compose up -d) y prueban
 * los endpoints por HTTP. Cada test hace rollback al terminar (@Transactional).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InventarioIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    /** Crea un producto con SKU unico y devuelve su id */
    private String crearProducto(int cantidadInicial) throws Exception {
        String sku = "TEST-" + UUID.randomUUID().toString().substring(0, 8);
        String json = """
                {"sku":"%s","nombre":"Producto test","precio":1000,"cantidadInicial":%d}
                """.formatted(sku, cantidadInicial);

        String respuesta = mockMvc.perform(post("/api/v1/catalogo/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(respuesta, "$.id");
    }

    private String jsonReserva(String ordenId, String productoId, int cantidad) {
        return """
                {"ordenId":"%s","items":[{"productoId":"%s","cantidad":%d}]}
                """.formatted(ordenId, productoId, cantidad);
    }

    @Test
    void creaProductoYLoConsulta() throws Exception {
        String id = crearProducto(10);

        mockMvc.perform(get("/api/v1/catalogo/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidadDisponible").value(10))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void productoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/v1/inventario/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void productoConDatosInvalidosDevuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/catalogo/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"\",\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reservarDescuentaStockYEsIdempotente() throws Exception {
        String productoId = crearProducto(10);
        String ordenId = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/inventario/reservar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(ordenId, productoId, 3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RESERVADA"));

        // Repetir la misma orden no debe reservar dos veces
        mockMvc.perform(post("/api/v1/inventario/reservar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(ordenId, productoId, 3)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/inventario/{id}", productoId))
                .andExpect(jsonPath("$.cantidadDisponible").value(7))
                .andExpect(jsonPath("$.cantidadReservada").value(3));
    }

    @Test
    void reservarSinStockSuficienteDevuelve409() throws Exception {
        String productoId = crearProducto(2);

        mockMvc.perform(post("/api/v1/inventario/reservar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(UUID.randomUUID().toString(), productoId, 5)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.faltantes[0].disponible").value(2));
    }

    @Test
    void liberarDevuelveElStock() throws Exception {
        String productoId = crearProducto(10);
        String ordenId = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/inventario/reservar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonReserva(ordenId, productoId, 4)))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/inventario/reservas/{ordenId}", ordenId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/inventario/{id}", productoId))
                .andExpect(jsonPath("$.cantidadDisponible").value(10))
                .andExpect(jsonPath("$.cantidadReservada").value(0));
    }
}
