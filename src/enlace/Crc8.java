package enlace;

import modelo.Bits;

/**
 * CRC de 8 bits con polinomio generador G(x) = x^8 + x^2 + x + 1  ->  1 0000 0111 (0x107).
 * Es el CRC-8 de la cabecera ATM (HEC).
 * - Grado 8 -> 8 bits de CRC: detecta toda rafaga de errores de longitud <= 8.
 * - G(1) = 1+1+1+1 = 0, o sea G(x) tiene el factor (x+1): detecta todo error con numero impar de bits.
 *
 * Emisor: se agregan 8 ceros, se divide modulo 2 (XOR) y el residuo es el CRC.
 * Receptor: se divide todo lo recibido (datos + CRC); residuo 0 = sin error detectado.
 */
public final class Crc8 {

    public static final int[] GENERADOR = {1, 0, 0, 0, 0, 0, 1, 1, 1};
    public static final int GRADO = GENERADOR.length - 1;

    private Crc8() {
    }

    public static int[] calcular(int[] bits) {
        return residuo(Bits.concatenar(bits, new int[GRADO]));
    }

    public static boolean verificar(int[] bitsConCrc) {
        for (int b : residuo(bitsConCrc)) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    /** Division larga modulo 2: donde el dividendo tiene un 1 se le aplica XOR con el generador. */
    public static int[] residuo(int[] dividendo) {
        int[] r = dividendo.clone();
        for (int i = 0; i + GENERADOR.length <= r.length; i++) {
            if (r[i] == 1) {
                for (int j = 0; j < GENERADOR.length; j++) {
                    r[i + j] ^= GENERADOR[j];
                }
            }
        }
        return Bits.tramo(r, r.length - GRADO, GRADO);
    }
}
