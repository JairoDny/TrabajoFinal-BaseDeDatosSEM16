package pe.edu.canchas.reserva;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record ReservaDetalleDto(
        Long idReserva,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        String cancha,
        String tipoCancha,
        Long idOrganizador,
        String codigoInstitucional,
        String organizador,
        String tipoUsuario,
        BigDecimal tarifaHoraAplicada,
        BigDecimal montoTotal,
        String estado,
        LocalDateTime venceEn,
        String motivoCancelacion,
        Short minParticipantes,
        Short maxParticipantes,
        Integer idCancha
) {
}
