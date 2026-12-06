package cl.opticas.api.clientes;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Rut;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * Importacion masiva de clientes desde Excel.
 *
 * <p>Va en dos pasos: primero se valida y se muestra el resumen, y solo si el
 * usuario confirma se escribe. Asi un archivo con errores no deja la base a
 * medias.
 */
@Service
public class ServicioImportacionClientes {

    private final ClienteRepositorio clienteRepositorio;
    private final LectorExcelClientes lector;

    public ServicioImportacionClientes(ClienteRepositorio clienteRepositorio,
                                       LectorExcelClientes lector) {
        this.clienteRepositorio = clienteRepositorio;
        this.lector = lector;
    }

    /**
     * Valida el archivo y devuelve el resumen. No escribe nada.
     *
     * <p>Marca como error los RUT que ya existen en la optica: reimportar el
     * mismo archivo no debe duplicar clientes.
     */
    @Transactional(readOnly = true)
    public ResumenImportacion previsualizar(Long opticaId, MultipartFile archivo) {
        validarArchivo(archivo);
        LectorExcelClientes.ResultadoLectura lectura = lector.leer(archivo);

        List<LectorExcelClientes.ErrorFila> errores = new ArrayList<>(lectura.errores());
        List<LectorExcelClientes.FilaCliente> nuevas = new ArrayList<>();
        List<LectorExcelClientes.FilaCliente> existentes = new ArrayList<>();

        for (LectorExcelClientes.FilaCliente fila : lectura.filas()) {
            if (clienteRepositorio.findByOpticaIdAndRut(opticaId, fila.rut()).isPresent()) {
                existentes.add(fila);
            } else {
                nuevas.add(fila);
            }
        }

        return new ResumenImportacion(
                nuevas.size(),
                existentes.size(),
                errores.size(),
                nuevas.stream().limit(50).map(Previsualizacion::de).toList(),
                existentes.stream().limit(50).map(Previsualizacion::de).toList(),
                errores.stream().limit(100).toList()
        );
    }

    /**
     * Importa las filas validas. Vuelve a leer el archivo en vez de confiar en
     * lo que envio el cliente: el navegador podria alterar el resumen.
     */
    @Transactional
    public ResultadoImportacion importar(Long opticaId, MultipartFile archivo) {
        validarArchivo(archivo);
        LectorExcelClientes.ResultadoLectura lectura = lector.leer(archivo);

        if (lectura.tieneErrores()) {
            throw ApiException.solicitudInvalida(
                    "El archivo tiene " + lectura.errores().size()
                            + " fila(s) con errores. Corrijalas antes de importar.");
        }

        int creados = 0;
        int omitidos = 0;
        for (LectorExcelClientes.FilaCliente fila : lectura.filas()) {
            if (clienteRepositorio.findByOpticaIdAndRut(opticaId, fila.rut()).isPresent()) {
                omitidos++;
                continue;
            }
            Cliente cliente = new Cliente();
            cliente.setOpticaId(opticaId);
            cliente.setRut(fila.rut());
            cliente.setNombreCompleto(fila.nombreCompleto());
            cliente.setTelefonoWhatsapp(fila.telefono());
            cliente.setEmail(fila.email());
            cliente.setNotas(fila.notas());
            clienteRepositorio.save(cliente);
            creados++;
        }
        return new ResultadoImportacion(creados, omitidos);
    }

    private void validarArchivo(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw ApiException.solicitudInvalida("Adjunte un archivo Excel");
        }
        if (archivo.getSize() > 5 * 1024 * 1024) {
            throw ApiException.solicitudInvalida("El archivo no puede superar los 5 MB");
        }
        String nombre = archivo.getOriginalFilename();
        if (nombre == null
                || !(nombre.toLowerCase().endsWith(".xlsx") || nombre.toLowerCase().endsWith(".xls"))) {
            throw ApiException.solicitudInvalida("El archivo debe ser .xlsx o .xls");
        }
    }

    /** Fila tal como se muestra en la previsualizacion. */
    public record Previsualizacion(int fila, String rut, String nombreCompleto,
                                   String telefono, String email) {
        static Previsualizacion de(LectorExcelClientes.FilaCliente fila) {
            return new Previsualizacion(fila.numeroFila(), Rut.formatear(fila.rut()),
                    fila.nombreCompleto(), fila.telefono(), fila.email());
        }
    }

    public record ResumenImportacion(
            int listos,
            int yaExisten,
            int conErrores,
            List<Previsualizacion> muestraListos,
            List<Previsualizacion> muestraExistentes,
            List<LectorExcelClientes.ErrorFila> errores
    ) {
    }

    public record ResultadoImportacion(int creados, int omitidos) {
    }
}
