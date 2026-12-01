package fisica;

import java.util.ArrayList;
import java.util.List;

/**
 * Capa fisica: codificacion Manchester con la convencion propuesta en el documento (IEEE 802.3):
 *   bit 0 = alto-bajo = 10
 *   bit 1 = bajo-alto = 01
 * Cada bit ocupa dos intervalos (niveles) de senal; la transicion a mitad de bit es obligatoria.
 */
public final class Manchester {

    private Manchester() {
    }

    /** bits = bits reconstruidos; simbolosInvalidos = indices de simbolos 00 u 11. */
    public record Decodificacion(int[] bits, List<Integer> simbolosInvalidos) {
        public boolean valida() {
            return simbolosInvalidos.isEmpty();
        }
    }

    public static int[] codificar(int[] bits) {
        int[] niveles = new int[bits.length * 2];
        for (int i = 0; i < bits.length; i++) {
            niveles[2 * i] = 1 - bits[i];   // primera mitad
            niveles[2 * i + 1] = bits[i];   // segunda mitad
        }
        return niveles;
    }

    public static Decodificacion decodificar(int[] niveles) {
        int simbolos = niveles.length / 2;
        int[] bits = new int[simbolos];
        List<Integer> invalidos = new ArrayList<>();
        for (int k = 0; k < simbolos; k++) {
            int primera = niveles[2 * k];
            int segunda = niveles[2 * k + 1];
            if (primera == segunda) {
                invalidos.add(k);           // 00 u 11: no hay transicion a mitad de bit
            } else {
                bits[k] = segunda;          // 01 -> 1, 10 -> 0
            }
        }
        if (niveles.length % 2 != 0) {
            invalidos.add(simbolos);        // sobra medio simbolo
        }
        return new Decodificacion(bits, invalidos);
    }

    /** Filas numeradas por indice de simbolo para mostrar la senal en consola. */
    public static List<String> filas(int[] niveles, int simbolosPorFila) {
        List<String> filas = new ArrayList<>();
        int simbolos = niveles.length / 2;
        for (int k = 0; k < simbolos; k += simbolosPorFila) {
            StringBuilder sb = new StringBuilder(String.format("%4d: ", k));
            for (int j = k; j < Math.min(k + simbolosPorFila, simbolos); j++) {
                sb.append(niveles[2 * j]).append(niveles[2 * j + 1]).append(' ');
            }
            filas.add(sb.toString().stripTrailing());
        }
        return filas;
    }
}
