package emisor;

import enlace.Protocolo;
import enlace.Trama;
import enlace.Transparencia;
import fisica.Manchester;
import modelo.Bits;
import modelo.Campo;

/**
 * Emisor: mensaje -> trama (enlace) -> relleno de bits (transparencia) -> senal Manchester (fisica).
 */
public final class Emisor {

    public Transmision transmitir(String mensaje) {
        String error = Protocolo.validarEntrada(mensaje);
        if (error != null) {
            throw new IllegalArgumentException("Entrada rechazada: " + error);
        }
        Trama trama = Trama.encapsular(mensaje);
        Transparencia.Relleno relleno = Transparencia.rellenar(trama.cuerpo());
        int[] bits = Bits.concatenar(Protocolo.DELIMITADOR, relleno.bits());

        Campo[] campos = new Campo[bits.length];
        for (int i = 0; i < bits.length; i++) {
            if (i < Protocolo.BITS_DELIMITADOR) {
                campos[i] = Campo.DELIMITADOR;
            } else {
                int origen = relleno.origen()[i - Protocolo.BITS_DELIMITADOR];
                campos[i] = origen < 0 ? Campo.RELLENO : Protocolo.campoDelCuerpo(origen, trama.caracteres());
            }
        }
        return new Transmision(mensaje, trama, bits, campos, Manchester.codificar(bits));
    }
}
