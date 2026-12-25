import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FormularioTest {

    private static String[] valido() {
        return new String[]{"Juan", "Pérez", "5551234567", "juan@mail.com", "Calle 1",
                "Firulais", "Perro", "Labrador", "Macho", "3", "4.2", "Café", "2026-12-20", "Vacunación", "Sano"};
    }

    /** Devuelve el campo que falló, o -1 si todo es válido. */
    private static int campoInvalido(String[] valores) {
        try {
            Formulario.validar(valores);
            return -1;
        } catch (Formulario.ErrorValidacion e) {
            return e.campo;
        }
    }

    @Test
    void aceptaDatosValidos() throws Exception {
        assertEquals(-1, campoInvalido(valido()));
    }

    @Test
    void normalizaComaDecimalEnEdadYPeso() throws Exception {
        String[] v = valido();
        v[9] = "2,5";
        v[10] = "4,2";
        String[] salida = Formulario.validar(v);
        assertEquals("2.5", salida[Formulario.IDX_EDAD]);
        assertEquals("4.2", salida[Formulario.IDX_PESO]);
    }

    @Test
    void recortaEspaciosSobrantes() throws Exception {
        String[] v = valido();
        v[0] = "  Juan  ";
        assertEquals("Juan", Formulario.validar(v)[0]);
    }

    @Test
    void diagnosticoEsOpcional() throws Exception {
        String[] v = valido();
        v[Formulario.IDX_DIAGNOSTICO] = "";
        assertEquals(-1, campoInvalido(v));
    }

    @Test
    void losDemasCamposSonObligatorios() {
        for (int i = 0; i < Formulario.ETIQUETAS.length; i++) {
            if (i == Formulario.IDX_DIAGNOSTICO) continue;
            String[] v = valido();
            v[i] = "";
            assertEquals(i, campoInvalido(v), "debería exigir: " + Formulario.ETIQUETAS[i]);
        }
    }

    @Test
    void rechazaTelefonoCorto() {
        String[] v = valido();
        v[Formulario.IDX_TELEFONO] = "123";
        assertEquals(Formulario.IDX_TELEFONO, campoInvalido(v));
    }

    @Test
    void rechazaCorreoSinArroba() {
        String[] v = valido();
        v[Formulario.IDX_CORREO] = "correo-malo";
        assertEquals(Formulario.IDX_CORREO, campoInvalido(v));
    }

    @Test
    void rechazaEdadCero() {
        String[] v = valido();
        v[Formulario.IDX_EDAD] = "0";
        assertEquals(Formulario.IDX_EDAD, campoInvalido(v));
    }

    @Test
    void rechazaEdadConMasDeDosDigitos() {
        String[] v = valido();
        v[Formulario.IDX_EDAD] = "150";
        assertEquals(Formulario.IDX_EDAD, campoInvalido(v));
    }

    @Test
    void rechazaPesoCero() {
        String[] v = valido();
        v[Formulario.IDX_PESO] = "0";
        assertEquals(Formulario.IDX_PESO, campoInvalido(v));
    }

    @Test
    void rechazaFechaMalFormateada() {
        String[] v = valido();
        v[Formulario.IDX_FECHA] = "20-12-2026";
        assertEquals(Formulario.IDX_FECHA, campoInvalido(v));
    }

    @Test
    void rechazaFechaInexistente() {
        String[] v = valido();
        v[Formulario.IDX_FECHA] = "2026-02-30";
        assertEquals(Formulario.IDX_FECHA, campoInvalido(v));
    }

    @Test
    void rechazaSexoFueraDeLaLista() {
        String[] v = valido();
        v[Formulario.IDX_SEXO] = "Otro";
        assertEquals(Formulario.IDX_SEXO, campoInvalido(v));
    }
}
