package cl.opticas.api.opticas;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "opticas")
public class Optica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false, length = 180, updatable = false)
    private String slug;

    @Column(name = "rut_empresa", nullable = false, length = 20)
    private String rutEmpresa;

    @Column(nullable = false, length = 250)
    private String direccion;

    @Column(nullable = false, length = 100)
    private String comuna;

    @Column(length = 30)
    private String telefono;

    @Column(nullable = false)
    private boolean activa = true;

    /** Color de marca de la optica en formato #RRGGBB. */
    @Column(name = "color_marca", nullable = false, length = 7)
    private String colorMarca = "#254EEB";

    /** Logo de la optica. Nulo cuando la optica usa el isotipo de Enfoca. */
    @Column(name = "logo")
    private byte[] logo;

    @Column(name = "logo_tipo", length = 40)
    private String logoTipo;

    /** Hash del contenido, usado para cachear la imagen de forma inmutable. */
    @Column(name = "logo_hash", length = 64)
    private String logoHash;

    /**
     * Tope de usuarios activos de la optica. Nulo significa ilimitado. Lo fija
     * el plan contratado; mientras la rama de medios de pago no este fusionada,
     * se administra directamente en la optica.
     */
    @Column(name = "max_usuarios")
    private Integer maxUsuarios;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    // --- Configuracion editable desde "Mi optica" ---------------------

    /** Razon social que se imprime en documentos. */
    @Column(name = "razon_social", length = 200)
    private String razonSocial;

    @Column(length = 200)
    private String giro;

    @Column(name = "email_contacto", length = 150)
    private String emailContacto;

    @Column(name = "sitio_web", length = 200)
    private String sitioWeb;

    @Column(length = 100)
    private String region;

    /** Texto al pie de los documentos impresos. */
    @Column(name = "pie_documento", length = 300)
    private String pieDocumento;

    /** Mensaje que se imprime al pie de las recetas. */
    @Column(name = "mensaje_receta", length = 500)
    private String mensajeReceta;

    /** Dias de anticipacion para avisar que un producto esta por agotarse. */
    @Column(name = "dias_alerta_stock", nullable = false)
    private Integer diasAlertaStock = 30;

    @Column(name = "hora_apertura", nullable = false, length = 5)
    private String horaApertura = "09:00";

    @Column(name = "hora_cierre", nullable = false, length = 5)
    private String horaCierre = "19:00";

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getSlug() { return slug; }

    public void setSlug(String slug) { this.slug = slug; }

    public String getRutEmpresa() {
        return rutEmpresa;
    }

    public void setRutEmpresa(String rutEmpresa) {
        this.rutEmpresa = rutEmpresa;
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

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    public String getColorMarca() {
        return colorMarca;
    }

    public void setColorMarca(String colorMarca) {
        this.colorMarca = colorMarca;
    }

    public byte[] getLogo() {
        return logo;
    }

    public void setLogo(byte[] logo) {
        this.logo = logo;
    }

    public String getLogoTipo() {
        return logoTipo;
    }

    public void setLogoTipo(String logoTipo) {
        this.logoTipo = logoTipo;
    }

    public String getLogoHash() {
        return logoHash;
    }

    public void setLogoHash(String logoHash) {
        this.logoHash = logoHash;
    }

    public Integer getMaxUsuarios() {
        return maxUsuarios;
    }

    public void setMaxUsuarios(Integer maxUsuarios) {
        this.maxUsuarios = maxUsuarios;
    }

    /** Indica si la optica tiene un logo propio cargado. */
    public boolean tieneLogo() {
        return logo != null && logo.length > 0;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public void setRazonSocial(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    public String getGiro() {
        return giro;
    }

    public void setGiro(String giro) {
        this.giro = giro;
    }

    public String getEmailContacto() {
        return emailContacto;
    }

    public void setEmailContacto(String emailContacto) {
        this.emailContacto = emailContacto;
    }

    public String getSitioWeb() {
        return sitioWeb;
    }

    public void setSitioWeb(String sitioWeb) {
        this.sitioWeb = sitioWeb;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getPieDocumento() {
        return pieDocumento;
    }

    public void setPieDocumento(String pieDocumento) {
        this.pieDocumento = pieDocumento;
    }

    public String getMensajeReceta() {
        return mensajeReceta;
    }

    public void setMensajeReceta(String mensajeReceta) {
        this.mensajeReceta = mensajeReceta;
    }

    public Integer getDiasAlertaStock() {
        return diasAlertaStock;
    }

    public void setDiasAlertaStock(Integer diasAlertaStock) {
        this.diasAlertaStock = diasAlertaStock;
    }

    public String getHoraApertura() {
        return horaApertura;
    }

    public void setHoraApertura(String horaApertura) {
        this.horaApertura = horaApertura;
    }

    public String getHoraCierre() {
        return horaCierre;
    }

    public void setHoraCierre(String horaCierre) {
        this.horaCierre = horaCierre;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }
}
