package pe.edu.canchas.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    public String resumen(Model model) {
        model.addAttribute("conteos", adminService.contarPorEstado());
        model.addAttribute("totales", adminService.obtenerTotales());
        model.addAttribute("proximas", adminService.listarProximas());
        return "admin/resumen";
    }

    @GetMapping("/reservas")
    public String reservas(@RequestParam(required = false) String estado, Model model) {
        model.addAttribute("estadoSeleccionado", estado);
        model.addAttribute("reservas", adminService.listarReservas(estado));
        model.addAttribute("estados", List.of("BORRADOR", "PENDIENTE_PAGO", "CONFIRMADA", "FINALIZADA", "CANCELADA", "EXPIRADA"));
        return "admin/reservas";
    }

    @GetMapping("/reservas/{id}")
    public String reservaDetalle(@PathVariable Long id, Model model) {
        model.addAttribute("reserva", adminService.obtenerReservaDetalle(id));
        model.addAttribute("cuotas", adminService.listarCuotasReserva(id));
        model.addAttribute("resumen", adminService.obtenerResumenPagos(id));
        return "admin/reserva-detalle";
    }

    @GetMapping("/canchas")
    public String canchas(Model model) {
        model.addAttribute("canchas", adminService.listarCanchas());
        model.addAttribute("estadosCancha", List.of("DISPONIBLE", "MANTENIMIENTO", "INACTIVA"));
        return "admin/canchas";
    }

    @PostMapping("/canchas/{id}/estado")
    public String cambiarEstadoCancha(@PathVariable Integer id,
                                      @RequestParam String estado,
                                      RedirectAttributes ra) {
        adminService.cambiarEstadoCancha(id, estado);
        ra.addFlashAttribute("exito", "Estado de cancha actualizado.");
        return "redirect:/admin/canchas";
    }

    @GetMapping("/tarifas")
    public String tarifas(Model model) {
        model.addAttribute("tipos", adminService.listarTiposCancha());
        return "admin/tarifas";
    }

    @PostMapping("/tarifas/{id}")
    public String actualizarTarifa(@PathVariable Short id,
                                   @RequestParam BigDecimal tarifaHora,
                                   @RequestParam Short minParticipantes,
                                   @RequestParam Short maxParticipantes,
                                   RedirectAttributes ra) {
        adminService.actualizarTarifa(id, tarifaHora, minParticipantes, maxParticipantes);
        ra.addFlashAttribute("exito", "Tarifa y límites actualizados.");
        return "redirect:/admin/tarifas";
    }

    @GetMapping("/resenas")
    public String resenas(Model model) {
        model.addAttribute("calificaciones", adminService.listarCalificaciones());
        model.addAttribute("resenas", adminService.listarResenas());
        return "admin/resenas";
    }

    @GetMapping("/alumnos")
    public String alumnos(Model model) {
        AdminRepository.SemestreVigenteRow semestre = adminService.obtenerSemestreVigente();
        model.addAttribute("semestre", semestre);
        model.addAttribute("alumnos", semestre != null ? adminService.listarAlumnos(semestre.idSemestre()) : List.of());
        return "admin/alumnos";
    }

    @PostMapping("/alumnos/{id}/matricula")
    public String cambiarMatricula(@PathVariable Long id,
                                   @RequestParam String estado,
                                   RedirectAttributes ra) {
        adminService.cambiarMatricula(id, estado);
        ra.addFlashAttribute("exito", "Matrícula actualizada a " + estado + ".");
        return "redirect:/admin/alumnos";
    }
}
