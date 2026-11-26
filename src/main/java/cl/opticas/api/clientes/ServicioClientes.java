package cl.opticas.api.clientes;

import cl.opticas.api.clientes.dto.ClienteDto;
import cl.opticas.api.clientes.dto.SolicitudCliente;
import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.Pagina;
import cl.opticas.api.comun.Rut;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ServicioClientes {

    private final ClienteRepositorio clienteRepositorio;

    public ServicioClientes(ClienteRepositorio clienteRepositorio) {
        this.clienteRepositorio = clienteRepositorio;
    }

    @Transactional(readOnly = true)
    public Pagina<ClienteDto> buscar(Long opticaId, String texto, int pagina, int tamano) {
        Pageable pageable = PageRequest.of(pagina, tamano);
        String filtro = texto == null || texto.isBlank() ? null : texto.trim();
        Page<Cliente> resultado = clienteRepositorio.findAll(
                ClienteEspecificaciones.deOptica(opticaId, filtro), pageable);
        return new Pagina<>(
                resultado.getContent().stream().map(this::mapear).toList(),
                resultado.getNumber(),
                resultado.getSize(),
                resultado.getTotalElements(),
                resultado.getTotalPages()
        );
    }

    /** Busqueda exacta por RUT usada por el meson antes de crear un cliente. */
    @Transactional(readOnly = true)
    public ClienteDto porRut(Long opticaId, String rut) {
        String normalizado = Rut.normalizar(rut);
        if (normalizado == null || !Rut.esValido(normalizado)) {
            throw ApiException.solicitudInvalida("El RUT no es valido");
        }
        return clienteRepositorio.findByOpticaIdAndRut(opticaId, normalizado)
                .map(this::mapear)
                .orElseThrow(() -> ApiException.noEncontrado("No existe un cliente con ese RUT"));
    }

    @Transactional(readOnly = true)
    public ClienteDto obtener(Long id, Long opticaId) {
        return mapear(buscarEntidad(id, opticaId));
    }

    @Transactional
    public ClienteDto crear(Long opticaId, SolicitudCliente solicitud) {
        String rut = validarRut(solicitud.rut());
        clienteRepositorio.findByOpticaIdAndRut(opticaId, rut).ifPresent(existente -> {
            throw ApiException.conflicto("Ya existe un cliente con el RUT " + Rut.formatear(rut));
        });

        Cliente cliente = new Cliente();
        cliente.setOpticaId(opticaId);
        cliente.setRut(rut);
        aplicar(cliente, solicitud);
        return mapear(clienteRepositorio.save(cliente));
    }

    @Transactional
    public ClienteDto actualizar(Long id, Long opticaId, SolicitudCliente solicitud) {
        Cliente cliente = buscarEntidad(id, opticaId);
        String rut = validarRut(solicitud.rut());
        if (!rut.equals(cliente.getRut())) {
            clienteRepositorio.findByOpticaIdAndRut(opticaId, rut).ifPresent(existente -> {
                throw ApiException.conflicto("Ya existe otro cliente con el RUT " + Rut.formatear(rut));
            });
        }
        cliente.setRut(rut);
        aplicar(cliente, solicitud);
        return mapear(clienteRepositorio.save(cliente));
    }

    @Transactional(readOnly = true)
    public Cliente buscarEntidad(Long id, Long opticaId) {
        return clienteRepositorio.findByIdAndOpticaId(id, opticaId)
                .orElseThrow(() -> ApiException.noEncontrado("Cliente no encontrado"));
    }

    private void aplicar(Cliente cliente, SolicitudCliente solicitud) {
        cliente.setNombreCompleto(solicitud.nombreCompleto().trim());
        cliente.setTelefonoWhatsapp(limpiar(solicitud.telefonoWhatsapp()));
        cliente.setEmail(limpiar(solicitud.email()));
        cliente.setNotas(limpiar(solicitud.notas()));
    }

    private String validarRut(String rut) {
        String normalizado = Rut.normalizar(rut);
        if (normalizado == null || !Rut.esValido(normalizado)) {
            throw ApiException.solicitudInvalida("El RUT no es valido (revise el digito verificador)");
        }
        return normalizado;
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private ClienteDto mapear(Cliente cliente) {
        return ClienteDto.de(cliente, Rut.formatear(cliente.getRut()));
    }

    @Transactional(readOnly = true)
    public List<ClienteDto> listarTodos(Long opticaId) {
        return clienteRepositorio.findAll().stream()
                .filter(cliente -> cliente.getOpticaId().equals(opticaId))
                .map(this::mapear)
                .toList();
    }
}
