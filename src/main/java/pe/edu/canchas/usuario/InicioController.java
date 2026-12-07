package pe.edu.canchas.usuario;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import pe.edu.canchas.config.UsuarioUserDetails;
import pe.edu.canchas.cuota.MiCuotaDto;
import pe.edu.canchas.cuota.PagoService;
import pe.edu.canchas.notificacion.NotificacionDto;
import pe.edu.canchas.notificacion.NotificacionService;

import java.util.List;

@Controller
public class InicioController {

    private final InicioRepository inicioRepository;
    private final PagoService pagoService;
    private final NotificacionService notificacionService;

    public InicioController(InicioRepository inicioRepository,
                            PagoService pagoService,
                            NotificacionService notificacionService) {
        this.inicioRepository = inicioRepository;
        this.pagoService = pagoService;
        this.notificacionService = notificacionService;
    }

    @GetMapping("/inicio")
    public String inicio(@AuthenticationPrincipal UsuarioUserDetails user, Model model) {
        Long idUsuario = user.getIdUsuario();
        boolean esAlumno = "ALUMNO".equals(user.getRol());
        boolean matriculaVigente = !esAlumno || inicioRepository.tieneMatriculaVigente(idUsuario);

        List<MiCuotaDto> cuotasPendientes = pagoService.listarMisCuotas(idUsuario).stream()
                .filter(c -> "PENDIENTE".equals(c.estadoCuota()) && "PENDIENTE_PAGO".equals(c.estadoReserva()))
                .toList();

        List<NotificacionDto> noLeidas = notificacionService.listar(idUsuario).stream()
                .filter(n -> !n.leida())
                .limit(5)
                .toList();

        model.addAttribute("esAlumno", esAlumno);
        model.addAttribute("matriculaVigente", matriculaVigente);
        model.addAttribute("proximasReservas", inicioRepository.listarProximasReservas(idUsuario));
        model.addAttribute("cuotasPendientes", cuotasPendientes);
        model.addAttribute("notificacionesRecientes", noLeidas);
        model.addAttribute("historial", inicioRepository.listarUltimas5Historial(idUsuario));
        return "inicio";
    }
}
