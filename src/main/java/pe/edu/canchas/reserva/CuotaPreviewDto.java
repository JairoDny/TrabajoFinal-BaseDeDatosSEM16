package pe.edu.canchas.reserva;

import java.math.BigDecimal;

public record CuotaPreviewDto(
        BigDecimal cuotaInvitado,
        BigDecimal cuotaOrganizador
) {
}
