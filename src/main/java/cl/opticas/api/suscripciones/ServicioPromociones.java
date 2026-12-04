package cl.opticas.api.suscripciones;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.suscripciones.dto.PromocionDto;
import cl.opticas.api.suscripciones.dto.SolicitudPromocion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Administracion de promociones y ofertas. Solo la usa el master. */
@Service
public class ServicioPromociones {

    private final PromocionRepositorio promocionRepositorio;
    private final PlanRepositorio planRepositorio;

    public ServicioPromociones(PromocionRepositorio promocionRepositorio,
                               PlanRepositorio planRepositorio) {
        this.promocionRepositorio = promocionRepositorio;
        this.planRepositorio = planRepositorio;
    }

    @Transactional(readOnly = true)
    public List<PromocionDto> listar() {
        LocalDate hoy = LocalDate.now();
        return promocionRepositorio.findAllByOrderByCreadaEnDesc().stream()
                .map(promocion -> PromocionDto.de(promocion, hoy))
                .toList();
    }

    @Transactional
    public PromocionDto crear(SolicitudPromocion solicitud) {
        String codigo = solicitud.codigo().trim().toUpperCase();
        if (promocionRepositorio.existsByCodigo(codigo)) {
            throw ApiException.conflicto("Ya existe una promocion con el codigo " + codigo);
        }
        validar(solicitud);

        Promocion promocion = new Promocion();
        promocion.setCodigo(codigo);
        aplicar(promocion, solicitud);
        return PromocionDto.de(promocionRepositorio.save(promocion), LocalDate.now());
    }

    @Transactional
    public PromocionDto actualizar(Long id, SolicitudPromocion solicitud) {
        Promocion promocion = promocionRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Promocion no encontrada"));
        String codigo = solicitud.codigo().trim().toUpperCase();
        if (!codigo.equals(promocion.getCodigo()) && promocionRepositorio.existsByCodigo(codigo)) {
            throw ApiException.conflicto("Ya existe una promocion con el codigo " + codigo);
        }
        validar(solicitud);

        promocion.setCodigo(codigo);
        aplicar(promocion, solicitud);
        promocion.setActualizadaEn(LocalDateTime.now());
        return PromocionDto.de(promocionRepositorio.save(promocion), LocalDate.now());
    }

    /** Desactiva la promocion. No se borra: queda el rastro de lo aplicado. */
    @Transactional
    public PromocionDto desactivar(Long id) {
        Promocion promocion = promocionRepositorio.findById(id)
                .orElseThrow(() -> ApiException.noEncontrado("Promocion no encontrada"));
        if (promocion.isActivo()) {
            promocion.setActivo(false);
            promocion.setActualizadaEn(LocalDateTime.now());
            promocionRepositorio.save(promocion);
        }
        return PromocionDto.de(promocion, LocalDate.now());
    }

    /**
     * Promocion vigente que mejor descuenta para un plan en una fecha dada.
     * Si hay varias, gana la de mayor descuento sobre el precio de lista.
     */
    @Transactional(readOnly = true)
    public Promocion mejorPara(Long planId, long precioLista, LocalDate hoy) {
        return promocionRepositorio
                .findByActivoTrueAndVigenteDesdeLessThanEqualAndVigenteHastaGreaterThanEqual(hoy, hoy)
                .stream()
                .filter(promocion -> promocion.aplica(planId, hoy))
                .max((a, b) -> Long.compare(a.descuento(precioLista), b.descuento(precioLista)))
                .orElse(null);
    }

    private void aplicar(Promocion promocion, SolicitudPromocion solicitud) {
        promocion.setNombre(solicitud.nombre().trim());
        promocion.setDescripcion(limpiar(solicitud.descripcion()));
        promocion.setPlanId(solicitud.planId());
        promocion.setTipo(TipoPromocion.valueOf(solicitud.tipo()));
        promocion.setValor(solicitud.valor());
        promocion.setVigenteDesde(solicitud.vigenteDesde());
        promocion.setVigenteHasta(solicitud.vigenteHasta());
        promocion.setActivo(solicitud.activo());
    }

    private void validar(SolicitudPromocion solicitud) {
        if (solicitud.vigenteHasta().isBefore(solicitud.vigenteDesde())) {
            throw ApiException.solicitudInvalida(
                    "El fin de la promocion no puede ser anterior al inicio");
        }
        if (solicitud.planId() != null && !planRepositorio.existsById(solicitud.planId())) {
            throw ApiException.solicitudInvalida("El plan indicado no existe");
        }
        if (TipoPromocion.PORCENTAJE.name().equals(solicitud.tipo()) && solicitud.valor() > 100) {
            throw ApiException.solicitudInvalida(
                    "Una promocion porcentual no puede superar el 100%");
        }
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
