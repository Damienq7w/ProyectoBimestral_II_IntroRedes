package receptor;

import enlace.HammingSecded;
import enlace.Protocolo;
import enlace.Trama;
import enlace.Transparencia;
import fisica.Manchester;
import java.util.ArrayList;
import java.util.List;
import modelo.Bits;
import modelo.Campo;
import modelo.EstadoRecepcion;

/**
 * Receptor. Decide SOLO con la senal recibida y las reglas del protocolo:
 * no conoce el mensaje original ni las posiciones que altero el canal.
 *
 * Orden: simbolos Manchester -> bits -> delimitador -> quitar relleno -> n segun el tamano recibido
 * -> controles iniciales -> Hamming (corregir si procede) -> controles finales
 * -> validar LONGITUD declarada y caracteres -> estado final.
 */
public final class Receptor {

    public ResultadoRecepcion recibir(int[] senal) {
        List<String> log = new ArrayList<>();
        log.add("Señal recibida (" + senal.length + " intervalos, " + senal.length / 2 + " símbolos):");
        Manchester.filas(senal, 16).forEach(f -> log.add("  " + f));

        // 1. Capa fisica
        Manchester.Decodificacion decodificacion = Manchester.decodificar(senal);
        if (!decodificacion.valida()) {
            log.add("[FISICA] Símbolos inválidos (00 u 11) en: " + decodificacion.simbolosInvalidos());
            return rechazo(EstadoRecepcion.RECHAZO_FISICO, log);
        }
        int[] bits = decodificacion.bits();
        log.add("[FISICA] Todos los símbolos son válidos. Bits reconstruidos (" + bits.length + "):");
        Bits.filas(bits, 32).forEach(f -> log.add("  " + f));

        // 2. Entramado
        int inicio = buscar(bits, Protocolo.DELIMITADOR);
        if (inicio < 0) {
            log.add("[ENLACE] No se encontró el delimitador " + Bits.texto(Protocolo.DELIMITADOR));
            return rechazo(EstadoRecepcion.RECHAZO_ENTRAMADO, log);
        }
        log.add("[ENLACE] Delimitador " + Bits.texto(Protocolo.DELIMITADOR) + " localizado en el bit " + inicio);

        int desde = inicio + Protocolo.BITS_DELIMITADOR;
        int[] conRelleno = Bits.tramo(bits, desde, bits.length - desde);
        int[] cuerpo = Transparencia.quitarRelleno(conRelleno);
        if (cuerpo == null) {
            log.add("[ENLACE] Relleno de bits inválido: aparecen seis 1 seguidos o falta el 0 de relleno");
            return rechazo(EstadoRecepcion.RECHAZO_ENTRAMADO, log);
        }
        log.add("[ENLACE] Se retiraron " + (conRelleno.length - cuerpo.length) + " bits de relleno; cuerpo = "
                + cuerpo.length + " bits");

        int n = Protocolo.caracteresSegunTamano(cuerpo.length);
        if (n < 0) {
            log.add("[ENLACE] Un cuerpo de " + cuerpo.length + " bits no corresponde a ninguna trama de 1 a "
                    + Protocolo.MAX_CARACTERES + " caracteres");
            return rechazo(EstadoRecepcion.RECHAZO_ENTRAMADO, log);
        }
        log.add("[ENLACE] Por el tamaño recibido la trama trae " + n + " caracteres (aún sin leer el campo LONGITUD)");
        Trama trama = Trama.desdeCuerpo(cuerpo, n);
        mostrarCampos(trama, log);

        // 3. Controles iniciales
        boolean checksum = trama.checksumValido();
        boolean crc = trama.crcValido();
        HammingSecded.Diagnostico hamming = trama.diagnosticoHamming();
        log.add("[CONTROL INICIAL] " + resumen(checksum, crc, hamming));
        int r = trama.hamming().length - 1;
        log.add("  Palabra lógica de Hamming reconstruida (" + (trama.protegidoHamming().length + r)
                + " posiciones, paridades en 1, 2, 4, ..., " + (1 << (r - 1)) + "; posición lógica = índice + 1):");
        int[] palabra = HammingSecded.palabraLogica(trama.protegidoHamming(), trama.hamming());
        Bits.filas(Bits.tramo(palabra, 1, palabra.length - 1), 32).forEach(f -> log.add("  " + f));

        boolean corregida = false;
        switch (hamming.tipo()) {
            case ERROR_DOBLE -> {
                log.add("[HAMMING] Síndrome " + hamming.sindrome() + " con paridad global correcta: error doble. "
                        + "No se intenta corregir.");
                return rechazo(EstadoRecepcion.RECHAZO_INTEGRIDAD, log);
            }
            case FUERA_DE_RANGO -> {
                log.add("[HAMMING] El síndrome " + hamming.sindrome() + " apunta fuera de la palabra: error múltiple.");
                return rechazo(EstadoRecepcion.RECHAZO_INTEGRIDAD, log);
            }
            case ERROR_SIMPLE -> {
                int[] protegido = trama.protegidoHamming();
                int[] redundancia = trama.hamming();
                int indice = HammingSecded.corregir(protegido, redundancia, hamming.posicion());
                log.add("[CORRECCION] Error simple en la posición lógica " + hamming.posicion() + " -> se invierte "
                        + describirCorreccion(hamming.posicion(), indice, n));
                trama = Trama.desdeCuerpo(Bits.concatenar(protegido, redundancia), n);
                corregida = true;

                checksum = trama.checksumValido();
                crc = trama.crcValido();
                hamming = trama.diagnosticoHamming();
                log.add("[CONTROL FINAL] " + resumen(checksum, crc, hamming));
                if (hamming.tipo() != HammingSecded.Tipo.SIN_ERROR) {
                    return rechazo(EstadoRecepcion.RECHAZO_INTEGRIDAD, log);
                }
            }
            case SIN_ERROR -> log.add("[HAMMING] Síndrome 0 y paridad global correcta: no se detecta error");
        }
        if (!checksum || !crc) {
            log.add("[INTEGRIDAD] Controles finales fallidos: la trama no es confiable");
            return rechazo(EstadoRecepcion.RECHAZO_INTEGRIDAD, log);
        }

        // 4. Validacion de campos
        int declarada = trama.longitudDeclarada();
        if (declarada != n) {
            log.add("[ENLACE] LONGITUD declara " + declarada + " caracteres pero la trama trae " + n);
            return rechazo(EstadoRecepcion.RECHAZO_ENTRAMADO, log);
        }
        log.add("[ENLACE] LONGITUD declarada = " + declarada + ": coincide con el tamaño recibido");
        String mensaje = trama.mensaje();
        for (char c : mensaje.toCharArray()) {
            if (!Protocolo.caracterValido(c)) {
                log.add("[ENLACE] Los datos contienen un carácter no imprimible (código " + (int) c + ")");
                return rechazo(EstadoRecepcion.RECHAZO_ENTRAMADO, log);
            }
        }
        log.add("Mensaje recuperado: \"" + mensaje + "\"");
        EstadoRecepcion estado = corregida ? EstadoRecepcion.ACEPTADA_TRAS_CORRECCION : EstadoRecepcion.ACEPTADA_SIN_ERRORES;
        return new ResultadoRecepcion(estado, mensaje, log);
    }

    private static ResultadoRecepcion rechazo(EstadoRecepcion estado, List<String> log) {
        return new ResultadoRecepcion(estado, null, log);
    }

    private static int buscar(int[] bits, int[] patron) {
        for (int i = 0; i + patron.length <= bits.length; i++) {
            boolean coincide = true;
            for (int j = 0; j < patron.length && coincide; j++) {
                coincide = bits[i + j] == patron[j];
            }
            if (coincide) {
                return i;
            }
        }
        return -1;
    }

    private static String resumen(boolean checksum, boolean crc, HammingSecded.Diagnostico h) {
        return "Checksum: " + (checksum ? "OK" : "FALLA")
                + " | CRC: " + (crc ? "OK" : "FALLA")
                + " | Hamming: síndrome " + h.sindrome()
                + ", paridad global " + (h.paridadGlobalOk() ? "OK" : "FALLA")
                + " -> " + h.tipo();
    }

    private static String describirCorreccion(int posicion, int indice, int n) {
        if (posicion == 0) {
            return "el bit de paridad global pG del campo HAMMING";
        }
        if (indice < 0) {
            return "la paridad p" + posicion + " del campo HAMMING";
        }
        Campo campo = Protocolo.campoDelCuerpo(indice, n);
        return "el bit " + (indice - Protocolo.inicioCampo(campo, n)) + " del campo " + campo;
    }

    private static void mostrarCampos(Trama t, List<String> log) {
        log.add("  LONGITUD  " + Bits.texto(t.longitud()) + " (= " + t.longitudDeclarada() + ")");
        log.add("  DATOS     " + Bits.texto(t.datos(), 8));
        log.add("  CHECKSUM  " + Bits.texto(t.checksum(), 8));
        log.add("  CRC       " + Bits.texto(t.crc()));
        log.add("  HAMMING   " + Bits.texto(t.hamming()));
    }
}
