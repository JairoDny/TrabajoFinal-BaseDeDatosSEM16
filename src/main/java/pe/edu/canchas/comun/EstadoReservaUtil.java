package pe.edu.canchas.comun;

import org.springframework.stereotype.Component;

@Component("estadoUtil")
public class EstadoReservaUtil {

    public String textoReserva(String estado) {
        if (estado == null) {
            return "";
        }
        return switch (estado) {
            case "BORRADOR" -> "Armando lista (30 min)";
            case "PENDIENTE_PAGO" -> "Por cancelar (pago pendiente)";
            case "CONFIRMADA" -> "Reservada";
            case "FINALIZADA" -> "Finalizada";
            case "CANCELADA" -> "Cancelada";
            case "EXPIRADA" -> "Expirada";
            default -> estado;
        };
    }

    public String badgeReserva(String estado) {
        if (estado == null) {
            return "bg-secondary";
        }
        return switch (estado) {
            case "BORRADOR" -> "bg-secondary";
            case "PENDIENTE_PAGO" -> "bg-warning text-dark";
            case "CONFIRMADA" -> "bg-success";
            case "FINALIZADA" -> "bg-primary";
            case "CANCELADA" -> "bg-danger";
            case "EXPIRADA" -> "bg-dark";
            default -> "bg-secondary";
        };
    }

    public String textoCuota(String estado) {
        if (estado == null) {
            return "";
        }
        return switch (estado) {
            case "PENDIENTE" -> "Pendiente";
            case "PAGADA" -> "Pagada";
            case "ANULADA" -> "Anulada";
            case "REEMBOLSO_PENDIENTE" -> "Reembolso pendiente";
            default -> estado;
        };
    }

    public String badgeCuota(String estado) {
        if (estado == null) {
            return "bg-secondary";
        }
        return switch (estado) {
            case "PENDIENTE" -> "bg-warning text-dark";
            case "PAGADA" -> "bg-success";
            case "ANULADA" -> "bg-secondary";
            case "REEMBOLSO_PENDIENTE" -> "bg-info text-dark";
            default -> "bg-secondary";
        };
    }

    public String badgeCancha(String estado) {
        if (estado == null) {
            return "bg-secondary";
        }
        return switch (estado) {
            case "DISPONIBLE" -> "bg-success";
            case "MANTENIMIENTO" -> "bg-warning text-dark";
            case "INACTIVA" -> "bg-danger";
            default -> "bg-secondary";
        };
    }
}
