package enlace;

import java.util.Arrays;

/**
 * Transparencia por relleno de bits (bit stuffing, como en HDLC).
 * Emisor: despues de cinco 1 seguidos inserta un 0, incluso al final del cuerpo.
 * Asi el cuerpo nunca tiene seis 1 seguidos y el patron 01111110 solo puede ser el delimitador,
 * aunque el mensaje contenga '~' (01111110) o el checksum/CRC/Hamming formen ese patron.
 * Receptor: despues de cinco 1 seguidos el siguiente bit debe ser 0 y se descarta.
 */
public final class Transparencia {

    private Transparencia() {
    }

    /** bits = cuerpo con relleno; origen[i] = indice del bit original, o -1 si es un 0 de relleno. */
    public record Relleno(int[] bits, int[] origen) {
    }

    public static Relleno rellenar(int[] cuerpo) {
        int[] bits = new int[cuerpo.length + cuerpo.length / 5];
        int[] origen = new int[bits.length];
        int n = 0;
        int unos = 0;
        for (int i = 0; i < cuerpo.length; i++) {
            bits[n] = cuerpo[i];
            origen[n++] = i;
            unos = cuerpo[i] == 1 ? unos + 1 : 0;
            if (unos == 5) {
                bits[n] = 0;
                origen[n++] = -1;
                unos = 0;
            }
        }
        return new Relleno(Arrays.copyOf(bits, n), Arrays.copyOf(origen, n));
    }

    /** Quita el relleno; null si la secuencia es imposible (seis 1 seguidos o falta el 0 final). */
    public static int[] quitarRelleno(int[] bits) {
        int[] cuerpo = new int[bits.length];
        int n = 0;
        int unos = 0;
        for (int b : bits) {
            if (unos == 5) {
                if (b == 1) {
                    return null;
                }
                unos = 0;           // era el 0 de relleno: se descarta
                continue;
            }
            cuerpo[n++] = b;
            unos = b == 1 ? unos + 1 : 0;
        }
        return unos == 5 ? null : Arrays.copyOf(cuerpo, n);
    }
}
