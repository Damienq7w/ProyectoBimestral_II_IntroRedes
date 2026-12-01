package experimento;

import canal.Canal;
import emisor.Emisor;
import emisor.Transmision;
import enlace.InternetChecksum;
import enlace.Protocolo;
import enlace.Trama;
import fisica.Manchester;
import java.io.PrintStream;
import modelo.Bits;
import receptor.Receptor;
import receptor.ResultadoRecepcion;

/**
 * Controlador experimental: conecta emisor -> canal -> receptor y muestra cada transformacion.
 * Es el UNICO que conoce el original y lo compara con lo recibido, despues de que el receptor decidio.
 */
public final class ControladorExperimental {

    private final PrintStream out;

    public ControladorExperimental(PrintStream out) {
        this.out = out;
    }

    public PrintStream salida() {
        return out;
    }

    /** Emite la trama y muestra mensaje, campos, mapa de bits, eficiencia y senal. */
    public Transmision emitir(String mensaje) {
        Transmision tx = new Emisor().transmitir(mensaje);
        Trama t = tx.trama();
        int n = t.caracteres();

        out.println("=================== EMISOR ===================");
        out.println("Mensaje: \"" + mensaje + "\" (" + n + " caracteres, " + 8 * n + " bits útiles)");
        for (char c : mensaje.toCharArray()) {
            out.printf("  '%c' = %3d = %s%n", c, (int) c, Bits.texto(Bits.deEntero(c, 8)));
        }

        out.println("Trama (campos lógicos, antes del relleno):");
        out.printf("  %-12s %3d bits  %s%n", "DELIMITADOR", Protocolo.BITS_DELIMITADOR, Bits.texto(Protocolo.DELIMITADOR));
        out.printf("  %-12s %3d bits  %s  (= %d)%n", "LONGITUD", Protocolo.BITS_LONGITUD, Bits.texto(t.longitud()), n);
        out.printf("  %-12s %3d bits  %s%n", "DATOS", 8 * n, Bits.texto(t.datos(), 8));
        out.printf("  %-12s %3d bits  %s  (0x%04X)%n", "CHECKSUM", Protocolo.BITS_CHECKSUM,
                Bits.texto(t.checksum(), 8), Bits.aEntero(t.checksum()));
        out.printf("  %-12s %3d bits  %s%n", "CRC-8", Protocolo.BITS_CRC, Bits.texto(t.crc()));
        int r = Protocolo.bitsHamming(n) - 1;
        out.printf("  %-12s %3d bits  %s  (p1, p2, p4, ..., p%d, pG)%n", "HAMMING", r + 1, Bits.texto(t.hamming()), 1 << (r - 1));

        out.println("Mapa de bits transmitidos (índice = símbolo Manchester; D=delim L=long M=datos "
                + "C=checksum R=CRC H=Hamming s=relleno):");
        int[] bits = tx.bitsTransmitidos();
        for (int i = 0; i < bits.length; i += 32) {
            int fin = Math.min(i + 32, bits.length);
            StringBuilder letras = new StringBuilder();
            for (int j = i; j < fin; j++) {
                if (j > i && (j - i) % 8 == 0) {
                    letras.append(' ');
                }
                letras.append(tx.campos()[j].letra);
            }
            out.printf("  %4d: %s%n        %s%n", i, Bits.texto(Bits.tramo(bits, i, fin - i), 8), letras);
        }

        mostrarEficiencia(tx);
        out.println("Señal Manchester transmitida (0 = 10, 1 = 01):");
        Manchester.filas(tx.senal(), 16).forEach(f -> out.println("  " + f));
        return tx;
    }

    private void mostrarEficiencia(Transmision tx) {
        int n = tx.trama().caracteres();
        int utiles = 8 * n;
        int logica = Protocolo.bitsTrama(n);
        int relleno = tx.bitsRelleno();
        int total = logica + relleno;
        int rellenoCalculo = InternetChecksum.necesitaRelleno(n + 1) ? 8 : 0;
        out.println("Eficiencia:");
        out.printf("  Bits útiles (datos)                 %4d%n", utiles);
        out.printf("  Cabecera (delimitador + longitud)   %4d%n", Protocolo.BITS_DELIMITADOR + Protocolo.BITS_LONGITUD);
        out.printf("  Checksum                            %4d   (relleno de cálculo NO transmitido: %d bits)%n",
                Protocolo.BITS_CHECKSUM, rellenoCalculo);
        out.printf("  CRC-8                               %4d%n", Protocolo.BITS_CRC);
        out.printf("  Redundancia Hamming (r + 1)         %4d%n", Protocolo.bitsHamming(n));
        out.printf("  Trama lógica                        %4d%n", logica);
        out.printf("  Relleno de bits transmitido         %4d%n", relleno);
        out.printf("  Trama transmitida                   %4d%n", total);
        out.printf("  Intervalos Manchester               %4d%n", 2 * total);
        out.printf("  Eficiencia = 100 x %d / %d = %.2f %%%n", utiles, total, 100.0 * utiles / total);
        out.printf("  Sobrecarga = 100 x (%d - %d) / %d = %.2f %%%n", total, utiles, total, 100.0 * (total - utiles) / total);
    }

    /** Pasa la senal por el canal, la entrega al receptor y luego compara con el original. */
    public ResultadoRecepcion recibir(Transmision tx, Canal canal) {
        out.println("=================== CANAL ====================");
        int[] recibida = canal.transmitir(tx.senal());
        if (canal.alteraciones().isEmpty()) {
            out.println("Sin alteraciones.");
        }
        for (Canal.Alteracion a : canal.alteraciones()) {
            int k = a.simbolo();
            out.printf("  %s  [%d%d -> %d%d]  (%s)%n", a, tx.senal()[2 * k], tx.senal()[2 * k + 1],
                    recibida[2 * k], recibida[2 * k + 1], tx.describir(k));
        }

        out.println("=================== RECEPTOR =================");
        ResultadoRecepcion resultado = new Receptor().recibir(recibida);
        resultado.diagnostico().forEach(linea -> out.println("  " + linea));
        out.println("ESTADO FINAL: " + resultado.estado().descripcion);

        out.println("====== CONTROLADOR EXPERIMENTAL (fuera del receptor) ======");
        if (!resultado.estado().aceptada()) {
            out.println("Trama rechazada. Original: \"" + tx.mensaje() + "\"");
        } else if (resultado.mensaje().equals(tx.mensaje())) {
            out.println("El mensaje recuperado coincide con el original.");
        } else {
            out.println("ACEPTACION INCORRECTA: se aceptó \"" + resultado.mensaje() + "\" pero el original era \""
                    + tx.mensaje() + "\"");
        }
        out.println();
        return resultado;
    }
}
