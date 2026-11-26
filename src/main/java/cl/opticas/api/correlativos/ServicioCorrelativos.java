package cl.opticas.api.correlativos;

import cl.opticas.api.comun.ApiException;
import cl.opticas.api.comun.TipoCorrelativo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entrega el siguiente numero de una secuencia de la optica.
 * Debe invocarse dentro de la transaccion de negocio (MANDATORY) para que
 * el bloqueo pesimista y la asignacion del folio sean atomicos.
 */
@Service
public class ServicioCorrelativos {

    private final CorrelativoRepositorio correlativoRepositorio;

    public ServicioCorrelativos(CorrelativoRepositorio correlativoRepositorio) {
        this.correlativoRepositorio = correlativoRepositorio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long siguiente(Long opticaId, TipoCorrelativo tipo) {
        correlativoRepositorio.asegurar(opticaId, tipo.name());
        Correlativo correlativo = correlativoRepositorio.bloquearParaActualizar(opticaId, tipo.name())
                .orElseThrow(() -> ApiException.noEncontrado("No se pudo obtener el correlativo " + tipo));
        long siguiente = correlativo.getUltimoFolio() + 1;
        correlativo.setUltimoFolio(siguiente);
        correlativoRepositorio.save(correlativo);
        return siguiente;
    }
}
