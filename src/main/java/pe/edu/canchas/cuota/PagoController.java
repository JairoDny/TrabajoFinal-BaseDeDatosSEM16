package pe.edu.canchas.cuota;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.canchas.config.UsuarioUserDetails;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

@Controller
public class PagoController {

    private final PagoService pagoService;

    public PagoController(PagoService pagoService) {
        this.pagoService = pagoService;
    }

    @GetMapping("/pagos")
    public String misPagos(@AuthenticationPrincipal UsuarioUserDetails user, Model model) {
        List<MiCuotaDto> todas = pagoService.listarMisCuotas(user.getIdUsuario());
        List<MiCuotaDto> pendientes = todas.stream()
                .filter(c -> "PENDIENTE".equals(c.estadoCuota()) && "PENDIENTE_PAGO".equals(c.estadoReserva()))
                .toList();
        List<MiCuotaDto> historial = todas.stream()
                .filter(c -> !("PENDIENTE".equals(c.estadoCuota()) && "PENDIENTE_PAGO".equals(c.estadoReserva())))
                .toList();

        model.addAttribute("pendientes", pendientes);
        model.addAttribute("historial", historial);
        model.addAttribute("mediosPago", pagoService.listarMediosPagoActivos());
        return "pagos/lista";
    }

    @PostMapping("/pagos/cuotas/{idCuota}/pagar")
    public String pagarCuota(@PathVariable Long idCuota,
                             @RequestParam Short idMedioPago,
                             @RequestParam String numeroOperacion,
                             @AuthenticationPrincipal UsuarioUserDetails user,
                             RedirectAttributes ra) {
        pagoService.pagarMiCuota(idCuota, user.getIdUsuario(), idMedioPago, numeroOperacion);
        ra.addFlashAttribute("exito", "Pago registrado correctamente.");
        return "redirect:/pagos";
    }

    @PostMapping("/reservas/{id}/pagar-restante")
    public String pagarRestante(@PathVariable Long id,
                                @RequestParam Short idMedioPago,
                                @RequestParam String numeroOperacion,
                                @AuthenticationPrincipal UsuarioUserDetails user,
                                RedirectAttributes ra) {
        BigDecimal pagado = pagoService.pagarRestante(id, user.getIdUsuario(), idMedioPago, numeroOperacion);
        DecimalFormat df = new DecimalFormat("0.00", DecimalFormatSymbols.getInstance(Locale.US));
        ra.addFlashAttribute("exito", "Pagaste lo restante (S/ " + df.format(pagado) + "). La reserva quedó confirmada.");
        return "redirect:/reservas/" + id;
    }

    @PostMapping("/reservas/{id}/cancelar")
    public String cancelarReserva(@PathVariable Long id,
                                  @RequestParam(required = false) String motivo,
                                  @AuthenticationPrincipal UsuarioUserDetails user,
                                  RedirectAttributes ra) {
        pagoService.cancelarReserva(id, user.getIdUsuario(), motivo);
        ra.addFlashAttribute("info", "La reserva fue cancelada. Si hubo pagos realizados, quedaron con reembolso pendiente.");
        return "redirect:/reservas/" + id;
    }
}
