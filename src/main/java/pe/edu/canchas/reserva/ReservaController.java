package pe.edu.canchas.reserva;

import jakarta.validation.Valid;
import org.springframework.dao.DataAccessException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.canchas.comun.DbErrorUtil;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.config.UsuarioUserDetails;
import pe.edu.canchas.cuota.CuotaDetalleDto;
import pe.edu.canchas.cuota.PagoService;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/reservas")
public class ReservaController {

    private final ReservaService reservaService;
    private final PagoService pagoService;

    public ReservaController(ReservaService reservaService, PagoService pagoService) {
        this.reservaService = reservaService;
        this.pagoService = pagoService;
    }

    @GetMapping
    public String listarMisReservas(@AuthenticationPrincipal UsuarioUserDetails user, Model model) {
        model.addAttribute("reservas", reservaService.listarMisReservas(user.getIdUsuario()));
        return "reservas/lista";
    }

    @GetMapping("/nueva")
    public String mostrarNuevaReserva(Model model) {
        NuevaReservaForm form = new NuevaReservaForm();
        form.setFecha(reservaService.obtenerFechaSugerida());
        cargarCatalogosNuevaReserva(model, form);
        return "reservas/nueva";
    }

    @PostMapping("/nueva")
    public String crearReserva(@AuthenticationPrincipal UsuarioUserDetails user,
                               @Valid @ModelAttribute("form") NuevaReservaForm form,
                               BindingResult result,
                               Model model,
                               RedirectAttributes ra) {
        if (result.hasErrors()) {
            cargarCatalogosNuevaReserva(model, form);
            return "reservas/nueva";
        }
        try {
            Long idReserva = reservaService.crearBorrador(user.getIdUsuario(), form);
            ra.addFlashAttribute("exito", "Borrador creado. Ahora agrega a los participantes antes de 30 minutos.");
            return "redirect:/reservas/" + idReserva + "/participantes";
        } catch (ReglaNegocioException ex) {
            model.addAttribute("error", ex.getMessage());
            cargarCatalogosNuevaReserva(model, form);
            return "reservas/nueva";
        } catch (DataAccessException ex) {
            model.addAttribute("error", DbErrorUtil.traducir(ex));
            cargarCatalogosNuevaReserva(model, form);
            return "reservas/nueva";
        }
    }

    @GetMapping("/ocupadas")
    @ResponseBody
    public List<HorarioOcupadoDto> horariosOcupados(
            @RequestParam Integer idCancha,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return reservaService.listarHorariosOcupados(idCancha, fecha);
    }

    @GetMapping("/{id}/participantes")
    public String gestionarParticipantes(@PathVariable Long id,
                                         @RequestParam(required = false) String q,
                                         @AuthenticationPrincipal UsuarioUserDetails user,
                                         Model model,
                                         RedirectAttributes ra) {
        ReservaDetalleDto reserva = reservaService.obtenerParaOrganizador(id, user.getIdUsuario());
        if (!"BORRADOR".equals(reserva.estado())) {
            ra.addFlashAttribute("info", "La lista de participantes ya fue cerrada porque la reserva no está en borrador.");
            return "redirect:/reservas/" + id;
        }
        List<CuotaDetalleDto> participantes = reservaService.listarCuotas(id);
        CuotaPreviewDto preview = reservaService.calcularVistaPreviaCuota(reserva.montoTotal(), participantes.size());

        model.addAttribute("reserva", reserva);
        model.addAttribute("participantes", participantes);
        model.addAttribute("preview", preview);
        model.addAttribute("q", q);
        model.addAttribute("resultadosBusqueda", reservaService.buscarJugadores(id, q));
        model.addAttribute("contactos", reservaService.listarContactosRecientes(user.getIdUsuario(), id));
        return "reservas/participantes";
    }

    @PostMapping("/{id}/participantes/agregar")
    public String agregarParticipante(@PathVariable Long id,
                                      @RequestParam Long idUsuarioParticipante,
                                      @AuthenticationPrincipal UsuarioUserDetails user,
                                      RedirectAttributes ra) {
        reservaService.agregarParticipante(id, user.getIdUsuario(), idUsuarioParticipante);
        ra.addFlashAttribute("exito", "Participante agregado a la lista.");
        return "redirect:/reservas/" + id + "/participantes";
    }

    @PostMapping("/{id}/participantes/{idUsuario}/quitar")
    public String quitarParticipante(@PathVariable Long id,
                                     @PathVariable Long idUsuario,
                                     @AuthenticationPrincipal UsuarioUserDetails user,
                                     RedirectAttributes ra) {
        reservaService.quitarParticipante(id, user.getIdUsuario(), idUsuario);
        ra.addFlashAttribute("exito", "Participante retirado de la lista.");
        return "redirect:/reservas/" + id + "/participantes";
    }

    @PostMapping("/{id}/enviar")
    public String enviarCuotas(@PathVariable Long id,
                               @AuthenticationPrincipal UsuarioUserDetails user,
                               RedirectAttributes ra) {
        reservaService.enviarCuotas(id, user.getIdUsuario());
        ra.addFlashAttribute("exito", "Cuotas enviadas. Se notificó a los invitados (plazo máximo: 20 horas o 1 hora antes del partido).");
        return "redirect:/reservas/" + id;
    }

    @GetMapping("/{id}")
    public String detalleReserva(@PathVariable Long id,
                                 @AuthenticationPrincipal UsuarioUserDetails user,
                                 Model model) {
        ReservaDetalleDto reserva = reservaService.obtenerParaParticipante(id, user.getIdUsuario());
        model.addAttribute("reserva", reserva);
        model.addAttribute("cuotas", reservaService.listarCuotas(id));
        model.addAttribute("resumen", reservaService.obtenerResumenPagos(id));
        model.addAttribute("esOrganizador", reserva.idOrganizador().equals(user.getIdUsuario()));
        model.addAttribute("mediosPago", pagoService.listarMediosPagoActivos());
        return "reservas/detalle";
    }

    private void cargarCatalogosNuevaReserva(Model model, NuevaReservaForm form) {
        List<TipoCanchaDto> tipos = reservaService.listarTiposCancha();
        List<CanchaDisponibleDto> canchas = reservaService.listarCanchasDisponibles();
        if (form.getIdTipoCancha() == null && !tipos.isEmpty()) {
            form.setIdTipoCancha(tipos.getFirst().idTipoCancha());
        }
        if (form.getIdCancha() == null && !canchas.isEmpty()) {
            Short tipoInicial = form.getIdTipoCancha();
            canchas.stream()
                    .filter(c -> tipoInicial == null || c.idTipoCancha().equals(tipoInicial))
                    .findFirst()
                    .ifPresent(c -> form.setIdCancha(c.idCancha()));
        }
        model.addAttribute("form", form);
        model.addAttribute("tiposCancha", tipos);
        model.addAttribute("canchas", canchas);
    }
}
