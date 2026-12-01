# Especificación del protocolo

Simulador de transmisión digital y control de errores en un enlace de datos (Introducción a Redes, 3B, UTA).

Cada punto indica si es **requisito del docente** (documento "Proyecto IIB") o **decisión del grupo**.

## 1. Estructura de la trama

```
| DELIMITADOR | LONGITUD |   DATOS   | CHECKSUM | CRC  | HAMMING |
|   8 bits    |  8 bits  | 8n bits   | 16 bits  | 8 b  |  r + 1  |
 \______ cabecera ______/             \________ cola _________/
```

| Campo | Tamaño | Contenido | Origen |
|---|---|---|---|
| Delimitador | 8 | `01111110` | Requisito: delimitador obligatorio. Valor: decisión |
| Longitud | 8 | n = número de caracteres (1..10) | Requisito: longitud obligatoria. Tamaño: decisión |
| Datos | 8n | ASCII imprimible, 8 bits por carácter | Requisito |
| Checksum | 16 | Internet Checksum | Requisito |
| CRC | 8 | CRC-8, polinomio x⁸+x²+x+1 | Requisito: CRC. Polinomio: decisión |
| Hamming | r+1 | p1, p2, p4, …, p(2^(r-1)), pG | Requisito: SECDED en la cola. Orden: decisión |

- No se agregaron otros campos de cabecera (decisión): la comunicación es de una sola trama, así que
  número de secuencia, direcciones o tipo no aportan nada y bajarían la eficiencia.
- Orden de bits: el más significativo primero en todos los campos (decisión).

Tamaños resultantes:

| n | Protegidos por Hamming (m) | Hamming (r+1) | Trama lógica | Eficiencia sin relleno |
|---|---|---|---|---|
| 1 | 40 | 7 | 55 | 14,55 % |
| 8 | 96 | 8 | 112 | 57,14 % |
| 10 | 112 | 8 | 128 | 62,50 % (igual que la Figura 5) |

## 2. Alcance acumulativo de los controles (requisito)

1. **Checksum** protege LONGITUD + DATOS (la cabecera sin el delimitador).
2. **CRC** protege LONGITUD + DATOS + CHECKSUM.
3. **Hamming** protege LONGITUD + DATOS + CHECKSUM + CRC.

El emisor los calcula en ese orden. El delimitador no está protegido por ningún control:
si se altera, la trama se rechaza por entramado.

## 3. Internet Checksum (requisito)

Palabras de 16 bits formadas por pares de bytes de LONGITUD + DATOS, sumadas en complemento a uno
con acarreo circular; el resultado se complementa.

**Relleno de cálculo:** LONGITUD + DATOS ocupa n+1 bytes. Si n es par, la cantidad es impar y se agrega
un byte `00000000` **solo para calcular**. Ese byte no se transmite y no cuenta en la eficiencia.

Verificación: suma(datos) + checksum recibido = `0xFFFF`.

## 4. CRC (requisito; polinomio = decisión)

- Polinomio generador G(x) = x⁸ + x² + x + 1 → `100000111` (grado 8 → 8 bits de CRC).
- Es el CRC-8 de la cabecera ATM (HEC).
- Emisor: se agregan 8 ceros, se divide módulo 2 (XOR) y el residuo es el CRC.
- Receptor: se divide (protegido + CRC); residuo `00000000` = sin error detectado.

Justificación del polinomio:
- Grado 8: detecta toda ráfaga de longitud ≤ 8.
- G(1) = 0, es decir, G(x) tiene el factor (x+1): detecta todo error con número impar de bits.
- Comprobado por búsqueda exhaustiva sobre la trama máxima (112 bits): detecta todos los errores de
  1, 2 y 3 bits (`PruebasSimulador`).
- Valor de referencia verificado: CRC-8 de "123456789" = `0xF4`.

## 5. Hamming extendido SECDED (requisito; organización = decisión)

- m = bits protegidos; r = menor entero con 2^r ≥ m + r + 1; redundancia = r + 1 (con la paridad global).
- **Palabra lógica**: posiciones 1..m+r. Las potencias de 2 (1, 2, 4, …) son paridades; las demás
  llevan los m bits protegidos en orden. La paridad p(2^k) hace par a las posiciones que tienen el bit k encendido.
- **Paridad global pG**: paridad par de toda la palabra lógica.
- **En la trama la redundancia no se intercala**: viaja en la cola como p1, p2, p4, …, pG. El receptor
  vuelve a armar la palabra lógica con los campos recibidos.

Diagnóstico en el receptor:

| Síndrome | Paridad global | Interpretación | Acción |
|---|---|---|---|
| 0 | correcta | sin error detectado | ninguna |
| ≠ 0 | incorrecta | error simple en la posición = síndrome | corregir y volver a verificar |
| 0 | incorrecta | error simple en el propio pG | corregir pG |
| ≠ 0 | correcta | error doble | rechazar sin corregir |
| fuera de la palabra | incorrecta | error múltiple | rechazar |

## 6. Delimitación y transparencia (decisión)

- Delimitador `01111110`. El carácter `~` (126) es ASCII imprimible y vale exactamente `01111110`,
  y el Checksum, el CRC y Hamming pueden formar ese patrón. Por eso hace falta transparencia.
- **Relleno de bits (bit stuffing, como HDLC)** sobre todo lo que sigue al delimitador:
  - Emisor: después de cinco `1` seguidos inserta un `0` (también al final del cuerpo).
  - Receptor: después de cinco `1` seguidos el siguiente bit debe ser `0` y se descarta;
    si es `1`, o si el cuerpo termina tras cinco `1`, la trama se rechaza por entramado.
- Resultado: el cuerpo nunca contiene seis `1` seguidos, así que `01111110` solo puede ser el delimitador.
- Los bits de relleno **sí se transmiten** y cuentan en la eficiencia (ej.: "HOLA RED" = 113 bits, 56,64 %).
- Límite conocido: un error que cae dentro de una racha de cinco `1` cambia el relleno y la longitud;
  la trama ya no es identificable y se rechaza por entramado aunque Hamming pudiera corregirla.
  El documento lo admite ("si el entramado permanece identificable"). Medido con un error simple
  (inversión) en cada símbolo transmitido (`PruebasSimulador`):

  | Mensaje | Símbolos | Corregidos | Rechazo: delimitador | Rechazo: relleno alterado |
  |---|---|---|---|---|
  | "REDES 2026" | 128 | 116 | 8 | 4 de 120 (3 %) |
  | "HOLA RED" | 113 | 96 | 8 | 9 de 105 (9 %) |
  | "A" | 57 | 34 | 8 | 15 de 49 (31 %) |
  | "~~~" | 75 | 36 | 8 | 31 de 67 (46 %) |

  Cuantos más `1` seguidos tenga la trama (mensajes cortos, `~`), más relleno lleva y más errores
  simples terminan en rechazo por entramado en vez de corrección. Es el costo de la transparencia.

- Con 3 a 6 errores aleatorios (1000 semillas por cantidad, 16 000 corridas en total) no hubo ninguna
  aceptación incorrecta: todas terminaron en rechazo por entramado o por integridad. No está garantizado;
  es lo observado.

## 7. Cómo identifica el receptor los campos sin confiar en LONGITUD (decisión)

1. Busca el delimitador y quita el relleno de lo que sigue.
2. El tamaño del cuerpo resultante determina n, porque cada n de 1 a 10 da un tamaño distinto:
   47, 55, 63, 72, 80, 88, 96, 104, 112 y 120 bits. Cualquier otro tamaño → rechazo por entramado.
3. Con n separa los campos, ejecuta los controles y, solo al final, comprueba que LONGITUD declare ese mismo n.

## 8. Manchester (requisito; convención propuesta en el documento)

- `0` = alto-bajo = `10`; `1` = bajo-alto = `01`. Toda la trama, delimitador incluido.
- Símbolos `00` u `11` = inválidos → rechazo por error físico.
- Intervalos de señal = 2 × bits transmitidos.

## 9. Secuencia de recepción y estados finales (requisito)

Decodificar Manchester → localizar delimitador → quitar relleno → n según tamaño → controles iniciales
→ diagnóstico Hamming → corregir si procede → controles finales → validar LONGITUD y caracteres.

| Estado | Cuándo |
|---|---|
| Aceptación sin errores detectados | todos los controles pasan sin corregir |
| Aceptación tras corrección | Hamming corrigió un error simple y los controles finales pasan |
| Rechazo por error físico | algún símbolo `00` u `11` |
| Rechazo por error de entramado | sin delimitador, relleno inválido, tamaño imposible, LONGITUD distinta de n o carácter no imprimible |
| Rechazo por error de integridad | error doble o múltiple, o Checksum/CRC fallan después de la corrección |

## 10. Independencia de los módulos (requisito)

| Paquete | Responsabilidad | Puede usar |
|---|---|---|
| `modelo` | bits, campos y estados | — |
| `fisica` | Manchester | — |
| `enlace` | trama, Checksum, CRC, Hamming, relleno | `modelo` |
| `canal` | altera niveles de señal | — (solo recibe `int[]` de niveles) |
| `emisor` | mensaje → trama → relleno → señal | `enlace`, `fisica`, `modelo` |
| `receptor` | señal → decisión | `enlace`, `fisica`, `modelo` (nunca `emisor`, `canal` ni `experimento`) |
| `experimento` | conecta los tres, muestra todo y compara con el original **después** de que el receptor decide | todos |
| `app` | menú de consola | `experimento`, `canal`, `emisor`, `enlace` (validar la entrada) |
| `pruebas` | pruebas automáticas sin JUnit | todos |

## 11. Compilar y ejecutar

PowerShell:
```
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
```
Bash / Git Bash:
```
javac -encoding UTF-8 -d out src/*/*.java
```
Ejecutar (cualquier consola):
```
java -cp out app.Main
java -cp out pruebas.PruebasSimulador
```

En `app.Main`, la opción 3 genera `registro_pruebas.txt` con los 20 escenarios.
Si la consola de Windows muestra mal las tildes: `chcp 65001` antes de ejecutar,
o `java -Dstdout.encoding=UTF-8 -cp out app.Main`.
