package pe.edu.canchas.cuota;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.reserva.ReservaDetalleDto;
import pe.edu.canchas.reserva.ReservaRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PagoService {

    private final PagoRepository pagoRepository;
    private final ReservaRepository reservaRepository;

    public PagoService(PagoRepository pagoRepository, ReservaRepository reservaRepository) {
        this.pagoRepository = pagoRepository;
        this.reservaRepository = reservaRepository;
    }

    public List<MedioPagoDto> listarMediosPagoActivos() {
        return pagoRepository.listarMediosPagoActivos();
    }

    public List<MiCuotaDto> listarMisCuotas(Long idUsuario) {
        return pagoRepository.listarMisCuotas(idUsuario);
    }

    @Transactional
    public void pagarMiCuota(Long idCuota, Long idUsuario, Short idMedioPago, String numeroOperacion) {
        Long duenoCuota = pagoRepository.obtenerIdUsuarioDeCuota(idCuota)
                .orElseThrow(() -> new ReglaNegocioException("La cuota seleccionada no existe."));
        if (!duenoCuota.equals(idUsuario)) {
            throw new ReglaNegocioException("Solo puedes pagar tu propia cuota desde esta opción.");
        }
        String nro = limpiarNumeroOperacion(numeroOperacion);
        pagoRepository.registrarPago(idCuota, idUsuario, idMedioPago, nro);
    }

    @Transactional
    public BigDecimal pagarRestante(Long idReserva, Long idOrganizador, Short idMedioPago, String numeroOperacion) {
        String nro = limpiarNumeroOperacion(numeroOperacion);
        return pagoRepository.pagarRestante(idReserva, idOrganizador, idMedioPago, nro);
    }

    @Transactional
    public void cancelarReserva(Long idReserva, Long idOrganizador, String motivo) {
        ReservaDetalleDto reserva = reservaRepository.buscarDetallePorId(idReserva)
                .orElseThrow(() -> new ReglaNegocioException("La reserva no existe."));
        if (!reserva.idOrganizador().equals(idOrganizador)) {
            throw new ReglaNegocioException("Solo el organizador puede cancelar esta reserva.");
        }
        String motivoLimpio = (motivo == null || motivo.isBlank())
                ? "Cancelada por el organizador."
                : motivo.trim();
        if (motivoLimpio.length() > 200) {
            motivoLimpio = motivoLimpio.substring(0, 200);
        }
        pagoRepository.cancelarReserva(idReserva, motivoLimpio);
    }

    private String limpiarNumeroOperacion(String numeroOperacion) {
        String nro = numeroOperacion == null ? "" : numeroOperacion.trim();
        if (!nro.matches("^[A-Za-z0-9-]{6,20}$")) {
            throw new ReglaNegocioException("El número de operación debe tener entre 6 y 20 caracteres alfanuméricos o guiones.");
        }
        return nro;
    }
}
