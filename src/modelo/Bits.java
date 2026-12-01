package modelo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Operaciones basicas sobre bits representados como arreglos de 0 y 1.
 * Convencion del proyecto: el bit mas significativo va primero (MSB primero).
 */
public final class Bits {

    private Bits() {
    }

    /** Valor entero -> 'ancho' bits. Ej.: deEntero(72, 8) = 01001000 ('H'). */
    public static int[] deEntero(int valor, int ancho) {
        int[] bits = new int[ancho];
        for (int i = 0; i < ancho; i++) {
            bits[i] = (valor >> (ancho - 1 - i)) & 1;
        }
        return bits;
    }

    /** Bits -> valor entero. */
    public static int aEntero(int[] bits) {
        int valor = 0;
        for (int b : bits) {
            valor = (valor << 1) | b;
        }
        return valor;
    }

    /** Agrupa los bits de 8 en 8 y devuelve el valor de cada byte. */
    public static int[] aBytes(int[] bits) {
        int[] bytes = new int[bits.length / 8];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = aEntero(tramo(bits, 8 * i, 8));
        }
        return bytes;
    }

    public static int[] concatenar(int[]... partes) {
        int total = 0;
        for (int[] parte : partes) {
            total += parte.length;
        }
        int[] resultado = new int[total];
        int i = 0;
        for (int[] parte : partes) {
            System.arraycopy(parte, 0, resultado, i, parte.length);
            i += parte.length;
        }
        return resultado;
    }

    public static int[] tramo(int[] bits, int desde, int ancho) {
        return Arrays.copyOfRange(bits, desde, desde + ancho);
    }

    /** Texto de los bits, separado en grupos (0 = sin separar). */
    public static String texto(int[] bits, int grupo) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bits.length; i++) {
            if (i > 0 && grupo > 0 && i % grupo == 0) {
                sb.append(' ');
            }
            sb.append(bits[i]);
        }
        return sb.toString();
    }

    public static String texto(int[] bits) {
        return texto(bits, 0);
    }

    /** Filas numeradas de 'porFila' bits (agrupados de 8) para mostrar tramas largas en consola. */
    public static List<String> filas(int[] bits, int porFila) {
        List<String> filas = new ArrayList<>();
        for (int i = 0; i < bits.length; i += porFila) {
            int[] fila = tramo(bits, i, Math.min(porFila, bits.length - i));
            filas.add(String.format("%4d: %s", i, texto(fila, 8)));
        }
        return filas;
    }
}
