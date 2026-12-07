package pe.edu.canchas.reserva;

import java.math.BigDecimal;

public record TipoCanchaDto(
        Short idTipoCancha,
        String nombre,
        String descripcion,
        BigDecimal tarifaHora,
        Short minParticipantes,
        Short maxParticipantes
) {
}
