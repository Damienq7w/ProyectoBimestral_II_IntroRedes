package enlace;

import modelo.Campo;

/**
 * Especificacion del protocolo de enlace (decisiones del grupo; ver ESPECIFICACION.md).
 *
 *   DELIMITADOR(8) | LONGITUD(8) | DATOS(8n) | CHECKSUM(16) | CRC(8) | HAMMING(r+1)
 *   \___ cabecera (16) ___/                     \__________ cola __________/
 *
 * - Delimitador 01111110. Todo lo que sigue va con relleno de bits (bit stuffing).
 * - LONGITUD = numero de caracteres n (1..10). DATOS = 8 bits por caracter ASCII.
 * - Alcance acumulativo: Checksum(LONGITUD+DATOS), CRC(+CHECKSUM), Hamming(+CRC).
 * - Todos los campos se transmiten con el bit mas significativo primero.
 */
public final class Protocolo {

    public static final int[] DELIMITADOR = {0, 1, 1, 1, 1, 1, 1, 0};
    public static final int BITS_DELIMITADOR = 8;
    public static final int BITS_LONGITUD = 8;
    public static final int BITS_CARACTER = 8;
    public static final int BITS_CHECKSUM = 16;
    public static final int BITS_CRC = 8;
    public static final int MIN_CARACTERES = 1;
    public static final int MAX_CARACTERES = 10;

    private Protocolo() {
    }

    /** Bits que protege Hamming: LONGITUD + DATOS + CHECKSUM + CRC. */
    public static int bitsProtegidos(int n) {
        return BITS_LONGITUD + BITS_CARACTER * n + BITS_CHECKSUM + BITS_CRC;
    }

    public static int bitsHamming(int n) {
        return HammingSecded.bitsRedundancia(bitsProtegidos(n));
    }

    /** Cuerpo = todo lo que va despues del delimitador (sin contar el relleno). */
    public static int bitsCuerpo(int n) {
        return bitsProtegidos(n) + bitsHamming(n);
    }

    public static int bitsTrama(int n) {
        return BITS_DELIMITADOR + bitsCuerpo(n);
    }

    /**
     * Deduce cuantos caracteres trae la trama a partir del tamano del cuerpo recibido,
     * sin leer el campo LONGITUD (que podria venir alterado). -1 si no corresponde a ninguna trama.
     * Funciona porque cada n de 1 a 10 produce un tamano de cuerpo distinto.
     */
    public static int caracteresSegunTamano(int bitsCuerpo) {
        for (int n = MIN_CARACTERES; n <= MAX_CARACTERES; n++) {
            if (bitsCuerpo(n) == bitsCuerpo) {
                return n;
            }
        }
        return -1;
    }

    /** Posicion (dentro del cuerpo) donde empieza cada campo. */
    public static int inicioCampo(Campo campo, int n) {
        return switch (campo) {
            case LONGITUD -> 0;
            case DATOS -> BITS_LONGITUD;
            case CHECKSUM -> BITS_LONGITUD + BITS_CARACTER * n;
            case CRC -> BITS_LONGITUD + BITS_CARACTER * n + BITS_CHECKSUM;
            case HAMMING -> bitsProtegidos(n);
            default -> throw new IllegalArgumentException(campo + " no forma parte del cuerpo");
        };
    }

    /** Campo al que pertenece el bit 'desplazamiento' del cuerpo. */
    public static Campo campoDelCuerpo(int desplazamiento, int n) {
        if (desplazamiento < inicioCampo(Campo.DATOS, n)) {
            return Campo.LONGITUD;
        }
        if (desplazamiento < inicioCampo(Campo.CHECKSUM, n)) {
            return Campo.DATOS;
        }
        if (desplazamiento < inicioCampo(Campo.CRC, n)) {
            return Campo.CHECKSUM;
        }
        if (desplazamiento < inicioCampo(Campo.HAMMING, n)) {
            return Campo.CRC;
        }
        return Campo.HAMMING;
    }

    /** ASCII imprimible: del espacio (32) a la virgulilla '~' (126). */
    public static boolean caracterValido(char c) {
        return c >= 0x20 && c <= 0x7E;
    }

    /** null si la entrada es valida; si no, el motivo del rechazo. Los espacios cuentan como caracteres. */
    public static String validarEntrada(String mensaje) {
        if (mensaje == null || mensaje.isEmpty()) {
            return "la entrada está vacía";
        }
        if (mensaje.length() > MAX_CARACTERES) {
            return "tiene " + mensaje.length() + " caracteres (máximo " + MAX_CARACTERES + ")";
        }
        for (int i = 0; i < mensaje.length(); i++) {
            char c = mensaje.charAt(i);
            if (!caracterValido(c)) {
                return "el carácter en la posición " + (i + 1) + " (código " + (int) c + ") no es ASCII imprimible";
            }
        }
        return null;
    }
}
