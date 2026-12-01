package receptor;

import java.util.List;
import modelo.EstadoRecepcion;

/** Decision del receptor. mensaje es null si la trama fue rechazada. */
public record ResultadoRecepcion(EstadoRecepcion estado, String mensaje, List<String> diagnostico) {
}
