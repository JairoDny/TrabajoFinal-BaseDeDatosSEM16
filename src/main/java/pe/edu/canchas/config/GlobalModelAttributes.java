package pe.edu.canchas.config;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import pe.edu.canchas.notificacion.NotificacionService;

@ControllerAdvice
public class GlobalModelAttributes {

    private final NotificacionService notificacionService;

    public GlobalModelAttributes(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @ModelAttribute("notificacionesSinLeer")
    public int notificacionesSinLeer(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UsuarioUserDetails user)) {
            return 0;
        }
        if ("ADMINISTRADOR".equals(user.getRol())) {
            return 0;
        }
        try {
            return notificacionService.contarSinLeer(user.getIdUsuario());
        } catch (Exception ex) {
            return 0;
        }
    }
}
