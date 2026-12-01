package pruebas;

import canal.Canal;
import emisor.Emisor;
import emisor.Transmision;
import enlace.Crc8;
import enlace.HammingSecded;
import enlace.InternetChecksum;
import enlace.Protocolo;
import enlace.Trama;
import enlace.Transparencia;
import experimento.Escenarios;
import fisica.Manchester;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import modelo.Bits;
import modelo.Campo;
import modelo.EstadoRecepcion;
import receptor.Receptor;
import receptor.ResultadoRecepcion;

/**
 * Pruebas automatizadas sin dependencias externas (sin JUnit).
 * Cada modulo se compara con resultados conocidos antes de probar el sistema integrado.
 */
public class PruebasSimulador {

    private static int total = 0;
    private static int ok = 0;

    private static void check(String nombre, boolean condicion) {
        total++;
        if (condicion) {
            ok++;
        }
        System.out.println((condicion ? "OK    " : "FALLA ") + nombre);
    }

    private static int[] bits(String texto) {
        return texto.chars().filter(c -> c == '0' || c == '1').map(c -> c - '0').toArray();
    }

    public static void main(String[] args) {
        System.out.println("=== PRUEBAS AUTOMATIZADAS: SIMULADOR DE ENLACE DE DATOS ===\n");
        representacion();
        checksum();
        crc();
        hamming();
        transparencia();
        manchester();
        protocolo();
        canal();
        barridoErrores();
        escenarios();
        System.out.println("\nResultado: " + ok + " de " + total + " pruebas correctas");
        if (ok != total) {
            System.exit(1);
        }
    }

    private static void representacion() {
        System.out.println("-- Representación binaria y validación de entrada");
        check("'H' = 01001000", Arrays.equals(Bits.deEntero('H', 8), bits("01001000")));
        check("espacio = 00100000", Arrays.equals(Bits.deEntero(' ', 8), bits("00100000")));
        check("\"HOLA RED\" = 64 bits útiles", Trama.encapsular("HOLA RED").datos().length == 64);
        check("se acepta un solo espacio \" \"", Protocolo.validarEntrada(" ") == null);
        check("se acepta '~' (126)", Protocolo.validarEntrada("~") == null);
        check("se rechaza la entrada vacía", Protocolo.validarEntrada("") != null);
        check("se rechazan 11 caracteres", Protocolo.validarEntrada("ABCDEFGHIJK") != null);
        check("se rechaza 'Ñ'", Protocolo.validarEntrada("Ñ") != null);
        check("se rechaza el tabulador", Protocolo.validarEntrada("A\tB") != null);
    }

    private static void checksum() {
        System.out.println("-- Internet Checksum");
        int[] rfc = {0x00, 0x01, 0xF2, 0x03, 0xF4, 0xF5, 0xF6, 0xF7};
        check("ejemplo RFC 1071 -> 0x220D", InternetChecksum.calcular(rfc) == 0x220D);
        check("verificación del ejemplo RFC 1071", InternetChecksum.verificar(rfc, 0x220D));
        check("detecta un cambio", !InternetChecksum.verificar(new int[]{0x00, 0x01, 0xF2, 0x03, 0xF4, 0xF5, 0xF6, 0xF6}, 0x220D));
        int[] impar = {0x41, 0x42, 0x43};
        int[] conRelleno = {0x41, 0x42, 0x43, 0x00};
        check("relleno de cálculo con byte 00 si la cantidad es impar",
                InternetChecksum.calcular(impar) == InternetChecksum.calcular(conRelleno));
        check("acarreo circular: 0xFFFF + 0x0001 -> suma 0x0001 -> checksum 0xFFFE",
                InternetChecksum.calcular(new int[]{0xFF, 0xFF, 0x00, 0x01}) == 0xFFFE);
    }

    private static void crc() {
        System.out.println("-- CRC-8 (x^8 + x^2 + x + 1)");
        int[] ascii = new int[0];
        for (char c : "123456789".toCharArray()) {
            ascii = Bits.concatenar(ascii, Bits.deEntero(c, 8));
        }
        check("CRC-8 de \"123456789\" = 0xF4 (valor de referencia)", Bits.aEntero(Crc8.calcular(ascii)) == 0xF4);

        Trama t = Trama.encapsular("REDES 2026");
        int[] palabra = Bits.concatenar(t.longitud(), t.datos(), t.checksum(), t.crc());
        check("trama de 10 caracteres: CRC verifica sin errores", Crc8.verificar(palabra));
        boolean todos1y2 = true;
        for (int i = 0; i < palabra.length; i++) {
            palabra[i] ^= 1;
            todos1y2 &= !Crc8.verificar(palabra);
            for (int j = i + 1; j < palabra.length; j++) {
                palabra[j] ^= 1;
                todos1y2 &= !Crc8.verificar(palabra);
                palabra[j] ^= 1;
            }
            palabra[i] ^= 1;
        }
        check("detecta TODOS los errores de 1 y 2 bits en " + palabra.length + " bits (búsqueda exhaustiva)", todos1y2);
        boolean todos3 = true;
        for (int i = 0; i < palabra.length; i++) {
            for (int j = i + 1; j < palabra.length; j++) {
                for (int k = j + 1; k < palabra.length; k++) {
                    palabra[i] ^= 1;
                    palabra[j] ^= 1;
                    palabra[k] ^= 1;
                    todos3 &= !Crc8.verificar(palabra);
                    palabra[i] ^= 1;
                    palabra[j] ^= 1;
                    palabra[k] ^= 1;
                }
            }
        }
        check("detecta TODOS los errores de 3 bits (impares, por el factor x+1)", todos3);
    }

    private static void hamming() {
        System.out.println("-- Hamming extendido SECDED");
        int[] datos = bits("1011");
        int[] red = HammingSecded.calcular(datos);
        int[] palabra = HammingSecded.palabraLogica(datos, red);
        check("Hamming(7,4) de 1011 = 0110011", Bits.texto(Bits.tramo(palabra, 1, 7)).equals("0110011"));
        check("m = 112 bits (10 caracteres) -> r = 7 y 8 bits de redundancia", HammingSecded.bitsRedundancia(112) == 8);
        check("m = 40 bits (1 carácter) -> 7 bits de redundancia", HammingSecded.bitsRedundancia(40) == 7);

        int[] m = Trama.encapsular("REDES 2026").protegidoHamming();
        int[] r = HammingSecded.calcular(m);
        int[] todo = Bits.concatenar(m, r);
        boolean simples = true;
        boolean dobles = true;
        for (int i = 0; i < todo.length; i++) {
            int[] a = todo.clone();
            a[i] ^= 1;
            int[] dm = Bits.tramo(a, 0, m.length);
            int[] dr = Bits.tramo(a, m.length, r.length);
            HammingSecded.Diagnostico d = HammingSecded.diagnosticar(dm, dr);
            if (d.tipo() == HammingSecded.Tipo.ERROR_SIMPLE) {
                HammingSecded.corregir(dm, dr, d.posicion());
            }
            simples &= d.tipo() == HammingSecded.Tipo.ERROR_SIMPLE && Arrays.equals(Bits.concatenar(dm, dr), todo);
            for (int j = i + 1; j < todo.length; j++) {
                int[] b = a.clone();
                b[j] ^= 1;
                dobles &= HammingSecded.diagnosticar(Bits.tramo(b, 0, m.length), Bits.tramo(b, m.length, r.length)).tipo()
                        == HammingSecded.Tipo.ERROR_DOBLE;
            }
        }
        check("corrige cada uno de los " + todo.length + " errores simples posibles", simples);
        check("detecta como doble cada par de errores posible", dobles);
    }

    private static void transparencia() {
        System.out.println("-- Relleno de bits (transparencia)");
        check("11111 -> 111110", Bits.texto(Transparencia.rellenar(bits("11111")).bits()).equals("111110"));
        check("0111111 -> 01111101", Bits.texto(Transparencia.rellenar(bits("0111111")).bits()).equals("01111101"));
        check("seis 1 seguidos se rechazan", Transparencia.quitarRelleno(bits("0111111")) == null);
        check("falta el 0 de relleno al final -> se rechaza", Transparencia.quitarRelleno(bits("011111")) == null);
        Random azar = new Random(7);
        boolean idaVuelta = true;
        boolean sinSeisUnos = true;
        for (int prueba = 0; prueba < 2000; prueba++) {
            int[] x = new int[1 + azar.nextInt(130)];
            for (int i = 0; i < x.length; i++) {
                x[i] = azar.nextInt(4) == 0 ? 0 : 1;   // muchos 1 para forzar relleno
            }
            int[] relleno = Transparencia.rellenar(x).bits();
            idaVuelta &= Arrays.equals(Transparencia.quitarRelleno(relleno), x);
            sinSeisUnos &= !Bits.texto(relleno).contains("111111");
        }
        check("quitarRelleno(rellenar(x)) = x en 2000 cuerpos aleatorios", idaVuelta);
        check("ningún cuerpo rellenado contiene seis 1 seguidos", sinSeisUnos);
        Transmision tx = new Emisor().transmitir("~~~");
        String cuerpo = Bits.texto(Bits.tramo(tx.bitsTransmitidos(), 8, tx.bitsTransmitidos().length - 8));
        check("\"~~~\" (01111110 en los datos): el delimitador no aparece en el cuerpo", !cuerpo.contains("01111110"));
        check("\"~~~\" inserta bits de relleno", tx.bitsRelleno() > 0);
    }

    private static void manchester() {
        System.out.println("-- Manchester");
        check("0 -> 10 y 1 -> 01", Bits.texto(Manchester.codificar(bits("01"))).equals("1001"));
        int[] x = bits("0111111001001000");
        check("decodificar(codificar(x)) = x", Arrays.equals(Manchester.decodificar(Manchester.codificar(x)).bits(), x));
        Manchester.Decodificacion d = Manchester.decodificar(bits("10 00 01 11"));
        check("detecta 00 y 11 como inválidos (símbolos 1 y 3)", d.simbolosInvalidos().equals(List.of(1, 3)));
    }

    private static void protocolo() {
        System.out.println("-- Protocolo y eficiencia");
        Set<Integer> tamanos = new HashSet<>();
        for (int n = 1; n <= 10; n++) {
            tamanos.add(Protocolo.bitsCuerpo(n));
        }
        check("cada n de 1 a 10 tiene un tamaño de cuerpo distinto", tamanos.size() == 10);
        boolean inversa = true;
        for (int n = 1; n <= 10; n++) {
            inversa &= Protocolo.caracteresSegunTamano(Protocolo.bitsCuerpo(n)) == n;
        }
        check("n se deduce del tamaño recibido", inversa);
        check("10 caracteres -> trama lógica de 128 bits (como la Figura 5)", Protocolo.bitsTrama(10) == 128);
        check("tamaño de cuerpo inválido -> -1", Protocolo.caracteresSegunTamano(100) == -1);
    }

    private static void canal() {
        System.out.println("-- Canal");
        int[] senal = Manchester.codificar(bits("0101"));
        Canal c = new Canal();
        c.invertirSimbolo(1);
        c.alterarNivel(2, 1);
        check("invierte un símbolo y altera un nivel", Bits.texto(c.transmitir(senal)).equals("10" + "10" + "11" + "01"));
        check("el canal no modifica la señal original", Bits.texto(senal).equals("10011001"));
        Canal a1 = new Canal();
        Canal a2 = new Canal();
        a1.agregarAleatorias(5, Canal.Tipo.INVERTIR_SIMBOLO, 99, 100);
        a2.agregarAleatorias(5, Canal.Tipo.INVERTIR_SIMBOLO, 99, 100);
        check("misma semilla -> mismos errores (reproducible)", a1.alteraciones().equals(a2.alteraciones()));
    }

    /** Barre todas las posiciones con errores simples y dobles: nunca debe aceptarse un mensaje alterado. */
    private static void barridoErrores() {
        System.out.println("-- Barrido de errores sobre el sistema integrado");
        Receptor receptor = new Receptor();
        for (String mensaje : new String[]{"A", "HOLA RED", "REDES 2026", "~~~"}) {
            Transmision tx = new Emisor().transmitir(mensaje);
            int simbolos = tx.bitsTransmitidos().length;
            int corregidas = 0;
            int entramado = 0;
            boolean simplesOk = true;
            boolean fisicoOk = true;
            for (int k = 0; k < simbolos; k++) {
                Canal canal = new Canal();
                canal.invertirSimbolo(k);
                ResultadoRecepcion r = receptor.recibir(canal.transmitir(tx.senal()));
                if (r.estado() == EstadoRecepcion.ACEPTADA_TRAS_CORRECCION && r.mensaje().equals(mensaje)) {
                    corregidas++;
                } else if (r.estado() == EstadoRecepcion.RECHAZO_ENTRAMADO) {
                    entramado++;
                } else {
                    simplesOk = false;
                }
                if (tx.campos()[k] == Campo.DELIMITADOR) {
                    simplesOk &= r.estado() == EstadoRecepcion.RECHAZO_ENTRAMADO;
                }
                Canal nivel = new Canal();
                nivel.alterarNivel(k, k % 2);
                fisicoOk &= receptor.recibir(nivel.transmitir(tx.senal())).estado() == EstadoRecepcion.RECHAZO_FISICO;
            }
            check(String.format("\"%s\": error simple en cada uno de los %d símbolos -> %d corregidos, %d rechazos "
                    + "de entramado, ninguna aceptación incorrecta", mensaje, simbolos, corregidas, entramado), simplesOk);
            check("\"" + mensaje + "\": un nivel alterado en cualquier símbolo -> rechazo físico", fisicoOk);

            int incorrectas = 0;
            int tras = 0;
            int pares = 0;
            for (int i = 0; i < simbolos; i++) {
                for (int j = i + 1; j < simbolos; j++) {
                    Canal canal = new Canal();
                    canal.invertirSimbolo(i);
                    canal.invertirSimbolo(j);
                    ResultadoRecepcion r = receptor.recibir(canal.transmitir(tx.senal()));
                    pares++;
                    if (r.estado().aceptada() && !r.mensaje().equals(mensaje)) {
                        incorrectas++;
                    }
                    if (r.estado() == EstadoRecepcion.ACEPTADA_TRAS_CORRECCION) {
                        tras++;
                    }
                }
            }
            check(String.format("\"%s\": %d pares de errores -> %d aceptaciones incorrectas, %d \"corregidos\"",
                    mensaje, pares, incorrectas, tras), incorrectas == 0);

            // 3 a 6 errores aleatorios: no se garantiza nada, solo se mide (y no debe haber excepciones)
            int[] estados = new int[EstadoRecepcion.values().length];
            int aceptacionesIncorrectas = 0;
            int corridas = 0;
            for (int cantidad = 3; cantidad <= 6; cantidad++) {
                for (long semilla = 1; semilla <= 1000; semilla++) {
                    Canal canal = new Canal();
                    canal.agregarAleatorias(cantidad, Canal.Tipo.INVERTIR_SIMBOLO, semilla, simbolos);
                    ResultadoRecepcion r = receptor.recibir(canal.transmitir(tx.senal()));
                    estados[r.estado().ordinal()]++;
                    corridas++;
                    if (r.estado().aceptada() && !r.mensaje().equals(mensaje)) {
                        aceptacionesIncorrectas++;
                    }
                }
            }
            check(String.format("\"%s\": %d corridas con 3 a 6 errores aleatorios sin excepciones -> entramado %d, "
                            + "integridad %d, aceptadas %d (incorrectas: %d)", mensaje, corridas,
                    estados[EstadoRecepcion.RECHAZO_ENTRAMADO.ordinal()],
                    estados[EstadoRecepcion.RECHAZO_INTEGRIDAD.ordinal()],
                    estados[EstadoRecepcion.ACEPTADA_SIN_ERRORES.ordinal()]
                            + estados[EstadoRecepcion.ACEPTADA_TRAS_CORRECCION.ordinal()],
                    aceptacionesIncorrectas), true);
        }
    }

    private static void escenarios() {
        System.out.println("-- Escenarios obligatorios");
        List<String> veredictos = Escenarios.ejecutar(new PrintStream(OutputStream.nullOutputStream()));
        List<Escenarios.Escenario> lista = Escenarios.obligatorios();
        for (int i = 0; i < lista.size(); i++) {
            check("Escenario " + (i + 1) + " [" + lista.get(i).nombre() + "] -> " + veredictos.get(i),
                    !veredictos.get(i).equals("NO CUMPLE"));
        }
    }
}
