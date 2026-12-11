package cl.opticas.api.dte.dto;

import cl.opticas.api.dte.CertificadoEmisor;
import cl.opticas.api.dte.DatosTributarios;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Estado tributario de la optica. Nunca incluye el certificado ni su clave:
 * solo si existe y cuando vence.
 */
public record EstadoTributarioDto(
        boolean configurado,
        boolean puedeEmitir,
        String motivo,
        Datos datos,
        Certificado certificado,
        Folios folios,
        /** Folios de nota de credito (tipo 61): sin ellos no se puede anular. */
        Folios foliosNotaCredito,
        /** Hay un plan pagado vigente: la prueba gratuita no habilita boletas. */
        boolean planPagado
) {

    public record Datos(
            String razonSocial,
            String giroSii,
            Integer acteco,
            Integer codigoSucursal,
            String direccion,
            String comuna,
            boolean boletasCertificadas,
            boolean boletasHabilitadas,
            boolean boletasVerificadas,
            LocalDateTime verificadoEn,
            Long pruebaFolio,
            String pruebaEstado,
            String pruebaMensaje,
            LocalDateTime certificadoEn,
            /** Imprime comprobante de venta no fiscal. Excluyente con boletas. */
            boolean comprobanteHabilitado
    ) {
        public static Datos de(DatosTributarios d) {
            if (d == null) return null;
            return new Datos(d.getRazonSocial(), d.getGiroSii(), d.getActeco(),
                    d.getCodigoSucursal(), d.getDireccion(), d.getComuna(),
                    d.isBoletasCertificadas(), d.isBoletasHabilitadas(),
                    d.isBoletasVerificadas(), d.getVerificadoEn(),
                    d.getPruebaFolio(), d.getPruebaEstado(), d.getPruebaMensaje(),
                    d.getCertificadoEn(), d.isComprobanteHabilitado());
        }
    }

    public record Certificado(
            boolean cargado,
            String nombreArchivo,
            LocalDate venceEn,
            LocalDateTime subidoEn
    ) {
        public static Certificado de(CertificadoEmisor c) {
            if (c == null) return new Certificado(false, null, null, null);
            return new Certificado(true, c.getNombreArchivo(), c.getVenceEn(), c.getSubidoEn());
        }
    }

    public record Folios(
            long disponibles,
            Long folioDesde,
            Long folioHasta,
            Long folioActual,
            long umbralAviso
    ) {
        public static Folios vacio() {
            return new Folios(0, null, null, null, 0);
        }

        /** Quedan folios, pero pocos: conviene descargar otro CAF. */
        public boolean porAgotarse() {
            return disponibles > 0 && disponibles <= umbralAviso;
        }
    }
}
