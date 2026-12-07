package pe.edu.canchas.notificacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;

    public NotificacionService(NotificacionRepository notificacionRepository) {
        this.notificacionRepository = notificacionRepository;
    }

    public int contarSinLeer(Long idUsuario) {
        return notificacionRepository.contarSinLeer(idUsuario);
    }

    public List<NotificacionDto> listar(Long idUsuario) {
        return notificacionRepository.listarPorUsuario(idUsuario);
    }

    @Transactional
    public void marcarLeida(Long idNotificacion, Long idUsuario) {
        notificacionRepository.marcarLeida(idNotificacion, idUsuario);
    }

    @Transactional
    public void marcarTodasLeidas(Long idUsuario) {
        notificacionRepository.marcarTodasLeidas(idUsuario);
    }
}
