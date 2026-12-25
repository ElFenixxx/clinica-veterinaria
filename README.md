# Clínica Veterinaria - Registro de pacientes

Aplicación de escritorio en Java (Swing) para registrar pacientes y consultas de una clínica veterinaria. Los datos se guardan en una base de datos SQLite local.

**Desarrollado por:** Rosales Lopez Adriano Fabio

## Funciones

- Registrar dueños, mascotas y consultas.
- Buscar registros por cualquier campo (las búsquedas con `%`, `_` o `\` se tratan como texto normal).
- Actualizar o eliminar un registro seleccionando la fila de la tabla (con confirmación).
- Validación de teléfono, correo, edad, peso, fecha (formato `AAAA-MM-DD`) y sexo.
- El diagnóstico es opcional; el resto de los campos son obligatorios.
- La fecha de consulta se llena con la fecha de hoy al abrir o limpiar el formulario.
- **Respaldos:** el botón **Respaldar** crea una copia de la base de datos, y al abrir la app se crea un respaldo automático si aún no hay uno del día.

## Requisitos

- JDK 17 o superior (probado con JDK 21).
- Maven 3.8 o superior.

## Ejecutar

```bash
mvn -B package
java -jar target/app.jar
```

La base de datos se crea automáticamente en la carpeta de usuario: `~/clinica_veterinaria.db`.

## Pruebas

```bash
mvn test
```

Las pruebas (JUnit 5) cubren las validaciones del formulario, el guardado, la búsqueda, la actualización, la eliminación, los respaldos y la migración de bases creadas por versiones anteriores. Se ejecutan en una carpeta temporal, así que no tocan tu base de datos real.

## Datos y respaldos

- **Migración automática:** si abres una base creada con una versión anterior, la app convierte edad y peso a números sin perder registros.
- **Respaldos:** se guardan en `~/clinica_veterinaria_respaldos/` con nombre `clinica_AAAAMMDD_HHMMSS.db`. Para restaurar, cierra la app y copia el respaldo deseado sobre `~/clinica_veterinaria.db`.
- **Privacidad:** la base de datos no está cifrada. Protege el equipo con una contraseña de inicio de sesión y guarda los respaldos en un lugar seguro, porque contienen datos personales de los dueños.

## Generar el ejecutable para Windows

El workflow de GitHub Actions (`.github/workflows/build.yml`) compila el proyecto, ejecuta las pruebas y genera la carpeta `Clinica` con `Clinica.exe`. Se descarga desde la pestaña **Actions** → **Clinica-exe**.

## Estructura

```
src/main/java/
├── Main.java          Interfaz gráfica
├── Formulario.java    Etiquetas y reglas de validación
└── RegistroDAO.java   Acceso a la base de datos (SQLite) y respaldos
src/test/java/
├── FormularioTest.java
└── RegistroDAOTest.java
```
