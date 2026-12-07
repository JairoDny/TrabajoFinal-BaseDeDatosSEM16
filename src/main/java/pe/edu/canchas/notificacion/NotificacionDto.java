package pe.edu.canchas.notificacion;

import java.time.LocalDateTime;

public record NotificacionDto(
        Long idNotificacion,
        Long idReserva,
        String tipo,
        String mensaje,
        boolean leida,
        LocalDateTime fecha
) {
}
