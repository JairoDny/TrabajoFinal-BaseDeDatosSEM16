package pe.edu.canchas.cuota;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CuotaDetalleDto(
        Long idCuota,
        Long idReserva,
        Long idUsuario,
        String participante,
        String email,
        boolean esOrganizador,
        BigDecimal monto,
        String estadoCuota,
        LocalDateTime fechaPago,
        String medioPago,
        String numeroOperacion,
        String pagadoPor
) {
}
