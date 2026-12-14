package cl.opticas.api.dte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Datos tributarios del emisor. Una fila por optica: es la optica la que
 * emite la boleta con su RUT, no la plataforma.
 */
@Entity
@Table(name = "datos_tributarios_optica")
public class DatosTributarios {

    @Id
    @Column(name = "optica_id")
    private Long opticaId;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "giro_sii", nullable = false, length = 200)
    private String giroSii;

    @Column(nullable = false)
    private Integer acteco;

    @Column(name = "codigo_sucursal", nullable = false)
    private Integer codigoSucursal = 1;

    @Column(nullable = false, length = 250)
    private String direccion;

    @Column(nullable = false, length = 100)
    private String comuna;

    /**
     * El SII exige certificar el set de boletas antes de emitir en produccion.
     * Mientras sea falso, la optica puede operar pero no emitir boletas reales.
     */
    @Column(name = "boletas_certificadas", nullable = false)
    private boolean boletasCertificadas;

    /**
     * Interruptor de la optica: si esta apagado el modulo de boletas queda
     * inactivo aunque los datos y el certificado esten completos.
     */
    @Column(name = "boletas_habilitadas", nullable = false)
    private boolean boletasHabilitadas;

    /**
     * La optica imprime comprobante de venta no fiscal.
     *
     * <p>Convive con {@link #boletasHabilitadas}: la boleta respalda la venta
     * pagada completa y el comprobante respalda los abonos parciales, que no
     * pueden emitir boleta porque el SII exige el total pagado. Una venta
     * pagada completa no imprime comprobante si ya tiene boleta.
     */
    @Column(name = "comprobante_habilitado", nullable = false)
    private boolean comprobanteHabilitado = false;

    /**
     * La optica ya emitio una boleta de prueba y el SII la acepto. Es el unico
     * requisito que autoriza la emision real: el interruptor solo declara la
     * intencion de usar boletas.
     */
    @Column(name = "boletas_verificadas", nullable = false)
    private boolean boletasVerificadas;

    @Column(name = "verificado_en")
    private LocalDateTime verificadoEn;

    /** Folio de la ultima boleta de prueba, para trazabilidad. */
    @Column(name = "prueba_folio")
    private Long pruebaFolio;

    /** PENDIENTE, ACEPTADO o RECHAZADO. */
    @Column(name = "prueba_estado", length = 20)
    private String pruebaEstado;

    @Column(name = "prueba_mensaje", length = 500)
    private String pruebaMensaje;

    @Column(name = "certificado_en")
    private LocalDateTime certificadoEn;

    @Column(name = "actualizada_en", nullable = false)
    private LocalDateTime actualizadaEn = LocalDateTime.now();

    public Long getOpticaId() {
        return opticaId;
    }

    public void setOpticaId(Long opticaId) {
        this.opticaId = opticaId;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public void setRazonSocial(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    public String getGiroSii() {
        return giroSii;
    }

    public void setGiroSii(String giroSii) {
        this.giroSii = giroSii;
    }

    public Integer getActeco() {
        return acteco;
    }

    public void setActeco(Integer acteco) {
        this.acteco = acteco;
    }

    public Integer getCodigoSucursal() {
        return codigoSucursal;
    }

    public void setCodigoSucursal(Integer codigoSucursal) {
        this.codigoSucursal = codigoSucursal;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getComuna() {
        return comuna;
    }

    public void setComuna(String comuna) {
        this.comuna = comuna;
    }

    public boolean isBoletasCertificadas() {
        return boletasCertificadas;
    }

    public void setBoletasCertificadas(boolean boletasCertificadas) {
        this.boletasCertificadas = boletasCertificadas;
    }

    public boolean isBoletasHabilitadas() {
        return boletasHabilitadas;
    }

    public void setBoletasHabilitadas(boolean boletasHabilitadas) {
        this.boletasHabilitadas = boletasHabilitadas;
    }

    public boolean isBoletasVerificadas() {
        return boletasVerificadas;
    }

    public void setBoletasVerificadas(boolean boletasVerificadas) {
        this.boletasVerificadas = boletasVerificadas;
    }

    public boolean isComprobanteHabilitado() {
        return comprobanteHabilitado;
    }

    public void setComprobanteHabilitado(boolean comprobanteHabilitado) {
        this.comprobanteHabilitado = comprobanteHabilitado;
    }

    public LocalDateTime getVerificadoEn() {
        return verificadoEn;
    }

    public void setVerificadoEn(LocalDateTime verificadoEn) {
        this.verificadoEn = verificadoEn;
    }

    public Long getPruebaFolio() {
        return pruebaFolio;
    }

    public void setPruebaFolio(Long pruebaFolio) {
        this.pruebaFolio = pruebaFolio;
    }

    public String getPruebaEstado() {
        return pruebaEstado;
    }

    public void setPruebaEstado(String pruebaEstado) {
        this.pruebaEstado = pruebaEstado;
    }

    public String getPruebaMensaje() {
        return pruebaMensaje;
    }

    public void setPruebaMensaje(String pruebaMensaje) {
        this.pruebaMensaje = pruebaMensaje;
    }

    public LocalDateTime getCertificadoEn() {
        return certificadoEn;
    }

    public void setCertificadoEn(LocalDateTime certificadoEn) {
        this.certificadoEn = certificadoEn;
    }

    public LocalDateTime getActualizadaEn() {
        return actualizadaEn;
    }

    public void setActualizadaEn(LocalDateTime actualizadaEn) {
        this.actualizadaEn = actualizadaEn;
    }
}
