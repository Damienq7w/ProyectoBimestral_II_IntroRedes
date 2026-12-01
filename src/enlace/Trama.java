package enlace;

import modelo.Bits;

/**
 * Trama logica (sin relleno): LONGITUD | DATOS | CHECKSUM | CRC | HAMMING.
 * El delimitador no se guarda aqui porque es fijo (Protocolo.DELIMITADOR).
 */
public final class Trama {

    private final int[] longitud;
    private final int[] datos;
    private final int[] checksum;
    private final int[] crc;
    private final int[] hamming;

    private Trama(int[] longitud, int[] datos, int[] checksum, int[] crc, int[] hamming) {
        this.longitud = longitud;
        this.datos = datos;
        this.checksum = checksum;
        this.crc = crc;
        this.hamming = hamming;
    }

    /** Encapsulacion (emisor). Los controles se calculan en orden: Checksum, CRC, Hamming. */
    public static Trama encapsular(String mensaje) {
        int n = mensaje.length();
        int[] longitud = Bits.deEntero(n, Protocolo.BITS_LONGITUD);
        int[] datos = new int[Protocolo.BITS_CARACTER * n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(Bits.deEntero(mensaje.charAt(i), 8), 0, datos, 8 * i, 8);
        }
        int[] bytes = Bits.aBytes(Bits.concatenar(longitud, datos));
        int[] checksum = Bits.deEntero(InternetChecksum.calcular(bytes), Protocolo.BITS_CHECKSUM);
        int[] crc = Crc8.calcular(Bits.concatenar(longitud, datos, checksum));
        int[] hamming = HammingSecded.calcular(Bits.concatenar(longitud, datos, checksum, crc));
        return new Trama(longitud, datos, checksum, crc, hamming);
    }

    /** Desencapsulacion (receptor): separa el cuerpo segun los tamanos fijados para n caracteres. */
    public static Trama desdeCuerpo(int[] cuerpo, int n) {
        int i = 0;
        int[] longitud = Bits.tramo(cuerpo, i, Protocolo.BITS_LONGITUD);
        i += Protocolo.BITS_LONGITUD;
        int[] datos = Bits.tramo(cuerpo, i, Protocolo.BITS_CARACTER * n);
        i += Protocolo.BITS_CARACTER * n;
        int[] checksum = Bits.tramo(cuerpo, i, Protocolo.BITS_CHECKSUM);
        i += Protocolo.BITS_CHECKSUM;
        int[] crc = Bits.tramo(cuerpo, i, Protocolo.BITS_CRC);
        i += Protocolo.BITS_CRC;
        int[] hamming = Bits.tramo(cuerpo, i, cuerpo.length - i);
        return new Trama(longitud, datos, checksum, crc, hamming);
    }

    /** Lo que protege Hamming: LONGITUD + DATOS + CHECKSUM + CRC. */
    public int[] protegidoHamming() {
        return Bits.concatenar(longitud, datos, checksum, crc);
    }

    /** Todo lo que va despues del delimitador, antes del relleno. */
    public int[] cuerpo() {
        return Bits.concatenar(protegidoHamming(), hamming);
    }

    public boolean checksumValido() {
        int[] bytes = Bits.aBytes(Bits.concatenar(longitud, datos));
        return InternetChecksum.verificar(bytes, Bits.aEntero(checksum));
    }

    public boolean crcValido() {
        return Crc8.verificar(Bits.concatenar(longitud, datos, checksum, crc));
    }

    public HammingSecded.Diagnostico diagnosticoHamming() {
        return HammingSecded.diagnosticar(protegidoHamming(), hamming);
    }

    public int caracteres() {
        return datos.length / Protocolo.BITS_CARACTER;
    }

    public int longitudDeclarada() {
        return Bits.aEntero(longitud);
    }

    public String mensaje() {
        StringBuilder sb = new StringBuilder();
        for (int b : Bits.aBytes(datos)) {
            sb.append((char) b);
        }
        return sb.toString();
    }

    public int[] longitud() {
        return longitud.clone();
    }

    public int[] datos() {
        return datos.clone();
    }

    public int[] checksum() {
        return checksum.clone();
    }

    public int[] crc() {
        return crc.clone();
    }

    public int[] hamming() {
        return hamming.clone();
    }
}
