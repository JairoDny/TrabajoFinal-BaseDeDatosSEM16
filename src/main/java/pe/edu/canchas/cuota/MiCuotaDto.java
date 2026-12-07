package pe.edu.canchas.cuota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record MiCuotaDto(
        Long idCuota,
        Long idReserva,
        String cancha,
        String tipoCancha,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        String organizador,
        boolean esOrganizador,
        BigDecimal monto,
        String estadoCuota,
        String estadoReserva,
        LocalDateTime venceEn,
        LocalDateTime fechaPago,
        String medioPago,
        String numeroOperacion,
        String pagadoPor
) {
}
