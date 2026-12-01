package modelo;

/** Campos de la trama. La letra se usa en el mapa de bits transmitidos que se muestra en consola. */
public enum Campo {
    DELIMITADOR('D'),
    LONGITUD('L'),
    DATOS('M'),
    CHECKSUM('C'),
    CRC('R'),
    HAMMING('H'),
    RELLENO('s');

    public final char letra;

    Campo(char letra) {
        this.letra = letra;
    }
}
