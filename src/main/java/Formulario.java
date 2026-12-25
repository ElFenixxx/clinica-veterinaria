import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Etiquetas, opciones y reglas de validación del formulario de registro.
 * No usa Swing, así que se puede probar directamente.
 */
final class Formulario {

    private Formulario() { }

    static final String[] ETIQUETAS = {
        "Nombre del dueño", "Apellido del dueño", "Teléfono", "Correo", "Dirección",
        "Nombre mascota", "Especie", "Raza", "Sexo", "Edad (años)",
        "Peso (kg)", "Color", "Fecha consulta", "Motivo", "Diagnóstico (opcional)"
    };

    static final List<String> SEXOS = List.of("Macho", "Hembra");

    static final int IDX_TELEFONO = 2, IDX_CORREO = 3, IDX_SEXO = 8,
                     IDX_EDAD = 9, IDX_PESO = 10, IDX_FECHA = 12, IDX_DIAGNOSTICO = 14;

    /** Campos que pueden quedar vacíos. */
    static final List<Integer> OPCIONALES = List.of(IDX_DIAGNOSTICO);

    private static final Pattern TELEFONO = Pattern.compile("[0-9+()\\- ]{7,20}");
    private static final Pattern CORREO   = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern EDAD     = Pattern.compile("\\d{1,2}([.,]\\d{1,2})?");
    private static final Pattern PESO     = Pattern.compile("\\d{1,3}([.,]\\d{1,2})?");

    /** Error de validación: indica qué campo falló y por qué. */
    static final class ErrorValidacion extends Exception {
        private static final long serialVersionUID = 1L;
        final int campo;

        ErrorValidacion(int campo, String mensaje) {
            super(mensaje);
            this.campo = campo;
        }
    }

    /**
     * Quita espacios, normaliza las comas decimales y valida cada campo.
     * Devuelve los valores listos para guardar, o lanza ErrorValidacion.
     */
    static String[] validar(String[] entrada) throws ErrorValidacion {
        String[] v = new String[ETIQUETAS.length];
        for (int i = 0; i < v.length; i++) {
            v[i] = (i < entrada.length && entrada[i] != null) ? entrada[i].trim() : "";
        }

        for (int i = 0; i < v.length; i++) {
            if (v[i].isEmpty() && !OPCIONALES.contains(i)) {
                throw new ErrorValidacion(i, "Llena el campo: " + ETIQUETAS[i]);
            }
        }

        if (!SEXOS.contains(v[IDX_SEXO])) {
            throw new ErrorValidacion(IDX_SEXO, "Selecciona un sexo: Macho o Hembra.");
        }
        if (!TELEFONO.matcher(v[IDX_TELEFONO]).matches()) {
            throw new ErrorValidacion(IDX_TELEFONO,
                    "Teléfono no válido (7 a 20 caracteres: números, +, -, paréntesis o espacios).");
        }
        if (!CORREO.matcher(v[IDX_CORREO]).matches()) {
            throw new ErrorValidacion(IDX_CORREO, "Correo no válido. Ejemplo: nombre@dominio.com");
        }
        if (!EDAD.matcher(v[IDX_EDAD]).matches()) {
            throw new ErrorValidacion(IDX_EDAD, "Edad no válida. Usa años, por ejemplo: 3 o 2.5");
        }
        if (!PESO.matcher(v[IDX_PESO]).matches()) {
            throw new ErrorValidacion(IDX_PESO, "Peso no válido. Usa kilos, por ejemplo: 4.2");
        }

        v[IDX_EDAD] = v[IDX_EDAD].replace(',', '.');
        v[IDX_PESO] = v[IDX_PESO].replace(',', '.');

        if (Double.parseDouble(v[IDX_EDAD]) <= 0) {
            throw new ErrorValidacion(IDX_EDAD, "La edad debe ser mayor que cero.");
        }
        if (Double.parseDouble(v[IDX_PESO]) <= 0) {
            throw new ErrorValidacion(IDX_PESO, "El peso debe ser mayor que cero.");
        }

        try {
            LocalDate.parse(v[IDX_FECHA]);
        } catch (DateTimeParseException ex) {
            throw new ErrorValidacion(IDX_FECHA,
                    "Fecha no válida. Usa el formato AAAA-MM-DD (ejemplo: 2026-12-20).");
        }
        return v;
    }
}
