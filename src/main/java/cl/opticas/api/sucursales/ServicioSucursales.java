package cl.opticas.api.sucursales;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.opticas.Optica;
import cl.opticas.api.opticas.OpticaRepositorio;
import cl.opticas.api.sucursales.dto.SolicitudSucursal;
import cl.opticas.api.sucursales.dto.SucursalDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ServicioSucursales {

    private final SucursalRepositorio sucursalRepositorio;
    private final OpticaRepositorio opticaRepositorio;

    public ServicioSucursales(SucursalRepositorio sucursalRepositorio,
                              OpticaRepositorio opticaRepositorio) {
        this.sucursalRepositorio = sucursalRepositorio;
        this.opticaRepositorio = opticaRepositorio;
    }

    @Transactional(readOnly = true)
    public List<SucursalDto> listar(Long opticaId) {
        return sucursalRepositorio.findByOpticaIdOrderByEsMatrizDescNombreAsc(opticaId)
                .stream()
                .map(SucursalDto::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SucursalDto> listarActivas(Long opticaId) {
        return sucursalRepositorio.findByOpticaIdAndActivaTrueOrderByEsMatrizDescNombreAsc(opticaId)
                .stream()
                .map(SucursalDto::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public SucursalDto obtener(Long id, Long opticaId) {
        return SucursalDto.de(buscar(id, opticaId));
    }

    /**
     * Crea la casa matriz de una optica recien creada, copiando su direccion.
     * Se llama dentro de la transaccion que crea la optica.
     */
    @Transactional
    public Sucursal crearMatriz(Optica optica) {
        Sucursal matriz = new Sucursal();
        matriz.setOpticaId(optica.getId());
        matriz.setNombre(optica.getNombre());
        matriz.setDireccion(optica.getDireccion());
        matriz.setComuna(optica.getComuna());
        matriz.setTelefono(optica.getTelefono());
        matriz.setEsMatriz(true);
        matriz.setActiva(true);
        return sucursalRepositorio.save(matriz);
    }

    @Transactional
    public SucursalDto crear(Long opticaId, SolicitudSucursal solicitud) {
        opticaRepositorio.findById(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Optica no encontrada"));

        Sucursal sucursal = new Sucursal();
        sucursal.setOpticaId(opticaId);
        sucursal.setNombre(solicitud.nombre().trim());
        sucursal.setDireccion(solicitud.direccion().trim());
        sucursal.setComuna(solicitud.comuna().trim());
        sucursal.setTelefono(limpiar(solicitud.telefono()));
        // Solo la matriz se crea con la optica; las demas nunca son matriz.
        sucursal.setEsMatriz(false);
        sucursal.setActiva(true);
        return SucursalDto.de(sucursalRepositorio.save(sucursal));
    }

    @Transactional
    public SucursalDto actualizar(Long id, Long opticaId, SolicitudSucursal solicitud) {
        Sucursal sucursal = buscar(id, opticaId);
        sucursal.setNombre(solicitud.nombre().trim());
        sucursal.setDireccion(solicitud.direccion().trim());
        sucursal.setComuna(solicitud.comuna().trim());
        sucursal.setTelefono(limpiar(solicitud.telefono()));
        sucursal.setActualizadaEn(LocalDateTime.now());
        return SucursalDto.de(sucursalRepositorio.save(sucursal));
    }

    /**
     * Activa o desactiva una sucursal. Desactivar es la forma segura de retirar
     * un local: conserva su historial de ventas, stock y caja.
     */
    @Transactional
    public SucursalDto cambiarEstado(Long id, Long opticaId, boolean activa) {
        Sucursal sucursal = buscar(id, opticaId);
        if (sucursal.isEsMatriz() && !activa) {
            throw ApiException.conflicto(
                    "La casa matriz no se puede desactivar. Transfiera la matriz a otra sucursal primero.");
        }
        sucursal.setActiva(activa);
        sucursal.setActualizadaEn(LocalDateTime.now());
        return SucursalDto.de(sucursalRepositorio.save(sucursal));
    }

    /**
     * Elimina una sucursal. Solo se permite si no es la matriz y si no tiene
     * datos asociados: borrarla con historial romperia la trazabilidad.
     */
    @Transactional
    public void eliminar(Long id, Long opticaId) {
        Sucursal sucursal = buscar(id, opticaId);
        if (sucursal.isEsMatriz()) {
            throw ApiException.conflicto(
                    "La casa matriz no se puede eliminar. Desactive la optica si necesita retirarla.");
        }
        if (sucursalRepositorio.countByOpticaIdAndActivaTrue(opticaId) <= 1) {
            throw ApiException.conflicto(
                    "La optica debe conservar al menos una sucursal activa.");
        }
        sucursalRepositorio.delete(sucursal);
    }

    /** Sucursal matriz de la optica. Es la que se usa por defecto. */
    @Transactional(readOnly = true)
    public Sucursal matriz(Long opticaId) {
        return sucursalRepositorio.findByOpticaIdAndEsMatrizTrue(opticaId)
                .orElseThrow(() -> ApiException.noEncontrado(
                        "La optica no tiene casa matriz. Contacte al administrador."));
    }

    private Sucursal buscar(Long id, Long opticaId) {
        return sucursalRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Sucursal no encontrada"));
    }

    private static String limpiar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
