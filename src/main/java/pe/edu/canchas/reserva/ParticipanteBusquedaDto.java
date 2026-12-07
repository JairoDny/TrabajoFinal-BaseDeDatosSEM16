package pe.edu.canchas.reserva;

import java.time.LocalDate;

public record ParticipanteBusquedaDto(
        Long idUsuario,
        String nombreCompleto,
        String email,
        String rol,
        LocalDate ultimaVez
) {
}
