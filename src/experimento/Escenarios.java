package experimento;

import canal.Canal;
import emisor.Transmision;
import enlace.Protocolo;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import modelo.Campo;
import modelo.EstadoRecepcion;
import receptor.ResultadoRecepcion;

/**
 * Escenarios obligatorios de la tabla del documento, reproducibles (posiciones fijas o semilla fija).
 * estadoEsperado = null significa: entrada invalida (si errores == null) o escenario de analisis.
 */
public final class Escenarios {

    private Escenarios() {
    }

    public record Escenario(String nombre, String mensaje, String esperado, EstadoRecepcion estadoEsperado,
                            BiConsumer<Transmision, Canal> errores) {
    }

    /** Invierte ambos niveles del simbolo que lleva el bit 'desplazamiento' del campo. */
    private static BiConsumer<Transmision, Canal> invertir(Campo campo, int... desplazamientos) {
        return (tx, canal) -> {
            for (int d : desplazamientos) {
                canal.invertirSimbolo(tx.indice(campo, d));
            }
        };
    }

    private static final BiConsumer<Transmision, Canal> SIN_ERRORES = (tx, canal) -> {
    };

    public static List<Escenario> obligatorios() {
        List<Escenario> e = new ArrayList<>();
        e.add(new Escenario("Mensaje de 1 carácter", "A",
                "Recuperar exactamente el contenido", EstadoRecepcion.ACEPTADA_SIN_ERRORES, SIN_ERRORES));
        e.add(new Escenario("Mensaje de 10 caracteres", "REDES 2026",
                "Recuperar exactamente el contenido", EstadoRecepcion.ACEPTADA_SIN_ERRORES, SIN_ERRORES));
        e.add(new Escenario("Mensaje con espacios", "HOLA RED",
                "Recuperar exactamente el contenido", EstadoRecepcion.ACEPTADA_SIN_ERRORES, SIN_ERRORES));
        e.add(new Escenario("Entrada vacía", "", "Rechazar la entrada", null, null));
        e.add(new Escenario("Entrada de más de 10 caracteres", "HOLA REDES!", "Rechazar la entrada", null, null));
        e.add(new Escenario("Carácter fuera de ASCII imprimible", "PIÑA", "Rechazar la entrada", null, null));
        e.add(new Escenario("Error simple en datos", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                invertir(Campo.DATOS, 10)));
        e.add(new Escenario("Error simple en cabecera protegida (LONGITUD)", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                invertir(Campo.LONGITUD, 4)));
        e.add(new Escenario("Error simple en Checksum", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                invertir(Campo.CHECKSUM, 3)));
        e.add(new Escenario("Error simple en CRC", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                invertir(Campo.CRC, 1)));
        e.add(new Escenario("Error simple dentro de una racha con relleno (CRC bit 5)", "HOLA RED",
                "El relleno deja de ser identificable: rechazo de entramado", EstadoRecepcion.RECHAZO_ENTRAMADO,
                invertir(Campo.CRC, 5)));
        e.add(new Escenario("Error simple en paridad Hamming (p1)", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                invertir(Campo.HAMMING, 0)));
        e.add(new Escenario("Error simple en paridad global de Hamming (pG)", "HOLA RED",
                "Corregir y superar los controles finales", EstadoRecepcion.ACEPTADA_TRAS_CORRECCION,
                (tx, canal) -> canal.invertirSimbolo(
                        tx.indice(Campo.HAMMING, Protocolo.bitsHamming(tx.trama().caracteres()) - 1))));
        e.add(new Escenario("Dos errores en la palabra protegida", "HOLA RED",
                "Detectar y rechazar sin intentar una corrección simple", EstadoRecepcion.RECHAZO_INTEGRIDAD,
                invertir(Campo.DATOS, 10, 30)));
        e.add(new Escenario("Tres errores en la palabra protegida", "HOLA RED",
                "Analizar detección, rechazo o posible aceptación incorrecta", null,
                invertir(Campo.DATOS, 3, 17, 40)));
        e.add(new Escenario("Cuatro errores en posiciones aleatorias (semilla 2026)", "HOLA RED",
                "Analizar detección, rechazo o posible aceptación incorrecta", null,
                (tx, canal) -> canal.agregarAleatorias(4, Canal.Tipo.INVERTIR_SIMBOLO, 2026,
                        tx.bitsTransmitidos().length)));
        e.add(new Escenario("Delimitador alterado", "HOLA RED",
                "Comprobar delimitación y rechazar", EstadoRecepcion.RECHAZO_ENTRAMADO,
                invertir(Campo.DELIMITADOR, 3)));
        e.add(new Escenario("Patrón del delimitador (01111110 = '~') presente en los datos", "~A~",
                "El relleno de bits evita la falsa interpretación", EstadoRecepcion.ACEPTADA_SIN_ERRORES, SIN_ERRORES));
        e.add(new Escenario("Delimitador alterado con '~' en los datos", "A~B",
                "No tomar el '~' de los datos como delimitador", EstadoRecepcion.RECHAZO_ENTRAMADO,
                invertir(Campo.DELIMITADOR, 0)));
        e.add(new Escenario("Símbolo Manchester inválido", "HOLA RED",
                "Detectar y rechazar en la capa física", EstadoRecepcion.RECHAZO_FISICO,
                (tx, canal) -> canal.alterarNivel(tx.indice(Campo.DATOS, 5), 0)));
        return e;
    }

    /** Ejecuta todos los escenarios, imprime el registro completo y una tabla final. Devuelve los veredictos. */
    public static List<String> ejecutar(PrintStream out) {
        ControladorExperimental controlador = new ControladorExperimental(out);
        List<String> tabla = new ArrayList<>();
        List<String> veredictos = new ArrayList<>();
        int numero = 0;
        for (Escenario e : obligatorios()) {
            numero++;
            out.println("##############################################################");
            out.println("ESCENARIO " + numero + ": " + e.nombre());
            out.println("Entrada: \"" + e.mensaje() + "\"   Esperado: " + e.esperado());
            out.println("##############################################################");

            String obtenido;
            String veredicto;
            String error = Protocolo.validarEntrada(e.mensaje());
            if (error != null) {
                out.println("ENTRADA RECHAZADA: " + error);
                out.println();
                obtenido = "Entrada rechazada";
                veredicto = e.errores() == null ? "CUMPLE" : "NO CUMPLE";
            } else {
                Transmision tx = controlador.emitir(e.mensaje());
                Canal canal = new Canal();
                if (e.errores() != null) {
                    e.errores().accept(tx, canal);
                }
                ResultadoRecepcion r = controlador.recibir(tx, canal);
                boolean incorrecta = r.estado().aceptada() && !r.mensaje().equals(tx.mensaje());
                obtenido = r.estado().descripcion + (incorrecta ? " (ACEPTACION INCORRECTA)" : "");
                if (e.estadoEsperado() == null) {
                    veredicto = "ANALISIS";
                } else {
                    veredicto = r.estado() == e.estadoEsperado() && !incorrecta ? "CUMPLE" : "NO CUMPLE";
                }
            }
            veredictos.add(veredicto);
            tabla.add(String.format("%2d | %-58s | %-45s | %s", numero, e.nombre(), obtenido, veredicto));
        }
        out.println("======================== RESUMEN DE ESCENARIOS ========================");
        tabla.forEach(out::println);
        return veredictos;
    }
}
