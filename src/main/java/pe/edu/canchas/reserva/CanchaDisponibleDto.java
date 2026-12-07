package pe.edu.canchas.reserva;

import java.math.BigDecimal;

public record CanchaDisponibleDto(
        Integer idCancha,
        Short idTipoCancha,
        String tipoNombre,
        String nombre,
        String ubicacion,
        BigDecimal tarifaHora,
        Short minParticipantes,
        Short maxParticipantes
) {
}
