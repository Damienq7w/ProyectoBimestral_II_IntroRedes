package enlace;

/**
 * Hamming extendido SECDED: corrige 1 error y detecta 2.
 *
 * Palabra logica (posiciones 1..m+r): las potencias de 2 (1, 2, 4, 8, ...) son paridades y las demas
 * posiciones llevan, en orden, los m bits protegidos. r es el menor entero con 2^r >= m + r + 1.
 * Cada paridad p(2^k) hace par la suma de las posiciones que tienen el bit k encendido.
 * La paridad global pG hace par la palabra completa.
 *
 * En la trama la redundancia NO se intercala: viaja en la cola como p1, p2, p4, ..., p(2^(r-1)), pG.
 * El receptor vuelve a armar la palabra logica con los campos recibidos.
 */
public final class HammingSecded {

    private HammingSecded() {
    }

    public enum Tipo { SIN_ERROR, ERROR_SIMPLE, ERROR_DOBLE, FUERA_DE_RANGO }

    /** posicion = posicion logica del error simple (0 = bit de paridad global); -1 si no aplica. */
    public record Diagnostico(int sindrome, boolean paridadGlobalOk, Tipo tipo, int posicion) {
    }

    public static int bitsParidad(int m) {
        int r = 0;
        while ((1 << r) < m + r + 1) {
            r++;
        }
        return r;
    }

    public static int bitsRedundancia(int m) {
        return bitsParidad(m) + 1;
    }

    public static boolean esPotenciaDeDos(int x) {
        return x > 0 && (x & (x - 1)) == 0;
    }

    /** Palabra logica con indices 1..m+r (el indice 0 no se usa). */
    public static int[] palabraLogica(int[] datos, int[] redundancia) {
        int r = bitsParidad(datos.length);
        int[] palabra = new int[datos.length + r + 1];
        int d = 0;
        int p = 0;
        for (int pos = 1; pos < palabra.length; pos++) {
            palabra[pos] = esPotenciaDeDos(pos) ? redundancia[p++] : datos[d++];
        }
        return palabra;
    }

    /** XOR de las posiciones que valen 1: 0 si todas las paridades se cumplen. */
    private static int sindrome(int[] palabra) {
        int s = 0;
        for (int pos = 1; pos < palabra.length; pos++) {
            if (palabra[pos] == 1) {
                s ^= pos;
            }
        }
        return s;
    }

    private static int paridad(int[] palabra) {
        int g = 0;
        for (int pos = 1; pos < palabra.length; pos++) {
            g ^= palabra[pos];
        }
        return g;
    }

    /** Devuelve la redundancia para la cola: p1, p2, p4, ..., pG. */
    public static int[] calcular(int[] datos) {
        int r = bitsParidad(datos.length);
        int[] redundancia = new int[r + 1];
        int[] palabra = palabraLogica(datos, redundancia);   // paridades aun en 0
        int s = sindrome(palabra);
        for (int k = 0; k < r; k++) {
            redundancia[k] = (s >> k) & 1;                   // asi el sindrome total queda en 0
            palabra[1 << k] = redundancia[k];
        }
        redundancia[r] = paridad(palabra);
        return redundancia;
    }

    public static Diagnostico diagnosticar(int[] datos, int[] redundancia) {
        int r = redundancia.length - 1;
        int[] palabra = palabraLogica(datos, redundancia);
        int s = sindrome(palabra);
        boolean globalOk = (paridad(palabra) ^ redundancia[r]) == 0;
        Tipo tipo;
        if (s == 0 && globalOk) {
            tipo = Tipo.SIN_ERROR;
        } else if (globalOk) {
            tipo = Tipo.ERROR_DOBLE;            // sindrome != 0 pero paridad global par: numero par de errores
        } else if (s < palabra.length) {
            tipo = Tipo.ERROR_SIMPLE;           // s = 0 -> el error esta en la propia paridad global
        } else {
            tipo = Tipo.FUERA_DE_RANGO;         // apunta fuera de la palabra: hubo mas de un error
        }
        return new Diagnostico(s, globalOk, tipo, tipo == Tipo.ERROR_SIMPLE ? s : -1);
    }

    /**
     * Invierte el bit de la posicion logica indicada.
     * Devuelve el indice del bit de datos corregido, o -1 si el corregido era un bit de redundancia.
     */
    public static int corregir(int[] datos, int[] redundancia, int posicion) {
        int r = redundancia.length - 1;
        if (posicion == 0) {
            redundancia[r] ^= 1;
            return -1;
        }
        if (esPotenciaDeDos(posicion)) {
            redundancia[Integer.numberOfTrailingZeros(posicion)] ^= 1;
            return -1;
        }
        int paridadesAntes = 32 - Integer.numberOfLeadingZeros(posicion);   // potencias de 2 <= posicion
        int indice = posicion - paridadesAntes - 1;
        datos[indice] ^= 1;
        return indice;
    }
}
