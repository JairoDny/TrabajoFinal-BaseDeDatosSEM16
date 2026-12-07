package pe.edu.canchas.cuota;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ResumenPagosDto(
        Long idReserva,
        String estado,
        BigDecimal montoTotal,
        LocalDateTime venceEn,
        long participantes,
        long cuotasPagadas,
        long cuotasPendientes,
        BigDecimal recaudado,
        BigDecimal porRecaudar,
        BigDecimal reembolsoPendiente
) {
}
