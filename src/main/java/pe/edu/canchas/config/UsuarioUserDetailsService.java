package pe.edu.canchas.config;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import pe.edu.canchas.usuario.UsuarioAuthDto;
import pe.edu.canchas.usuario.UsuarioRepository;

import java.util.Locale;

@Service
public class UsuarioUserDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioUserDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null || email.isBlank()) {
            throw new UsernameNotFoundException("Correo requerido");
        }
        String emailNormalizado = email.trim().toLowerCase(Locale.ROOT);
        UsuarioAuthDto usuario = usuarioRepository.buscarPorEmail(emailNormalizado)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + emailNormalizado));
        return new UsuarioUserDetails(usuario);
    }
}
