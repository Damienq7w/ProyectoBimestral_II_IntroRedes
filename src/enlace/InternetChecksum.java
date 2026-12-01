package enlace;

/**
 * Internet Checksum de 16 bits (RFC 1071).
 * Los bytes se toman de dos en dos formando palabras de 16 bits; se suman en complemento a uno
 * (el acarreo que sale del bit 16 se vuelve a sumar: acarreo circular) y al final se complementa.
 *
 * Relleno de calculo: si la cantidad de bytes es impar se agrega un byte 00000000 al final
 * SOLO para calcular. Ese byte no se transmite.
 */
public final class InternetChecksum {

    private InternetChecksum() {
    }

    public static boolean necesitaRelleno(int cantidadBytes) {
        return cantidadBytes % 2 != 0;
    }

    /** Suma en complemento a uno de las palabras de 16 bits. */
    static int suma(int[] bytes) {
        int suma = 0;
        for (int i = 0; i < bytes.length; i += 2) {
            int alto = bytes[i];
            int bajo = i + 1 < bytes.length ? bytes[i + 1] : 0;   // relleno de calculo
            suma += (alto << 8) | bajo;
            suma = (suma & 0xFFFF) + (suma >>> 16);              // acarreo circular
        }
        return suma;
    }

    public static int calcular(int[] bytes) {
        return ~suma(bytes) & 0xFFFF;                             // complemento final
    }

    /** El receptor suma datos + checksum recibido: si nada cambio, el resultado es 0xFFFF. */
    public static boolean verificar(int[] bytes, int checksum) {
        int total = suma(bytes) + checksum;
        total = (total & 0xFFFF) + (total >>> 16);
        return total == 0xFFFF;
    }
}
