package pe.edu.canchas.resena;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.reserva.ReservaDetalleDto;
import pe.edu.canchas.reserva.ReservaService;

import java.util.List;
import java.util.Optional;

@Service
public class ResenaService {

    private final ResenaRepository resenaRepository;
    private final ReservaService reservaService;

    public ResenaService(ResenaRepository resenaRepository, ReservaService reservaService) {
        this.resenaRepository = resenaRepository;
        this.reservaService = reservaService;
    }

    public ReservaDetalleDto obtenerReserva(Long idReserva, Long idUsuario) {
        return reservaService.obtenerParaParticipante(idReserva, idUsuario);
    }

    public List<ResenaDto> listarPorReserva(Long idReserva) {
        return resenaRepository.listarPorReserva(idReserva);
    }

    public Optional<ResenaDto> buscarMiResena(Long idReserva, Long idUsuario) {
        return resenaRepository.buscarPorReservaYUsuario(idReserva, idUsuario);
    }

    @Transactional
    public void guardar(Long idReserva, Long idUsuario, Short puntuacion, String comentario) {
        if (puntuacion == null || puntuacion < 1 || puntuacion > 5) {
            throw new ReglaNegocioException("Selecciona una puntuación entre 1 y 5 estrellas.");
        }
        String comentarioLimpio = (comentario == null || comentario.isBlank()) ? null : comentario.trim();
        if (comentarioLimpio != null && comentarioLimpio.length() > 300) {
            comentarioLimpio = comentarioLimpio.substring(0, 300);
        }
        resenaRepository.guardar(idReserva, idUsuario, puntuacion, comentarioLimpio);
    }
}
