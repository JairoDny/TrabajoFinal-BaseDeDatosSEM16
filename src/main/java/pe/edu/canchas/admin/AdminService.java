package pe.edu.canchas.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.cuota.CuotaDetalleDto;
import pe.edu.canchas.cuota.ParticipanteRepository;
import pe.edu.canchas.cuota.ResumenPagosDto;
import pe.edu.canchas.reserva.ReservaDetalleDto;
import pe.edu.canchas.reserva.TipoCanchaDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
public class AdminService {

    private static final Set<String> ESTADOS_CANCHA = Set.of("DISPONIBLE", "MANTENIMIENTO", "INACTIVA");

    private final AdminRepository adminRepository;
    private final ParticipanteRepository participanteRepository;

    public AdminService(AdminRepository adminRepository, ParticipanteRepository participanteRepository) {
        this.adminRepository = adminRepository;
        this.participanteRepository = participanteRepository;
    }

    public List<AdminRepository.ConteoEstadoRow> contarPorEstado() {
        return adminRepository.contarReservasPorEstado();
    }

    public AdminRepository.TotalesRecaudacionRow obtenerTotales() {
        return adminRepository.obtenerTotalesRecaudacion();
    }

    public List<AdminRepository.ReservaAdminRow> listarProximas() {
        return adminRepository.listarProximasReservas();
    }

    public List<AdminRepository.ReservaAdminRow> listarReservas(String estado) {
        return adminRepository.listarReservas(estado);
    }

    public ReservaDetalleDto obtenerReservaDetalle(Long idReserva) {
        return adminRepository.buscarReservaDetalle(idReserva)
                .orElseThrow(() -> new ReglaNegocioException("La reserva solicitada no existe."));
    }

    public List<CuotaDetalleDto> listarCuotasReserva(Long idReserva) {
        return participanteRepository.listarCuotasPorReserva(idReserva);
    }

    public ResumenPagosDto obtenerResumenPagos(Long idReserva) {
        return participanteRepository.obtenerResumenPagos(idReserva).orElse(null);
    }

    public List<AdminRepository.CanchaAdminRow> listarCanchas() {
        return adminRepository.listarCanchas();
    }

    @Transactional
    public void cambiarEstadoCancha(Integer idCancha, String estado) {
        if (!ESTADOS_CANCHA.contains(estado)) {
            throw new ReglaNegocioException("Estado de cancha inválido.");
        }
        adminRepository.actualizarEstadoCancha(idCancha, estado);
    }

    public List<TipoCanchaDto> listarTiposCancha() {
        return adminRepository.listarTiposCancha();
    }

    @Transactional
    public void actualizarTarifa(Short idTipoCancha, BigDecimal tarifaHora,
                                 Short minParticipantes, Short maxParticipantes) {
        if (tarifaHora == null || tarifaHora.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La tarifa por hora debe ser mayor a 0.");
        }
        if (minParticipantes == null || minParticipantes < 2) {
            throw new ReglaNegocioException("El mínimo de participantes debe ser al menos 2.");
        }
        if (maxParticipantes == null || maxParticipantes < minParticipantes) {
            throw new ReglaNegocioException("El máximo de participantes debe ser mayor o igual al mínimo.");
        }
        adminRepository.actualizarTarifaYLimites(idTipoCancha, tarifaHora, minParticipantes, maxParticipantes);
    }

    public List<AdminRepository.CanchaCalificacionRow> listarCalificaciones() {
        return adminRepository.listarCalificacionesPorCancha();
    }

    public List<AdminRepository.ResenaAdminRow> listarResenas() {
        return adminRepository.listarTodasResenas();
    }

    public AdminRepository.SemestreVigenteRow obtenerSemestreVigente() {
        return adminRepository.obtenerSemestreVigente().orElse(null);
    }

    public List<AdminRepository.AlumnoMatriculaRow> listarAlumnos(Short idSemestre) {
        return adminRepository.listarAlumnosConMatricula(idSemestre);
    }

    @Transactional
    public void cambiarMatricula(Long idUsuario, String estado) {
        if (!"ACTIVA".equals(estado) && !"RETIRADA".equals(estado)) {
            throw new ReglaNegocioException("Estado de matrícula inválido.");
        }
        AdminRepository.SemestreVigenteRow semestre = adminRepository.obtenerSemestreVigente()
                .orElseThrow(() -> new ReglaNegocioException("No hay un semestre vigente configurado para la fecha actual."));
        adminRepository.guardarMatricula(idUsuario, semestre.idSemestre(), estado);
    }
}
