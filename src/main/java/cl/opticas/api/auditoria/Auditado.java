package cl.opticas.api.auditoria;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un endpoint cuyo acceso debe quedar registrado. Si el metodo no la
 * declara, el interceptor deduce el recurso desde la ruta.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditado {

    /** Nombre del recurso: cliente, receta, orden, usuario. */
    String recurso();

    /** Accion realizada: LEER, CREAR, MODIFICAR, ELIMINAR, EXPORTAR. */
    String accion();
}
