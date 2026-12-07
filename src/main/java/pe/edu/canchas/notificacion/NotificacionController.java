package pe.edu.canchas.notificacion;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import pe.edu.canchas.config.UsuarioUserDetails;

@Controller
@RequestMapping("/notificaciones")
public class NotificacionController {

    private final NotificacionService notificacionService;

    public NotificacionController(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @GetMapping
    public String listar(@AuthenticationPrincipal UsuarioUserDetails user, Model model) {
        model.addAttribute("notificaciones", notificacionService.listar(user.getIdUsuario()));
        return "notificaciones/lista";
    }

    @PostMapping("/{id}/leer")
    public String marcarLeida(@PathVariable Long id, @AuthenticationPrincipal UsuarioUserDetails user) {
        notificacionService.marcarLeida(id, user.getIdUsuario());
        return "redirect:/notificaciones";
    }

    @PostMapping("/leer-todas")
    public String marcarTodasLeidas(@AuthenticationPrincipal UsuarioUserDetails user) {
        notificacionService.marcarTodasLeidas(user.getIdUsuario());
        return "redirect:/notificaciones";
    }
}
