package pe.edu.canchas.reserva;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.cuota.CuotaDetalleDto;
import pe.edu.canchas.cuota.ParticipanteRepository;
import pe.edu.canchas.cuota.ResumenPagosDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
public class ReservaService {

    private final ReservaRepository reservaRepository;
    private final ParticipanteRepository participanteRepository;

    public ReservaService(ReservaRepository reservaRepository, ParticipanteRepository participanteRepository) {
        this.reservaRepository = reservaRepository;
        this.participanteRepository = participanteRepository;
    }

    public LocalDate obtenerFechaSugerida() {
        return reservaRepository.obtenerFechaSugerida();
    }

    public List<TipoCanchaDto> listarTiposCancha() {
        return reservaRepository.listarTiposCancha();
    }

    public List<CanchaDisponibleDto> listarCanchasDisponibles() {
        return reservaRepository.listarCanchasDisponibles();
    }

    public List<HorarioOcupadoDto> listarHorariosOcupados(Integer idCancha, LocalDate fecha) {
        if (idCancha == null || fecha == null) {
            return List.of();
        }
        return reservaRepository.listarHorariosOcupados(idCancha, fecha);
    }

    @Transactional
    public Long crearBorrador(Long idUsuario, NuevaReservaForm form) {
        int inicio = form.getHoraInicio();
        int fin = inicio + form.getHoras();
        if (inicio < 7 || fin > 23) {
            throw new ReglaNegocioException("El horario de atención es de 07:00 a 23:00 (solo horas enteras).");
        }
        return reservaRepository.crearBorrador(
                idUsuario,
                form.getIdCancha(),
                form.getFecha(),
                LocalTime.of(inicio, 0),
                LocalTime.of(fin, 0)
        );
    }

    public ReservaDetalleDto obtenerParaParticipante(Long idReserva, Long idUsuario) {
        ReservaDetalleDto reserva = reservaRepository.buscarDetallePorId(idReserva)
                .orElseThrow(() -> new ReglaNegocioException("La reserva solicitada no existe."));
        if (!reservaRepository.esParticipante(idReserva, idUsuario)) {
            throw new ReglaNegocioException("No tienes permiso para ver esta reserva.");
        }
        return reserva;
    }

    public ReservaDetalleDto obtenerParaOrganizador(Long idReserva, Long idUsuario) {
        ReservaDetalleDto reserva = reservaRepository.buscarDetallePorId(idReserva)
                .orElseThrow(() -> new ReglaNegocioException("La reserva solicitada no existe."));
        if (!reserva.idOrganizador().equals(idUsuario)) {
            throw new ReglaNegocioException("Solo el organizador puede modificar esta reserva.");
        }
        return reserva;
    }

    public List<ReservaRepository.MisReservasRow> listarMisReservas(Long idUsuario) {
        return reservaRepository.listarPorParticipante(idUsuario);
    }

    public List<CuotaDetalleDto> listarCuotas(Long idReserva) {
        return participanteRepository.listarCuotasPorReserva(idReserva);
    }

    public ResumenPagosDto obtenerResumenPagos(Long idReserva) {
        return participanteRepository.obtenerResumenPagos(idReserva).orElse(null);
    }

    public CuotaPreviewDto calcularVistaPreviaCuota(BigDecimal montoTotal, int cantidadParticipantes) {
        if (cantidadParticipantes < 1) {
            return new CuotaPreviewDto(montoTotal, montoTotal);
        }
        return reservaRepository.calcularVistaPreviaCuota(montoTotal, cantidadParticipantes);
    }

    public List<ParticipanteBusquedaDto> buscarJugadores(Long idReserva, String query) {
        if (query == null || query.trim().length() < 2) {
            return List.of();
        }
        return participanteRepository.buscarJugadores(idReserva, query);
    }

    public List<ParticipanteBusquedaDto> listarContactosRecientes(Long idOrganizador, Long idReserva) {
        return participanteRepository.listarContactosRecientes(idOrganizador, idReserva);
    }

    @Transactional
    public void agregarParticipante(Long idReserva, Long idOrganizador, Long idUsuarioParticipante) {
        obtenerParaOrganizador(idReserva, idOrganizador);
        participanteRepository.agregarParticipante(idReserva, idUsuarioParticipante);
    }

    @Transactional
    public void quitarParticipante(Long idReserva, Long idOrganizador, Long idUsuarioParticipante) {
        obtenerParaOrganizador(idReserva, idOrganizador);
        participanteRepository.quitarParticipante(idReserva, idUsuarioParticipante);
    }

    @Transactional
    public void enviarCuotas(Long idReserva, Long idOrganizador) {
        obtenerParaOrganizador(idReserva, idOrganizador);
        reservaRepository.enviarCuotas(idReserva);
    }
}
