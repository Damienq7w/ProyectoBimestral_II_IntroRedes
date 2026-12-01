package canal;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Canal simulado. Solo recibe y entrega niveles de senal: no conoce bits, campos ni el mensaje.
 * Un simbolo Manchester k ocupa los niveles 2k y 2k+1 (k = indice del bit transmitido).
 *   - Inversion de ambos niveles: 01 <-> 10. El simbolo sigue siendo valido pero el bit cambia.
 *   - Alteracion de un nivel: 01 -> 00 u 11. El simbolo queda invalido (error fisico).
 */
public final class Canal {

    public enum Tipo { INVERTIR_SIMBOLO, ALTERAR_NIVEL }

    /** nivel: 0 = primera mitad del simbolo, 1 = segunda mitad (solo para ALTERAR_NIVEL). */
    public record Alteracion(Tipo tipo, int simbolo, int nivel) {
        @Override
        public String toString() {
            return tipo == Tipo.INVERTIR_SIMBOLO
                    ? "inversión de ambos niveles del símbolo " + simbolo
                    : "alteración de la " + (nivel == 0 ? "primera" : "segunda") + " mitad del símbolo " + simbolo;
        }
    }

    private final List<Alteracion> alteraciones = new ArrayList<>();

    public void invertirSimbolo(int simbolo) {
        alteraciones.add(new Alteracion(Tipo.INVERTIR_SIMBOLO, simbolo, -1));
    }

    public void alterarNivel(int simbolo, int nivel) {
        if (nivel != 0 && nivel != 1) {
            throw new IllegalArgumentException("el nivel debe ser 0 (primera mitad) o 1 (segunda mitad)");
        }
        alteraciones.add(new Alteracion(Tipo.ALTERAR_NIVEL, simbolo, nivel));
    }

    /** Errores en simbolos distintos elegidos al azar; la semilla hace la prueba reproducible. */
    public void agregarAleatorias(int cantidad, Tipo tipo, long semilla, int simbolos) {
        if (cantidad < 1 || cantidad > simbolos) {
            throw new IllegalArgumentException("la cantidad debe estar entre 1 y " + simbolos);
        }
        Random azar = new Random(semilla);
        Set<Integer> elegidos = new LinkedHashSet<>();
        while (elegidos.size() < cantidad) {
            elegidos.add(azar.nextInt(simbolos));
        }
        for (int simbolo : elegidos) {
            if (tipo == Tipo.INVERTIR_SIMBOLO) {
                invertirSimbolo(simbolo);
            } else {
                alterarNivel(simbolo, azar.nextInt(2));
            }
        }
    }

    public List<Alteracion> alteraciones() {
        return List.copyOf(alteraciones);
    }

    public int[] transmitir(int[] senal) {
        int[] salida = senal.clone();
        for (Alteracion a : alteraciones) {
            int i = 2 * a.simbolo();
            if (a.simbolo() < 0 || i + 1 >= salida.length) {
                throw new IllegalArgumentException("el símbolo " + a.simbolo() + " no existe (la señal tiene "
                        + salida.length / 2 + " símbolos)");
            }
            if (a.tipo() == Tipo.INVERTIR_SIMBOLO) {
                salida[i] ^= 1;
                salida[i + 1] ^= 1;
            } else {
                salida[i + a.nivel()] ^= 1;
            }
        }
        return salida;
    }
}
