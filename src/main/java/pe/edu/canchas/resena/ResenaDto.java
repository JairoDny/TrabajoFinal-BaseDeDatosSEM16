package pe.edu.canchas.resena;

import java.time.LocalDateTime;

public record ResenaDto(
        Long idResena,
        Long idReserva,
        Long idUsuario,
        String autor,
        short puntuacion,
        String comentario,
        LocalDateTime fecha
) {
}
