package pe.edu.canchas.usuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.canchas.comun.ReglaNegocioException;
import pe.edu.canchas.config.UsuarioUserDetails;

import java.util.List;
import java.util.Locale;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PasswordEncoder passwordEncoder,
                          SecurityContextRepository securityContextRepository) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
    }

    public List<DemoUsuarioDto> listarDemoUsuarios() {
        return usuarioRepository.listarDemoUsuarios().stream()
                .map(row -> new DemoUsuarioDto(
                        row.idUsuario(),
                        row.nombreCompleto(),
                        row.rol(),
                        row.email(),
                        construirNotaDemo(row)
                ))
                .toList();
    }

    private String construirNotaDemo(UsuarioRepository.DemoUsuarioRow row) {
        if ("ADMINISTRADOR".equals(row.rol())) {
            return "Panel admin: canchas, tarifas, reseñas y matrículas";
        }
        if ("PROFESOR".equals(row.rol())) {
            return "Docente: organiza reservas sin requerir matrícula (tiene Vóley reservada)";
        }
        if (!row.matriculado()) {
            return "Sin matrícula vigente: solo puede ser invitado, no organizar";
        }
        if ("A2026001".equals(row.codigoInstitucional())) {
            return "Alumna matriculada: organiza Básquet (por cancelar) y Frontón (finalizada)";
        }
        if ("A2026005".equals(row.codigoInstitucional())) {
            return "Alumno matriculado: tiene cuota pendiente en Básquet 1";
        }
        return "Alumno matriculado: puede organizar y pagar cuotas";
    }

    @Transactional
    public void registrar(RegistroForm form) {
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        String codigo = form.getCodigoInstitucional().trim();
        if (usuarioRepository.existeEmail(email)) {
            throw new ReglaNegocioException("Ya existe una cuenta registrada con ese correo");
        }
        if (usuarioRepository.existeCodigo(codigo)) {
            throw new ReglaNegocioException("Ya existe una cuenta registrada con ese código institucional");
        }
        String telefono = form.getTelefono() != null && !form.getTelefono().isBlank()
                ? form.getTelefono().trim()
                : null;
        String hash = passwordEncoder.encode(form.getPassword());
        usuarioRepository.registrar(
                form.getTipoUsuario(),
                codigo,
                form.getNombres().trim(),
                form.getApellidos().trim(),
                email,
                hash,
                telefono
        );
    }

    public Authentication autenticarDemo(Long idUsuario, HttpServletRequest request, HttpServletResponse response) {
        UsuarioAuthDto usuario = usuarioRepository.buscarDemoPorId(idUsuario)
                .orElseThrow(() -> new ReglaNegocioException("Usuario de prueba no disponible"));
        UsuarioUserDetails userDetails = new UsuarioUserDetails(usuario);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return auth;
    }
}
