package com.codigofacilito.turnos;

import com.codigofacilito.turnos.client.Feriado;
import com.codigofacilito.turnos.client.FeriadosClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test de humo para que los alumnos vean que la API responde.
 * El testing en profundidad es el Módulo 9.
 *
 * - Perfil "test": base H2 en memoria (src/test/resources/application-test.properties).
 * - FeriadosClient es un mock: los tests no dependen de internet ni de la API de Nager.Date.
 *   Si no se le indica nada, devuelve una lista vacía (ningún feriado).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TurnoControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    FeriadosClient feriadosClient;

    private String turno(String fechaHora) {
        return """
                {"cliente":"Ana Pérez","servicio":"Corte de pelo","fechaHora":"%s"}
                """.formatted(fechaHora);
    }

    @Test
    void crearTurnoDevuelve201ConLocation() throws Exception {
        mockMvc.perform(post("/api/turnos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(turno("2030-03-12T10:30:00"))) // martes
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));
    }

    @Test
    void turnoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/turnos/9999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void turnoFueraDeHorarioLaboralDevuelve400() throws Exception {
        mockMvc.perform(post("/api/turnos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(turno("2030-03-10T10:30:00"))) // domingo
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.fechaHora").value("Los turnos son de lunes a sábado, de 9 a 19 hs"));
    }

    @Test
    void turnoEnFeriadoDevuelve422() throws Exception {
        LocalDate feriado = LocalDate.of(2031, 3, 24); // lunes
        when(feriadosClient.feriados(eq(2031), anyString()))
                .thenReturn(List.of(new Feriado(feriado, "Día de la Memoria", "Memorial Day")));

        mockMvc.perform(post("/api/turnos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(turno("2031-03-24T10:30:00")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.feriado").value("Día de la Memoria"));
    }
}
