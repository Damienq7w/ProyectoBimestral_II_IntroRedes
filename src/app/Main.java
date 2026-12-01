package app;

import canal.Canal;
import emisor.Transmision;
import enlace.Protocolo;
import experimento.ControladorExperimental;
import experimento.Escenarios;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Simulador de transmision digital y control de errores en un enlace de datos.
 * Interfaz de consola: comunicacion simplex, una trama por ejecucion.
 */
public class Main {

    private static final String REGISTRO = "registro_pruebas.txt";

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        ControladorExperimental controlador = new ControladorExperimental(System.out);
        while (true) {
            System.out.println();
            System.out.println("=== SIMULADOR DE TRANSMISION DIGITAL Y CONTROL DE ERRORES ===");
            System.out.println("1. Transmitir un mensaje (errores manuales o aleatorios)");
            System.out.println("2. Ejecutar los escenarios obligatorios");
            System.out.println("3. Guardar el registro de escenarios en " + REGISTRO);
            System.out.println("0. Salir");
            String opcion = leer(in, "Opción: ");
            if (opcion == null) {
                return;
            }
            switch (opcion.trim()) {
                case "1" -> transmitir(in, controlador);
                case "2" -> Escenarios.ejecutar(System.out);
                case "3" -> guardarRegistro();
                case "0" -> {
                    return;
                }
                default -> System.out.println("Opción no válida.");
            }
        }
    }

    private static String leer(Scanner in, String mensaje) {
        System.out.print(mensaje);
        // PowerShell puede anteponer un BOM al enviar texto por tuberia; no forma parte de lo escrito
        return in.hasNextLine() ? in.nextLine().replace("﻿", "") : null;
    }

    private static void transmitir(Scanner in, ControladorExperimental controlador) {
        // sin trim(): los espacios forman parte del mensaje
        String mensaje = leer(in, "Mensaje (1 a 10 caracteres ASCII imprimibles): ");
        if (mensaje == null) {
            return;
        }
        String error = Protocolo.validarEntrada(mensaje);
        if (error != null) {
            System.out.println("ENTRADA RECHAZADA: " + error);
            return;
        }
        Transmision tx = controlador.emitir(mensaje);
        int simbolos = tx.bitsTransmitidos().length;

        Canal canal = new Canal();
        System.out.println("=== Errores del canal (símbolos 0 a " + (simbolos - 1) + ", ver el mapa de bits) ===");
        System.out.println("  I <símbolo>                     invertir ambos niveles (01 <-> 10)");
        System.out.println("  N <símbolo> <0|1>               alterar solo la primera (0) o segunda (1) mitad");
        System.out.println("  A <cantidad> <I|N> <semilla>    errores en posiciones aleatorias");
        System.out.println("  Enter vacío                     transmitir");
        while (true) {
            String linea = leer(in, "canal> ");
            if (linea == null || linea.isBlank()) {
                break;
            }
            String[] p = linea.trim().toUpperCase().split("\\s+");
            int antes = canal.alteraciones().size();
            try {
                switch (p[0]) {
                    case "I" -> canal.invertirSimbolo(simbolo(p[1], simbolos));
                    case "N" -> canal.alterarNivel(simbolo(p[1], simbolos), Integer.parseInt(p[2]));
                    case "A" -> canal.agregarAleatorias(Integer.parseInt(p[1]),
                            p[2].equals("N") ? Canal.Tipo.ALTERAR_NIVEL : Canal.Tipo.INVERTIR_SIMBOLO,
                            Long.parseLong(p[3]), simbolos);
                    default -> {
                        System.out.println("Comando no reconocido.");
                        continue;
                    }
                }
                for (Canal.Alteracion a : canal.alteraciones().subList(antes, canal.alteraciones().size())) {
                    System.out.println("  registrado: " + a + " (" + tx.describir(a.simbolo()) + ")");
                }
            } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
                System.out.println("Comando incompleto o con números inválidos.");
            } catch (IllegalArgumentException e) {
                System.out.println("Comando inválido: " + e.getMessage());
            }
        }
        controlador.recibir(tx, canal);
    }

    private static int simbolo(String texto, int simbolos) {
        int s = Integer.parseInt(texto);
        if (s < 0 || s >= simbolos) {
            throw new IllegalArgumentException("el símbolo debe estar entre 0 y " + (simbolos - 1));
        }
        return s;
    }

    private static void guardarRegistro() {
        try (PrintStream archivo = new PrintStream(REGISTRO, StandardCharsets.UTF_8)) {
            Escenarios.ejecutar(archivo);
            System.out.println("Registro guardado en " + new java.io.File(REGISTRO).getAbsolutePath());
        } catch (IOException e) {
            System.out.println("No se pudo escribir el registro: " + e.getMessage());
        }
    }
}
