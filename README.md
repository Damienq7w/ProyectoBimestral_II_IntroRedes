# Simulador de transmisión digital y control de errores

Proyecto académico de **Introducción a Redes**, carrera de Software, nivel **3B**, de la **Universidad Técnica de Ambato**.

**Docente:** Daniel Maldonado-Ruiz, Ph.D.

## Descripción

Aplicación desarrollada en Java que simula una comunicación digital punto a punto e integra funciones de las capas física y de enlace de datos.

El emisor convierte un mensaje en bits, construye una trama, incorpora tres controles de error y genera su señal Manchester. El canal puede alterar la señal y el receptor analiza lo recibido para aceptar, corregir o rechazar la trama.

La comunicación es simplex, con una trama por transmisión, y funciona localmente sin sockets ni protocolos de capas superiores.

## Funcionalidades

- Validación de mensajes de **1 a 10 caracteres ASCII imprimibles**, incluidos los espacios.
- Representación de cada carácter mediante **8 bits**.
- Construcción de tramas con delimitador, longitud, datos y controles de error.
- Transparencia mediante relleno de bits (_bit stuffing_).
- Internet Checksum de 16 bits.
- CRC de 8 bits mediante división módulo 2.
- Hamming extendido SECDED con paridad global.
- Codificación y decodificación Manchester.
- Introducción manual o aleatoria de alteraciones.
- Diagnóstico de errores físicos, de entramado y de integridad.
- Corrección de errores simples cuando corresponde.
- Cálculo de eficiencia y sobrecarga.
- Ejecución de escenarios reproducibles y generación de un registro de resultados.

Los algoritmos de control de errores están implementados en el código del proyecto, sin bibliotecas que los resuelvan íntegramente.

## Requisitos

- **JDK 17 o superior**.
- Terminal con acceso a los comandos `java` y `javac`.
- No requiere dependencias externas.

Comprobar la instalación:

```bash
java -version
javac -version
```

Ejecutar los comandos de compilación desde la carpeta raíz del proyecto, donde se encuentra `src`.

## Compilación

### Windows — PowerShell

```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
```

### Linux, macOS o Git Bash

```bash
javac -encoding UTF-8 -d out src/*/*.java
```

## Ejecución

Iniciar el simulador:

```bash
java -cp out app.Main
```

Ejecutar las pruebas automáticas:

```bash
java -cp out pruebas.PruebasSimulador
```

Si la consola de Windows presenta problemas con las tildes, ejecutar primero:

```powershell
chcp 65001
```

## Uso del simulador

El menú principal permite:

```text
1. Transmitir un mensaje (errores manuales o aleatorios)
2. Ejecutar los escenarios obligatorios
3. Guardar el registro de escenarios en registro_pruebas.txt
0. Salir
```

### Transmitir un mensaje

Seleccionar la opción `1` e ingresar una frase válida.

Ejemplo:

```text
HOLA RED
```

El programa muestra:

- Mensaje y representación binaria de cada carácter.
- Campos de la trama.
- Mapa de bits transmitidos y su correspondencia con los campos.
- Tamaños, eficiencia y sobrecarga.
- Señal Manchester transmitida.

Después permite configurar las alteraciones del canal.

### Comandos del canal

Los índices de símbolo comienzan en **0**. Cada símbolo Manchester corresponde a un bit transmitido y contiene dos niveles de señal.

| Comando                         | Acción                                                         |
| ------------------------------- | -------------------------------------------------------------- |
| `I <símbolo>`                   | Invierte ambos niveles del símbolo: `01 ↔ 10`.                 |
| `N <símbolo> <0\|1>`            | Invierte únicamente la primera mitad (`0`) o la segunda (`1`). |
| `A <cantidad> <I\|N> <semilla>` | Genera alteraciones en posiciones aleatorias reproducibles.    |
| Enter en una línea vacía        | Ejecuta la transmisión con las alteraciones registradas.       |

Se pueden introducir varios comandos antes de transmitir. Las alteraciones se aplican en el orden registrado; repetir una inversión puede cancelar su efecto.

**Sin errores:** presionar Enter sin introducir comandos.

**Error simple:** para el mensaje `HOLA RED`, introducir:

```text
I 26
```

Luego presionar Enter en una línea vacía. Esta alteración afecta al bit 10 del campo de datos y permite observar la corrección mediante Hamming.

**Error físico:** en una transmisión nueva, introducir:

```text
N 26 0
```

Al modificar una sola mitad aparece un símbolo Manchester inválido.

**Errores aleatorios:**

```text
A 2 I 2026
```

La misma semilla, cantidad, tipo de alteración y longitud de señal permiten reproducir las posiciones seleccionadas.

Para otros mensajes, consultar el mapa de bits antes de elegir un índice.

### Guardar resultados

La opción `3` genera o actualiza:

```text
registro_pruebas.txt
```

El archivo se guarda en la carpeta desde la que se ejecutó el programa e incluye el desarrollo de los escenarios y su resumen final.

## Estructura del proyecto

| Ubicación                                    | Responsabilidad                                           |
| -------------------------------------------- | --------------------------------------------------------- |
| `src/app/`                                   | Menú e interacción por consola.                           |
| `src/emisor/`                                | Construcción de la transmisión.                           |
| `src/canal/`                                 | Alteración de los niveles de señal.                       |
| `src/receptor/`                              | Decodificación, diagnóstico, corrección y decisión final. |
| `src/enlace/`                                | Protocolo, trama, transparencia y controles de error.     |
| `src/fisica/`                                | Codificación y decodificación Manchester.                 |
| `src/modelo/`                                | Operaciones con bits, campos y estados.                   |
| `src/experimento/`                           | Coordinación, visualización y escenarios reproducibles.   |
| `src/pruebas/`                               | Pruebas automáticas.                                      |
| [ESPECIFICACION.md](ESPECIFICACION.md)       | Definición y justificación del protocolo.                 |
| [registro_pruebas.txt](registro_pruebas.txt) | Registro de ejecución de escenarios.                      |

## Protocolo de enlace

La trama lógica contiene:

| Campo                 |                   Tamaño |
| --------------------- | -----------------------: |
| Delimitador de inicio |                   8 bits |
| Longitud del mensaje  |                   8 bits |
| Datos                 | 8 × número de caracteres |
| Internet Checksum     |                  16 bits |
| CRC                   |                   8 bits |
| Redundancia Hamming   |             `r + 1` bits |

El delimitador es `01111110`. El campo de longitud indica la cantidad de caracteres.

Para Hamming, `r` es el menor entero que cumple:

```text
2^r >= m + r + 1
```

Donde `m` es la cantidad de bits protegidos. El bit adicional corresponde a la paridad global.

### Protección acumulativa

| Control           | Campos protegidos                |
| ----------------- | -------------------------------- |
| Checksum          | Longitud y datos.                |
| CRC               | Longitud, datos y Checksum.      |
| Hamming extendido | Longitud, datos, Checksum y CRC. |

El delimitador queda fuera de los controles.

### Algoritmos

- **Internet Checksum:** suma en complemento a uno, acarreo circular y complemento final. El relleno necesario para calcularlo no se transmite.
- **CRC:** generador `100000111`, correspondiente a `x⁸ + x² + x + 1`. Utiliza división módulo 2 mediante XOR.
- **Hamming extendido:** posiciones lógicas de paridad en potencias de dos y paridad global. La redundancia viaja en la cola y el receptor reconstruye la palabra lógica.

### Transparencia

Después de cinco bits `1` consecutivos en el cuerpo, el emisor inserta un `0`. El receptor retira ese relleno.

Esto evita confundir el delimitador con patrones presentes en los datos o en los controles.

Los bits de relleno transmitidos se incluyen en los cálculos de eficiencia.

## Codificación Manchester

La convención utilizada es:

| Bit | Niveles transmitidos |
| --- | -------------------- |
| `0` | Alto–bajo: `10`      |
| `1` | Bajo–alto: `01`      |

Toda la trama se codifica, incluido el delimitador.

Los símbolos `00` y `11` son inválidos y producen rechazo por error físico.

## Recepción y corrección

El receptor:

1. Comprueba y decodifica Manchester.
2. Localiza el delimitador.
3. Retira el relleno de bits.
4. Identifica la estructura por el tamaño recibido.
5. Ejecuta las verificaciones iniciales.
6. Diagnostica el síndrome y la paridad global de Hamming.
7. Corrige un error simple aparente cuando procede.
8. Repite los controles después de la corrección.
9. Valida la longitud declarada y los caracteres.
10. Emite el estado final.

La estructura se determina inicialmente sin confiar en el campo de longitud, porque ese campo podría estar alterado.

**El receptor no consulta el mensaje original ni las posiciones modificadas por el canal.** La comparación con el original corresponde exclusivamente al controlador experimental, después de la decisión del receptor.

### Estados finales

- Aceptación sin errores detectados.
- Aceptación tras corrección.
- Rechazo por error físico.
- Rechazo por error de entramado.
- Rechazo por error de integridad.

## Escenarios y pruebas

El proyecto incluye **20 escenarios reproducibles** que abarcan:

- Mensajes de 1 y 10 caracteres y mensajes con espacios.
- Entradas inválidas.
- Errores simples en datos, cabecera protegida y controles.
- Errores en paridades Hamming, incluida la paridad global.
- Errores dobles y múltiples.
- Alteraciones del delimitador.
- Patrones del delimitador dentro de los datos.
- Símbolos Manchester inválidos.
- Alteraciones que afectan al relleno de bits.

La batería automática incluye **77 comprobaciones**, con valores de referencia, barridos de errores simples y dobles y experimentos aleatorios reproducibles.

Los escenarios de errores múltiples se registran como análisis: no se supone detección o corrección garantizada.

## Eficiencia

El programa muestra los bits útiles, cabecera, controles, redundancia, relleno transmitido, longitud total e intervalos Manchester.

```text
Eficiencia (%) = 100 × bits útiles / bits transmitidos de la trama

Sobrecarga (%) = 100 × (bits transmitidos de la trama − bits útiles)
                 / bits transmitidos de la trama

Intervalos Manchester = 2 × bits transmitidos de la trama
```

El relleno utilizado únicamente para calcular el Checksum no se cuenta como información transmitida.

## Limitaciones

- Checksum y CRC detectan errores; no los corrigen.
- Hamming extendido permite corregir un error simple y detectar errores dobles dentro de la palabra protegida.
- Algunos errores afectan a la delimitación o al relleno y provocan rechazo por entramado antes de aplicar Hamming.
- Para tres o más errores no se garantiza detección ni corrección; se analiza el comportamiento observado.
- La ausencia de errores detectados no constituye una garantía absoluta frente a cualquier patrón de alteración.

Las decisiones del protocolo y sus limitaciones se detallan en [ESPECIFICACION.md](ESPECIFICACION.md).
