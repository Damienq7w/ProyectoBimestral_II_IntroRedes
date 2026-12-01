package modelo;

/** Los cinco estados finales que exige el documento del proyecto. */
public enum EstadoRecepcion {
    ACEPTADA_SIN_ERRORES("Aceptación sin errores detectados"),
    ACEPTADA_TRAS_CORRECCION("Aceptación tras corrección"),
    RECHAZO_FISICO("Rechazo por error físico"),
    RECHAZO_ENTRAMADO("Rechazo por error de entramado"),
    RECHAZO_INTEGRIDAD("Rechazo por error de integridad");

    public final String descripcion;

    EstadoRecepcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public boolean aceptada() {
        return this == ACEPTADA_SIN_ERRORES || this == ACEPTADA_TRAS_CORRECCION;
    }
}
