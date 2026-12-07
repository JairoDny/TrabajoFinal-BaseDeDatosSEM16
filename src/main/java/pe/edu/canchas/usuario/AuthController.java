package pe.edu.canchas.usuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.config.SecurityConfig;

@Controller
public class AuthController {

    private final UsuarioService usuarioService;
    private final boolean demoLoginEnabled;

    public AuthController(UsuarioService usuarioService,
                          @Value("${app.demo-login.enabled:true}") boolean demoLoginEnabled) {
        this.usuarioService = usuarioService;
        this.demoLoginEnabled = demoLoginEnabled;
    }

    @GetMapping("/")
    public String raiz(Authentication auth) {
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:" + SecurityConfig.rutaSegunRol(auth);
        }
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String login(Authentication auth, Model model) {
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:" + SecurityConfig.rutaSegunRol(auth);
        }
        model.addAttribute("demoLoginEnabled", demoLoginEnabled);
        if (demoLoginEnabled) {
            try {
                model.addAttribute("demoUsuarios", usuarioService.listarDemoUsuarios());
            } catch (Exception ex) {
                model.addAttribute("demoError", "No se pudo consultar los usuarios de prueba en la base de datos.");
            }
        }
        return "auth/login";
    }

    @PostMapping("/demo-login/{id}")
    public String demoLogin(@PathVariable Long id,
                            HttpServletRequest request,
                            HttpServletResponse response,
                            RedirectAttributes ra) {
        if (!demoLoginEnabled) {
            ra.addFlashAttribute("error", "El acceso rápido está deshabilitado.");
            return "redirect:/login";
        }
        Authentication auth = usuarioService.autenticarDemo(id, request, response);
        return "redirect:" + SecurityConfig.rutaSegunRol(auth);
    }

    @GetMapping("/registro")
    public String mostrarRegistro(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new RegistroForm());
        }
        return "auth/registro";
    }

    @PostMapping("/registro")
    public String procesarRegistro(@Valid @ModelAttribute("form") RegistroForm form,
                                   BindingResult result,
                                   Model model,
                                   RedirectAttributes ra) {
        if (result.hasErrors()) {
            return "auth/registro";
        }
        try {
            usuarioService.registrar(form);
        } catch (ReglaNegocioException ex) {
            model.addAttribute("error", ex.getMessage());
            return "auth/registro";
        }
        ra.addFlashAttribute("exito", "Cuenta creada correctamente. Ya puedes iniciar sesión.");
        return "redirect:/login";
    }
}
