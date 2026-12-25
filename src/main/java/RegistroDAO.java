import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Acceso a la base de datos SQLite de la clínica.
 * Todas las consultas usan PreparedStatement para evitar inyección SQL.
 * Edad y peso se guardan como número (REAL); el resto, como texto.
 */
public class RegistroDAO {

    /** Columnas de la tabla, en el mismo orden que el formulario. */
    static final String[] COLUMNAS = {
        "nombre_dueno", "apellido_dueno", "telefono", "correo", "direccion",
        "nombre_mascota", "especie", "raza", "sexo", "edad",
        "peso", "color", "fecha_consulta", "motivo", "diagnostico"
    };

    private static final String TABLA = "registros";
    private static final String CARPETA_RESPALDOS = "clinica_veterinaria_respaldos";
    private static final String PREFIJO_RESPALDO = "clinica_";
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter FORMATO_DIA = DateTimeFormatter.BASIC_ISO_DATE;

    private static final String SELECT_BASE =
            "SELECT id, " + String.join(", ", COLUMNAS) + " FROM " + TABLA;

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Path archivo;
    private final String url;

    /** Abre (o crea) la base de datos en la carpeta de usuario. */
    public RegistroDAO() throws SQLException {
        this(Paths.get(System.getProperty("user.home"), "clinica_veterinaria.db"));
    }

    /** Abre (o crea) la base de datos en la ruta indicada. */
    public RegistroDAO(Path archivo) throws SQLException {
        this.archivo = archivo.toAbsolutePath();
        this.url = "jdbc:sqlite:" + this.archivo;
        crearTablaOMigrar();
    }

    private static boolean esNumerica(int indice) {
        String columna = COLUMNAS[indice];
        return columna.equals("edad") || columna.equals("peso");
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(url);
    }

    // ---------- Esquema y migración ----------

    private void crearTablaOMigrar() throws SQLException {
        try (Connection cn = conectar()) {
            String tipoEdad = tipoDeColumna(cn, "edad");
            if (tipoEdad == null) {
                crearTabla(cn, TABLA);
            } else if (!"REAL".equalsIgnoreCase(tipoEdad)) {
                migrarDeTexto(cn);
            }
        }
    }

    /** Devuelve el tipo declarado de una columna, o null si la tabla no existe. */
    private static String tipoDeColumna(Connection cn, String columna) throws SQLException {
        try (Statement st = cn.createStatement();
             ResultSet rs = st.executeQuery("PRAGMA table_info(" + TABLA + ")")) {
            while (rs.next()) {
                if (rs.getString("name").equals(columna)) return rs.getString("type");
            }
        }
        return null;
    }

    private static void crearTabla(Connection cn, String nombre) throws SQLException {
        StringBuilder sql = new StringBuilder("CREATE TABLE IF NOT EXISTS ")
                .append(nombre).append(" (id INTEGER PRIMARY KEY AUTOINCREMENT");
        for (int i = 0; i < COLUMNAS.length; i++) {
            sql.append(", ").append(COLUMNAS[i]).append(esNumerica(i) ? " REAL" : " TEXT");
        }
        sql.append(")");
        try (Statement st = cn.createStatement()) {
            st.execute(sql.toString());
        }
    }

    /** Bases creadas por la versión anterior: edad y peso eran TEXT. Se reconstruye la tabla. */
    private static void migrarDeTexto(Connection cn) throws SQLException {
        boolean autoCommitAnterior = cn.getAutoCommit();
        cn.setAutoCommit(false);
        try (Statement st = cn.createStatement()) {
            st.execute("ALTER TABLE " + TABLA + " RENAME TO " + TABLA + "_anterior");
            crearTabla(cn, TABLA);

            StringBuilder seleccion = new StringBuilder("id");
            for (int i = 0; i < COLUMNAS.length; i++) {
                seleccion.append(", ");
                seleccion.append(esNumerica(i) ? "CAST(" + COLUMNAS[i] + " AS REAL)" : COLUMNAS[i]);
            }
            st.execute("INSERT INTO " + TABLA + " (id, " + String.join(", ", COLUMNAS) + ") "
                     + "SELECT " + seleccion + " FROM " + TABLA + "_anterior");
            st.execute("DROP TABLE " + TABLA + "_anterior");
            cn.commit();
        } catch (SQLException ex) {
            cn.rollback();
            throw ex;
        } finally {
            cn.setAutoCommit(autoCommitAnterior);
        }
    }

    // ---------- Operaciones CRUD ----------

    public void insertar(String[] valores) throws SQLException {
        String marcas = String.join(", ", Collections.nCopies(COLUMNAS.length, "?"));
        String sql = "INSERT INTO " + TABLA + " (" + String.join(", ", COLUMNAS)
                   + ") VALUES (" + marcas + ")";
        try (Connection cn = conectar(); PreparedStatement ps = cn.prepareStatement(sql)) {
            llenar(ps, valores, 1);
            ps.executeUpdate();
        }
    }

    public void actualizar(int id, String[] valores) throws SQLException {
        String set = String.join(" = ?, ", COLUMNAS) + " = ?";
        String sql = "UPDATE " + TABLA + " SET " + set + " WHERE id = ?";
        try (Connection cn = conectar(); PreparedStatement ps = cn.prepareStatement(sql)) {
            llenar(ps, valores, 1);
            ps.setInt(COLUMNAS.length + 1, id);
            ps.executeUpdate();
        }
    }

    public void eliminar(int id) throws SQLException {
        try (Connection cn = conectar();
             PreparedStatement ps = cn.prepareStatement("DELETE FROM " + TABLA + " WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    /** Devuelve las filas (ID + columnas) que contienen el texto; vacío = todas. */
    public List<Object[]> buscar(String filtro) throws SQLException {
        boolean conFiltro = !filtro.isEmpty();
        StringBuilder sql = new StringBuilder(SELECT_BASE);
        if (conFiltro) {
            sql.append(" WHERE ");
            for (int i = 0; i < COLUMNAS.length; i++) {
                if (i > 0) sql.append(" OR ");
                sql.append(COLUMNAS[i]).append(" LIKE ? ESCAPE '\\'");
            }
        }
        sql.append(" ORDER BY id DESC");

        List<Object[]> filas = new ArrayList<>();
        try (Connection cn = conectar(); PreparedStatement ps = cn.prepareStatement(sql.toString())) {
            if (conFiltro) {
                String patron = "%" + escaparLike(filtro) + "%";
                for (int i = 1; i <= COLUMNAS.length; i++) ps.setString(i, patron);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Object[] fila = new Object[COLUMNAS.length + 1];
                    fila[0] = rs.getInt("id");
                    for (int i = 0; i < COLUMNAS.length; i++) {
                        fila[i + 1] = esNumerica(i)
                                ? formatearNumero(rs, COLUMNAS[i])
                                : rs.getString(COLUMNAS[i]);
                    }
                    filas.add(fila);
                }
            }
        }
        return filas;
    }

    private static void llenar(PreparedStatement ps, String[] valores, int desde) throws SQLException {
        for (int i = 0; i < valores.length; i++) {
            if (esNumerica(i)) {
                ps.setDouble(desde + i, Double.parseDouble(valores[i].replace(',', '.')));
            } else {
                ps.setString(desde + i, valores[i]);
            }
        }
    }

    /** Muestra el número sin ceros sobrantes: 3.0 -> "3", 2.50 -> "2.5". */
    private static String formatearNumero(ResultSet rs, String columna) throws SQLException {
        double valor = rs.getDouble(columna);
        if (rs.wasNull()) return null;
        return BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString();
    }

    /** Escapa los comodines de LIKE para que el usuario busque texto literal. */
    private static String escaparLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    // ---------- Respaldos ----------

    private Path carpetaRespaldos() {
        return archivo.getParent().resolve(CARPETA_RESPALDOS);
    }

    /** Crea una copia consistente de la base en la carpeta de respaldos y devuelve su ruta. */
    public Path respaldar() throws SQLException, IOException {
        Path carpeta = carpetaRespaldos();
        Files.createDirectories(carpeta);

        String base = PREFIJO_RESPALDO + LocalDateTime.now().format(FORMATO_HORA);
        Path destino = carpeta.resolve(base + ".db");
        for (int n = 2; Files.exists(destino); n++) {
            destino = carpeta.resolve(base + "_" + n + ".db");
        }

        try (Connection cn = conectar(); PreparedStatement ps = cn.prepareStatement("VACUUM INTO ?")) {
            ps.setString(1, destino.toString());
            ps.execute();
        }
        return destino;
    }

    /**
     * Crea un respaldo solo si todavía no hay uno de hoy.
     * Devuelve la ruta del respaldo creado, o null si ya existía uno de hoy.
     */
    public Path respaldarDelDiaSiFalta() throws SQLException, IOException {
        Path carpeta = carpetaRespaldos();
        String prefijoHoy = PREFIJO_RESPALDO + LocalDate.now().format(FORMATO_DIA);
        if (Files.isDirectory(carpeta)) {
            try (Stream<Path> archivos = Files.list(carpeta)) {
                boolean hayUno = archivos.anyMatch(p -> p.getFileName().toString().startsWith(prefijoHoy));
                if (hayUno) return null;
            }
        }
        return respaldar();
    }
}
