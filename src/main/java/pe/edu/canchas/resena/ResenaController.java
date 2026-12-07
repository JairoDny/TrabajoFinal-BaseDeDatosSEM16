package pe.edu.canchas.resena;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.canchas.config.UsuarioUserDetails;
import pe.edu.canchas.reserva.ReservaDetalleDto;

@Controller
@RequestMapping("/reservas/{id}/resena")
public class ResenaController {

    private final ResenaService resenaService;

    public ResenaController(ResenaService resenaService) {
        this.resenaService = resenaService;
    }

    @GetMapping
    public String mostrarFormulario(@PathVariable Long id,
                                    @AuthenticationPrincipal UsuarioUserDetails user,
                                    Model model) {
        ReservaDetalleDto reserva = resenaService.obtenerReserva(id, user.getIdUsuario());
        model.addAttribute("reserva", reserva);
        model.addAttribute("miResena", resenaService.buscarMiResena(id, user.getIdUsuario()).orElse(null));
        model.addAttribute("resenas", resenaService.listarPorReserva(id));
        return "resenas/formulario";
    }

    @PostMapping
    public String registrarResena(@PathVariable Long id,
                                  @RequestParam(required = false) Short puntuacion,
                                  @RequestParam(required = false) String comentario,
                                  @AuthenticationPrincipal UsuarioUserDetails user,
                                  RedirectAttributes ra) {
        resenaService.guardar(id, user.getIdUsuario(), puntuacion, comentario);
        ra.addFlashAttribute("exito", "¡Gracias! Tu reseña quedó registrada.");
        return "redirect:/reservas/" + id + "/resena";
    }
}
