import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Clínica Veterinaria - Registro de pacientes.
 * Desarrollado por: Rosales Lopez Adriano Fabio
 */
public final class Main extends JFrame {

    private static final long serialVersionUID = 1L;

    static final String AUTOR = "Rosales Lopez Adriano Fabio";

    private final transient RegistroDAO dao;
    private final JComponent[] campos = new JComponent[Formulario.ETIQUETAS.length];
    private final JTextField buscador = new JTextField(20);
    private final JLabel estado = new JLabel(" ");
    private DefaultTableModel modelo;
    private JTable tabla;
    private int idSeleccionado = -1;

    public Main(RegistroDAO dao) {
        super("Clínica Veterinaria - Registro de pacientes");
        this.dao = dao;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        add(crearFormulario(), BorderLayout.NORTH);
        add(crearCentro(), BorderLayout.CENTER);
        add(crearPiePagina(), BorderLayout.SOUTH);
        setSize(1150, 700);
        setMinimumSize(new Dimension(900, 500));
        setLocationRelativeTo(null);
        limpiar();
        refrescar();
    }

    // ---------- Construcción de la interfaz ----------

    private JPanel crearFormulario() {
        JPanel form = new JPanel(new GridLayout(0, 4, 10, 6));
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(10, 10, 0, 10),
                BorderFactory.createTitledBorder("Datos del registro")));
        for (int i = 0; i < Formulario.ETIQUETAS.length; i++) {
            campos[i] = (i == Formulario.IDX_SEXO)
                    ? new JComboBox<>(Formulario.SEXOS.toArray(new String[0]))
                    : new JTextField();
            form.add(new JLabel(Formulario.ETIQUETAS[i]));
            form.add(campos[i]);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        botones.add(boton("Guardar", e -> guardar()));
        botones.add(boton("Actualizar", e -> actualizar()));
        botones.add(boton("Eliminar", e -> eliminar()));
        botones.add(boton("Limpiar", e -> limpiar()));
        botones.add(boton("Respaldar", e -> respaldar()));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(form, BorderLayout.CENTER);
        panel.add(botones, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel crearCentro() {
        JPanel busqueda = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 5));
        busqueda.setBorder(BorderFactory.createTitledBorder("Buscar registros"));
        busqueda.add(new JLabel("Buscar:"));
        busqueda.add(buscador);
        busqueda.add(boton("Buscar", e -> refrescar()));
        busqueda.add(boton("Ver todos", e -> { buscador.setText(""); refrescar(); }));
        buscador.addActionListener(e -> refrescar());

        String[] encabezados = new String[Formulario.ETIQUETAS.length + 1];
        encabezados[0] = "ID";
        System.arraycopy(Formulario.ETIQUETAS, 0, encabezados, 1, Formulario.ETIQUETAS.length);
        modelo = new DefaultTableModel(encabezados, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(50);
        for (int i = 1; i < encabezados.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(140);
        }
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) cargarSeleccion();
        });

        JPanel centro = new JPanel(new BorderLayout());
        centro.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        centro.add(busqueda, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return centro;
    }

    private JPanel crearPiePagina() {
        JPanel pie = new JPanel(new BorderLayout());
        pie.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        pie.add(estado, BorderLayout.WEST);
        JLabel credito = new JLabel("Desarrollado por: " + AUTOR);
        credito.setForeground(Color.GRAY);
        pie.add(credito, BorderLayout.EAST);
        return pie;
    }

    private static JButton boton(String texto, ActionListener accion) {
        JButton b = new JButton(texto);
        b.addActionListener(accion);
        return b;
    }

    // ---------- Acciones ----------

    private void guardar() {
        String[] valores = validarFormulario();
        if (valores == null) return;
        try {
            dao.insertar(valores);
            limpiar();
            refrescar();
            info("Registro guardado");
        } catch (SQLException ex) {
            error("Error al guardar: " + ex.getMessage());
        }
    }

    private void actualizar() {
        if (idSeleccionado < 0) { error("Selecciona un registro de la tabla"); return; }
        String[] valores = validarFormulario();
        if (valores == null) return;
        int r = JOptionPane.showConfirmDialog(this, "¿Guardar los cambios de este registro?",
                "Confirmar", JOptionPane.YES_NO_OPTION);
        if (r != JOptionPane.YES_OPTION) return;
        try {
            dao.actualizar(idSeleccionado, valores);
            limpiar();
            refrescar();
            info("Registro actualizado");
        } catch (SQLException ex) {
            error("Error al actualizar: " + ex.getMessage());
        }
    }

    private void eliminar() {
        if (idSeleccionado < 0) { error("Selecciona un registro de la tabla"); return; }
        int r = JOptionPane.showConfirmDialog(this,
                "¿Eliminar este registro? Esta acción no se puede deshacer.",
                "Confirmar", JOptionPane.YES_NO_OPTION);
        if (r != JOptionPane.YES_OPTION) return;
        try {
            dao.eliminar(idSeleccionado);
            limpiar();
            refrescar();
        } catch (SQLException ex) {
            error("Error al eliminar: " + ex.getMessage());
        }
    }

    private void respaldar() {
        try {
            Path destino = dao.respaldar();
            info("Respaldo guardado en:\n" + destino);
        } catch (SQLException | IOException ex) {
            error("No se pudo crear el respaldo: " + ex.getMessage());
        }
    }

    private void refrescar() {
        cargar(buscador.getText().trim());
    }

    private void cargar(String filtro) {
        try {
            List<Object[]> filas = dao.buscar(filtro);
            modelo.setRowCount(0);
            for (Object[] fila : filas) modelo.addRow(fila);
            String txt = filas.size() + " registro(s)";
            if (!filtro.isEmpty()) txt += " para \"" + filtro + "\"";
            estado.setText(txt);
        } catch (SQLException ex) {
            error("Error al cargar: " + ex.getMessage());
        }
    }

    private void cargarSeleccion() {
        int f = tabla.getSelectedRow();
        if (f < 0) { idSeleccionado = -1; return; }
        idSeleccionado = (Integer) modelo.getValueAt(f, 0);
        for (int i = 0; i < campos.length; i++) {
            Object v = modelo.getValueAt(f, i + 1);
            escribir(i, v == null ? "" : v.toString());
        }
    }

    private void limpiar() {
        for (JComponent c : campos) {
            if (c instanceof JComboBox<?> combo) combo.setSelectedIndex(-1);
            else ((JTextField) c).setText("");
        }
        escribir(Formulario.IDX_FECHA, LocalDate.now().toString());
        idSeleccionado = -1;
        tabla.clearSelection();
    }

    // ---------- Formulario: lectura, escritura y validación ----------

    /** Valida los datos de la pantalla. Devuelve los valores listos o null si hay un error. */
    private String[] validarFormulario() {
        try {
            return Formulario.validar(leerCampos());
        } catch (Formulario.ErrorValidacion ex) {
            error(ex.getMessage());
            campos[ex.campo].requestFocus();
            return null;
        }
    }

    private String[] leerCampos() {
        String[] v = new String[campos.length];
        for (int i = 0; i < campos.length; i++) v[i] = leer(i);
        return v;
    }

    private String leer(int i) {
        if (campos[i] instanceof JComboBox<?> combo) {
            Object sel = combo.getSelectedItem();
            return sel == null ? "" : sel.toString();
        }
        return ((JTextField) campos[i]).getText().trim();
    }

    private void escribir(int i, String valor) {
        if (campos[i] instanceof JComboBox<?> combo) combo.setSelectedItem(valor);
        else ((JTextField) campos[i]).setText(valor);
    }

    // ---------- Mensajes ----------

    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Aviso", JOptionPane.WARNING_MESSAGE);
    }

    private void info(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Clínica Veterinaria", JOptionPane.INFORMATION_MESSAGE);
    }

    // ---------- Arranque ----------

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignorado) {
                // Si no se puede cargar el aspecto del sistema, se usa el predeterminado.
            }
            try {
                RegistroDAO dao = new RegistroDAO();
                try {
                    dao.respaldarDelDiaSiFalta();
                } catch (SQLException | IOException ex) {
                    JOptionPane.showMessageDialog(null,
                            "No se pudo crear el respaldo automático de hoy:\n" + ex.getMessage(),
                            "Aviso", JOptionPane.WARNING_MESSAGE);
                }
                new Main(dao).setVisible(true);
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(null,
                        "No se pudo abrir la base de datos:\n" + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }
}
