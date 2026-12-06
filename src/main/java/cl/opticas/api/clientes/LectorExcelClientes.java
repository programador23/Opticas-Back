package cl.opticas.api.clientes;

import cl.opticas.api.comun.Rut;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lee y valida el Excel de clientes antes de tocar la base.
 *
 * <p>La validacion es estricta a proposito: si una fila tiene un RUT invalido
 * o un correo mal escrito, se informa con el numero de fila y no se importa
 * nada. Una importacion a medias deja la base con datos que nadie sabe de
 * donde salieron.
 */
@Component
public class LectorExcelClientes {

    /** Columnas aceptadas, en minusculas y sin tildes. */
    private static final Map<String, Campo> COLUMNAS = Map.ofEntries(
            Map.entry("rut", Campo.RUT),
            Map.entry("nombre", Campo.NOMBRE),
            Map.entry("nombre completo", Campo.NOMBRE),
            Map.entry("nombrecompleto", Campo.NOMBRE),
            Map.entry("telefono", Campo.TELEFONO),
            Map.entry("telefono whatsapp", Campo.TELEFONO),
            Map.entry("whatsapp", Campo.TELEFONO),
            Map.entry("celular", Campo.TELEFONO),
            Map.entry("email", Campo.EMAIL),
            Map.entry("correo", Campo.EMAIL),
            Map.entry("correo electronico", Campo.EMAIL),
            Map.entry("notas", Campo.NOTAS),
            Map.entry("observaciones", Campo.NOTAS)
    );

    private enum Campo { RUT, NOMBRE, TELEFONO, EMAIL, NOTAS }

    /** Una fila ya validada, lista para insertar. */
    public record FilaCliente(int numeroFila, String rut, String nombreCompleto,
                              String telefono, String email, String notas) {
    }

    /** Error de una fila concreta. */
    public record ErrorFila(int numeroFila, String columna, String mensaje) {
    }

    public record ResultadoLectura(List<FilaCliente> filas, List<ErrorFila> errores) {
        public boolean tieneErrores() {
            return !errores.isEmpty();
        }
    }

    /**
     * Lee el archivo completo. Nunca lanza por datos invalidos: los acumula en
     * {@code errores} para que la pantalla los muestre todos juntos.
     */
    public ResultadoLectura leer(MultipartFile archivo) {
        List<FilaCliente> filas = new ArrayList<>();
        List<ErrorFila> errores = new ArrayList<>();

        try (InputStream entrada = archivo.getInputStream();
             Workbook libro = WorkbookFactory.create(entrada)) {

            Sheet hoja = libro.getSheetAt(0);
            if (hoja == null) {
                errores.add(new ErrorFila(0, "-", "El archivo no tiene hojas"));
                return new ResultadoLectura(filas, errores);
            }

            Row cabecera = hoja.getRow(hoja.getFirstRowNum());
            if (cabecera == null) {
                errores.add(new ErrorFila(0, "-", "El archivo esta vacio"));
                return new ResultadoLectura(filas, errores);
            }

            Map<Campo, Integer> indices = mapearCabecera(cabecera, errores);
            if (indices.isEmpty()) {
                return new ResultadoLectura(filas, errores);
            }
            if (!indices.containsKey(Campo.RUT) || !indices.containsKey(Campo.NOMBRE)) {
                errores.add(new ErrorFila(cabecera.getRowNum() + 1, "-",
                        "Faltan columnas obligatorias: RUT y Nombre"));
                return new ResultadoLectura(filas, errores);
            }

            DataFormatter formateador = new DataFormatter(Locale.forLanguageTag("es-CL"));
            Set<String> rutsVistos = new HashSet<>();
            int ultimaFila = hoja.getLastRowNum();

            for (int i = cabecera.getRowNum() + 1; i <= ultimaFila; i++) {
                Row fila = hoja.getRow(i);
                if (fila == null || esFilaVacia(fila, formateador)) {
                    continue;
                }
                int numeroFila = i + 1;
                leerFila(fila, numeroFila, indices, formateador, rutsVistos, filas, errores);
            }

            if (filas.isEmpty() && errores.isEmpty()) {
                errores.add(new ErrorFila(0, "-", "El archivo no tiene filas de datos"));
            }
        } catch (Exception ex) {
            errores.add(new ErrorFila(0, "-",
                    "No fue posible leer el archivo. Use una planilla .xlsx o .xls valida."));
        }
        return new ResultadoLectura(filas, errores);
    }

    private void leerFila(Row fila, int numeroFila, Map<Campo, Integer> indices,
                          DataFormatter formateador, Set<String> rutsVistos,
                          List<FilaCliente> filas, List<ErrorFila> errores) {
        String rutCrudo = texto(fila, indices.get(Campo.RUT), formateador);
        String nombre = texto(fila, indices.get(Campo.NOMBRE), formateador);
        String telefono = texto(fila, indices.get(Campo.TELEFONO), formateador);
        String email = texto(fila, indices.get(Campo.EMAIL), formateador);
        String notas = texto(fila, indices.get(Campo.NOTAS), formateador);

        boolean valida = true;

        String rut = Rut.normalizar(rutCrudo);
        if (rut == null || rut.isBlank()) {
            errores.add(new ErrorFila(numeroFila, "RUT", "El RUT esta vacio"));
            valida = false;
        } else if (!Rut.esValido(rut)) {
            errores.add(new ErrorFila(numeroFila, "RUT",
                    "El RUT " + rutCrudo + " no es valido (revise el digito verificador)"));
            valida = false;
        } else if (!rutsVistos.add(rut)) {
            errores.add(new ErrorFila(numeroFila, "RUT",
                    "El RUT " + Rut.formatear(rut) + " esta repetido en el archivo"));
            valida = false;
        }

        if (nombre == null || nombre.isBlank()) {
            errores.add(new ErrorFila(numeroFila, "Nombre", "El nombre esta vacio"));
            valida = false;
        } else if (nombre.length() > 150) {
            errores.add(new ErrorFila(numeroFila, "Nombre",
                    "El nombre supera los 150 caracteres"));
            valida = false;
        }

        if (email != null && !email.isBlank() && !emailValido(email)) {
            errores.add(new ErrorFila(numeroFila, "Email",
                    "El correo " + email + " no tiene un formato valido"));
            valida = false;
        }

        if (telefono != null && telefono.length() > 30) {
            errores.add(new ErrorFila(numeroFila, "Telefono",
                    "El telefono supera los 30 caracteres"));
            valida = false;
        }

        if (valida) {
            filas.add(new FilaCliente(numeroFila, rut, nombre.trim(),
                    vacio(telefono), vacio(email), vacio(notas)));
        }
    }

    private Map<Campo, Integer> mapearCabecera(Row cabecera, List<ErrorFila> errores) {
        Map<Campo, Integer> indices = new HashMap<>();
        DataFormatter formateador = new DataFormatter();
        for (Cell celda : cabecera) {
            String titulo = normalizarTitulo(formateador.formatCellValue(celda));
            Campo campo = COLUMNAS.get(titulo);
            if (campo != null && !indices.containsKey(campo)) {
                indices.put(campo, celda.getColumnIndex());
            }
        }
        if (indices.isEmpty()) {
            errores.add(new ErrorFila(cabecera.getRowNum() + 1, "-",
                    "No se reconocio ninguna columna. Use una plantilla con RUT y Nombre."));
        }
        return indices;
    }

    /** Minusculas, sin tildes y con espacios colapsados. */
    private static String normalizarTitulo(String titulo) {
        if (titulo == null) return "";
        String sinTildes = java.text.Normalizer.normalize(titulo, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    private static String texto(Row fila, Integer indice, DataFormatter formateador) {
        if (indice == null) return null;
        Cell celda = fila.getCell(indice);
        if (celda == null) return null;
        if (celda.getCellType() == CellType.NUMERIC) {
            // Un RUT escrito como numero pierde el guion y el DV: se lee tal cual
            // para que la validacion lo rechace con un mensaje claro.
            return formateador.formatCellValue(celda).trim();
        }
        String valor = formateador.formatCellValue(celda);
        return valor == null ? null : valor.trim();
    }

    private static boolean esFilaVacia(Row fila, DataFormatter formateador) {
        for (Cell celda : fila) {
            if (!formateador.formatCellValue(celda).isBlank()) return false;
        }
        return true;
    }

    private static boolean emailValido(String email) {
        return email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$");
    }

    private static String vacio(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
