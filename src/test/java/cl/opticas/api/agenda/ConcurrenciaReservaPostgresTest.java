package cl.opticas.api.agenda;

import cl.opticas.api.agenda.dto.SolicitudProfesional;
import cl.opticas.api.agenda.dto.SolicitudReservaPublica;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Rut;
import cl.opticas.api.opticas.ServicioOpticas;
import cl.opticas.api.opticas.dto.SolicitudOptica;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "AGENDA_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = "spring.flyway.enabled=false")
class ConcurrenciaReservaPostgresTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired ServicioProfesionales profesionales;
    @Autowired ServicioAgenda agenda;
    @Autowired ServicioOpticas opticas;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("AGENDA_TEST_DB_URL");
        if (url == null || !url.matches("jdbc:postgresql://[^/]+/opticas_agenda_test(?:\\?.*)?"))
            throw new IllegalStateException("Solo se permite una base aislada llamada opticas_agenda_test");
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> System.getenv("AGENDA_TEST_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("AGENDA_TEST_DB_PASSWORD"));
    }

    @Test
    void reservasSimultaneasSoloUnaGana() throws Exception {
        Long opticaId = jdbc.queryForObject("""
                INSERT INTO opticas (nombre, slug, rut_empresa, direccion, comuna, activa)
                VALUES ('Prueba concurrencia', optica_generar_slug('Prueba concurrencia'),
                        'TEST', 'TEST', 'TEST', true) RETURNING id
                """, Long.class);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            long profesionalId = profesionales.guardar(opticaId, null, new SolicitudProfesional("Profesional",
                    30, true, List.of(new SolicitudProfesional.Bloque(1, "09:00", "10:00")))).id();
            LocalDate fecha = LocalDate.now(ServicioProfesionales.ZONA).plusWeeks(2)
                    .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
            SolicitudReservaPublica solicitud = new SolicitudReservaPublica(profesionalId, fecha, "09:00",
                    "Prueba", "12345678-5", "123");
            CyclicBarrier inicio = new CyclicBarrier(2);
            Long sucursalId = jdbc.queryForObject(
                    "SELECT id FROM sucursales WHERE optica_id = ? AND es_matriz", Long.class, opticaId);
            Callable<Integer> reservar = () -> {
                inicio.await(10, TimeUnit.SECONDS);
                try {
                    agenda.reservar(opticaId, sucursalId, solicitud);
                    return 201;
                } catch (ApiException ex) {
                    return ex.getEstado().value();
                }
            };
            Future<Integer> primera = hilos.submit(reservar);
            Future<Integer> segunda = hilos.submit(reservar);
            assertEquals(List.of(201, 409), List.of(primera.get(20, TimeUnit.SECONDS),
                    segunda.get(20, TimeUnit.SECONDS)).stream().sorted().toList());
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM citas WHERE optica_id = ?", Integer.class, opticaId));
        } finally {
            hilos.shutdownNow();
            hilos.awaitTermination(20, TimeUnit.SECONDS);
            jdbc.update("DELETE FROM citas WHERE optica_id = ?", opticaId);
            jdbc.update("DELETE FROM profesionales_agenda WHERE optica_id = ?", opticaId);
            jdbc.update("DELETE FROM opticas WHERE id = ?", opticaId);
        }
    }

    @Test
    void altasConcurrentesAsignanSlugsSinColision() throws Exception {
        String nombre = "Prueba " + UUID.randomUUID().toString().replace("-", "");
        String base = nombre.toLowerCase().replace(' ', '-');
        int cuerpo = ThreadLocalRandom.current().nextInt(40000000, 80000000);
        String rut1 = cuerpo + "-" + Rut.calcularDv(Integer.toString(cuerpo));
        String rut2 = (cuerpo + 1) + "-" + Rut.calcularDv(Integer.toString(cuerpo + 1));
        jdbc.update("""
                INSERT INTO opticas(nombre, slug, rut_empresa, direccion, comuna)
                VALUES (?, ?, ?, 'TEST', 'TEST')
                """, nombre + " 2", base + "-2", "X" + UUID.randomUUID().toString().substring(0, 10));
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier inicio = new CyclicBarrier(2);
            Callable<String> primera = () -> crearOptica(inicio, nombre, rut1);
            Callable<String> segunda = () -> crearOptica(inicio, nombre, rut2);
            Future<String> a = hilos.submit(primera);
            Future<String> b = hilos.submit(segunda);
            assertEquals(List.of(base, base + "-3"), List.of(a.get(30, TimeUnit.SECONDS),
                    b.get(30, TimeUnit.SECONDS)).stream().sorted().toList());
        } finally {
            hilos.shutdownNow();
            hilos.awaitTermination(30, TimeUnit.SECONDS);
            List<Long> ids = jdbc.queryForList("SELECT id FROM opticas WHERE slug IN (?, ?, ?)",
                    Long.class, base, base + "-2", base + "-3");
            for (Long id : ids) {
                jdbc.update("DELETE FROM usuarios WHERE optica_id = ?", id);
                jdbc.update("DELETE FROM correlativos WHERE optica_id = ?", id);
                jdbc.update("DELETE FROM opticas WHERE id = ?", id);
            }
        }
    }

    private String crearOptica(CyclicBarrier inicio, String nombre, String rut) throws Exception {
        inicio.await(10, TimeUnit.SECONDS);
        var solicitud = new SolicitudOptica(nombre, rut, "TEST", "TEST", null, null, "Administrador",
                UUID.randomUUID() + "@test.invalid", "password123", null);
        long id = opticas.crear(solicitud).id();
        return opticas.enlace(id).slug();
    }
}
