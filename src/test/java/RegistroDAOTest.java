import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistroDAOTest {

    @TempDir
    Path carpeta;

    private RegistroDAO dao;
    private Path db;

    private static final String[] PERRO = {"Juan", "Pérez", "5551234567", "juan@mail.com", "Calle 1",
            "Firulais", "Perro", "Labrador", "Macho", "3", "4.2", "Café", "2026-12-20", "Vacunación", "Sano"};
    private static final String[] GATO = {"Ana", "López", "5557654321", "ana@mail.com", "Av 2",
            "Mishi", "Gato", "Siamés", "Hembra", "2.5", "3", "Blanco", "2026-12-21", "100% revisión", ""};

    @BeforeEach
    void abrirBase() throws Exception {
        db = carpeta.resolve("prueba.db");
        dao = new RegistroDAO(db);
    }

    private int idDe(String texto) throws Exception {
        List<Object[]> filas = dao.buscar(texto);
        assertFalse(filas.isEmpty(), "no se encontró: " + texto);
        return (Integer) filas.get(0)[0];
    }

    private String tipoColumna(String columna) throws Exception {
        try (Connection cn = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement st = cn.createStatement();
             ResultSet rs = st.executeQuery("SELECT typeof(" + columna + ") FROM registros LIMIT 1")) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    @Test
    void insertaYBuscaRegistros() throws Exception {
        dao.insertar(PERRO);
        dao.insertar(GATO);
        assertEquals(2, dao.buscar("").size());
        assertEquals("Mishi", dao.buscar("").get(0)[6], "el más reciente va primero");
        assertEquals(1, dao.buscar("Firulais").size());
        assertTrue(dao.buscar("zzzz").isEmpty());
    }

    @Test
    void edadYPesoSeGuardanComoNumero() throws Exception {
        dao.insertar(PERRO);
        assertEquals("real", tipoColumna("edad"));
        assertEquals("real", tipoColumna("peso"));
    }

    @Test
    void edadYPesoSeMuestranSinCerosSobrantes() throws Exception {
        dao.insertar(GATO); // edad 2.5, peso 3.0
        Object[] fila = dao.buscar("").get(0);
        assertEquals("2.5", fila[10], "edad");
        assertEquals("3", fila[11], "peso: 3.0 se muestra como 3");
    }

    @Test
    void aceptaComaDecimalAlGuardar() throws Exception {
        String[] valores = PERRO.clone();
        valores[10] = "4,2";
        dao.insertar(valores);
        assertEquals("4.2", dao.buscar("").get(0)[11]);
    }

    @Test
    void buscarTrataLosComodinesComoTextoNormal() throws Exception {
        dao.insertar(PERRO);
        dao.insertar(GATO);
        assertEquals(1, dao.buscar("%").size(), "solo 100% revisión");
        dao.insertar(new String[]{"Luis", "Ruiz", "5550000000", "luis@mail.com", "Calle 3",
                "Rex_bob", "Perro", "Mestizo", "Macho", "5", "20", "Negro", "2026-12-22", "Herida\\pata", ""});
        assertEquals(1, dao.buscar("_").size(), "solo Rex_bob");
        assertEquals(1, dao.buscar("\\").size(), "solo Herida\\pata");
    }

    @Test
    void actualizaUnRegistro() throws Exception {
        dao.insertar(GATO);
        int id = idDe("Mishi");
        String[] cambio = GATO.clone();
        cambio[9] = "3";
        cambio[13] = "Control";
        dao.actualizar(id, cambio);
        Object[] fila = dao.buscar("Mishi").get(0);
        assertEquals("3", fila[10]);
        assertEquals("Control", fila[14]);
        assertEquals(1, dao.buscar("").size());
    }

    @Test
    void eliminaUnRegistro() throws Exception {
        dao.insertar(PERRO);
        dao.insertar(GATO);
        dao.eliminar(idDe("Mishi"));
        assertEquals(1, dao.buscar("").size());
        assertTrue(dao.buscar("Mishi").isEmpty());
    }

    @Test
    void laInyeccionSqlNoAfectaLaTabla() throws Exception {
        String[] malicioso = PERRO.clone();
        malicioso[0] = "x'); DROP TABLE registros; --";
        dao.insertar(malicioso);
        dao.insertar(GATO);
        assertEquals(2, dao.buscar("").size());
        assertEquals(1, dao.buscar("'").size());
    }

    @Test
    void migraUnaBaseDeLaVersionAnterior() throws Exception {
        Path antigua = carpeta.resolve("antigua.db");
        try (Connection cn = DriverManager.getConnection("jdbc:sqlite:" + antigua);
             Statement st = cn.createStatement()) {
            // Esquema de la versión anterior: edad y peso eran TEXT.
            st.execute("CREATE TABLE registros (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "nombre_dueno TEXT, apellido_dueno TEXT, telefono TEXT, correo TEXT, direccion TEXT, "
                    + "nombre_mascota TEXT, especie TEXT, raza TEXT, sexo TEXT, edad TEXT, peso TEXT, "
                    + "color TEXT, fecha_consulta TEXT, motivo TEXT, diagnostico TEXT)");
            st.execute("INSERT INTO registros (nombre_dueno, apellido_dueno, telefono, correo, direccion, "
                    + "nombre_mascota, especie, raza, sexo, edad, peso, color, fecha_consulta, motivo, diagnostico) "
                    + "VALUES ('Juan','Pérez','5551234567','juan@mail.com','Calle 1','Firulais','Perro',"
                    + "'Labrador','Macho','3','4.2','Café','2026-12-20','Vacunación','Sano')");
        }

        RegistroDAO migrado = new RegistroDAO(antigua);

        List<Object[]> filas = migrado.buscar("");
        assertEquals(1, filas.size(), "el registro no se pierde");
        assertEquals("Firulais", filas.get(0)[6]);
        assertEquals("3", filas.get(0)[10]);
        assertEquals("4.2", filas.get(0)[11]);
        try (Connection cn = DriverManager.getConnection("jdbc:sqlite:" + antigua);
             Statement st = cn.createStatement();
             ResultSet rs = st.executeQuery("SELECT typeof(edad) FROM registros")) {
            assertTrue(rs.next());
            assertEquals("real", rs.getString(1));
        }
        // Abrir de nuevo no debe volver a migrar ni romper nada.
        assertEquals(1, new RegistroDAO(antigua).buscar("").size());
    }

    @Test
    void respaldarCreaUnaCopiaConLosDatos() throws Exception {
        dao.insertar(PERRO);
        dao.insertar(GATO);
        Path copia = dao.respaldar();

        assertTrue(Files.exists(copia));
        assertEquals(copia.getParent().getFileName().toString(), "clinica_veterinaria_respaldos");
        assertTrue(copia.getFileName().toString().startsWith("clinica_"));
        RegistroDAO abierta = new RegistroDAO(copia);
        assertEquals(2, abierta.buscar("").size());
    }

    @Test
    void dosRespaldosSeguidosNoSeSobrescriben() throws Exception {
        Path primero = dao.respaldar();
        Path segundo = dao.respaldar();
        assertNotEquals(primero, segundo);
        assertTrue(Files.exists(primero) && Files.exists(segundo));
    }

    @Test
    void respaldoAutomaticoSoloUnaVezAlDia() throws Exception {
        assertNotNull(dao.respaldarDelDiaSiFalta(), "la primera vez crea el respaldo");
        assertNull(dao.respaldarDelDiaSiFalta(), "la segunda vez del mismo día no crea otro");
    }
}
