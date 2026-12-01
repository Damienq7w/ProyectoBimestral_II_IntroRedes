package emisor;

import enlace.Trama;
import modelo.Campo;

/**
 * Todo lo que produjo el emisor para una trama.
 * bitsTransmitidos = delimitador + cuerpo con relleno; campos[i] dice a que campo pertenece el bit i.
 * El bit i viaja en el simbolo Manchester i (niveles 2i y 2i+1).
 */
public record Transmision(String mensaje, Trama trama, int[] bitsTransmitidos, Campo[] campos, int[] senal) {

    public int bitsRelleno() {
        int total = 0;
        for (Campo c : campos) {
            if (c == Campo.RELLENO) {
                total++;
            }
        }
        return total;
    }

    /** Indice del bit transmitido (= simbolo Manchester) que lleva el bit 'desplazamiento' del campo. */
    public int indice(Campo campo, int desplazamiento) {
        int visto = 0;
        for (int i = 0; i < campos.length; i++) {
            if (campos[i] == campo && visto++ == desplazamiento) {
                return i;
            }
        }
        throw new IllegalArgumentException("el campo " + campo + " no tiene el bit " + desplazamiento);
    }

    /** Ej.: "DATOS bit 10". */
    public String describir(int indice) {
        if (indice < 0 || indice >= campos.length) {
            return "fuera de la trama";
        }
        Campo campo = campos[indice];
        if (campo == Campo.RELLENO) {
            return "bit de relleno";
        }
        int posicion = 0;
        for (int i = 0; i < indice; i++) {
            if (campos[i] == campo) {
                posicion++;
            }
        }
        return campo + " bit " + posicion;
    }
}
