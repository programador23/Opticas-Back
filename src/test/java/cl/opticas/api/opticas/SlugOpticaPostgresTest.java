package cl.opticas.api.opticas;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "AGENDA_TEST_DB_URL", matches = ".+")
class SlugOpticaPostgresTest {
    private Connection conectar() throws Exception {
        String url = System.getenv("AGENDA_TEST_DB_URL");
        if (!url.matches("jdbc:postgresql://[^/]+/opticas_agenda_test(?:\\?.*)?"))
            throw new IllegalStateException("Solo se permite la base aislada opticas_agenda_test");
        return DriverManager.getConnection(url, System.getenv("AGENDA_TEST_DB_USER"),
                System.getenv("AGENDA_TEST_DB_PASSWORD"));
    }

    @Test
    void migracionYAsignacionConcurrente() throws Exception {
        String schema = "slug_test_" + UUID.randomUUID().toString().replace("-", "");
        var config = Flyway.configure().dataSource(System.getenv("AGENDA_TEST_DB_URL"),
                System.getenv("AGENDA_TEST_DB_USER"), System.getenv("AGENDA_TEST_DB_PASSWORD"))
                .schemas(schema).defaultSchema(schema);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            try (Connection c = conectar()) {
                // Validar el destino antes de que Flyway cree cualquier objeto.
            }
            config.target("5").load().migrate();
            try (Connection c = conectar(); var sql = c.createStatement()) {
                sql.execute("SET search_path TO " + schema);
                sql.execute("""
                        INSERT INTO opticas(nombre, rut_empresa, direccion, comuna) VALUES
                        ('Clínica Ñuñoa', 'TEST1', 'TEST', 'TEST'),
                        ('Clinica Nunoa-2', 'TEST2', 'TEST', 'TEST'),
                        ('Clínica Nunoa', 'TEST3', 'TEST', 'TEST'),
                        ('***', 'TEST4', 'TEST', 'TEST'),
                        ('!!!', 'TEST5', 'TEST', 'TEST')
                        """);
            }
            config.target("6").load().migrate();
            try (Connection c = conectar(); var sql = c.createStatement()) {
                sql.execute("SET search_path TO " + schema);
                try (ResultSet r = sql.executeQuery(
                        "SELECT slug FROM opticas WHERE rut_empresa LIKE 'TEST%' ORDER BY id")) {
                    for (String esperado : List.of("clinica-nunoa", "clinica-nunoa-2",
                            "clinica-nunoa-3", "optica", "optica-2")) {
                        assertTrue(r.next());
                        assertEquals(esperado, r.getString(1));
                    }
                    assertFalse(r.next());
                }
                sql.execute("UPDATE opticas SET nombre = 'Renombrada' WHERE rut_empresa = 'TEST1'");
                try (ResultSet r = sql.executeQuery("SELECT slug FROM opticas WHERE rut_empresa = 'TEST1'")) {
                    assertTrue(r.next());
                    assertEquals("clinica-nunoa", r.getString(1));
                }
                try (ResultSet r = sql.executeQuery("SELECT optica_slug_base('  ÁÉÍÓÚ Ñandú -- ')")) {
                    assertTrue(r.next());
                    assertEquals("aeiou-nandu", r.getString(1));
                }
            }
            CyclicBarrier inicio = new CyclicBarrier(2);
            Callable<String> crear = () -> {
                try (Connection c = conectar(); var sql = c.createStatement()) {
                    c.setAutoCommit(false);
                    sql.execute("SET search_path TO " + schema);
                    inicio.await(10, TimeUnit.SECONDS);
                    String rut = UUID.randomUUID().toString().substring(0, 12);
                    String slug;
                    try (var insert = c.prepareStatement("""
                            INSERT INTO opticas(nombre, slug, rut_empresa, direccion, comuna)
                            VALUES ('Concurrente', optica_generar_slug('Concurrente'), ?, 'TEST', 'TEST')
                            RETURNING slug
                            """)) {
                        insert.setString(1, rut);
                        try (ResultSet r = insert.executeQuery()) {
                            assertTrue(r.next());
                            slug = r.getString(1);
                        }
                    }
                    c.commit();
                    return slug;
                }
            };
            Future<String> primero = hilos.submit(crear);
            Future<String> segundo = hilos.submit(crear);
            assertEquals(List.of("concurrente", "concurrente-2"), List.of(
                    primero.get(20, TimeUnit.SECONDS), segundo.get(20, TimeUnit.SECONDS))
                    .stream().sorted().toList());
        } finally {
            hilos.shutdownNow();
            hilos.awaitTermination(20, TimeUnit.SECONDS);
            try (Connection c = conectar(); var sql = c.createStatement()) {
                sql.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }
}
