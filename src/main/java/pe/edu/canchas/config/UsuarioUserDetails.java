package pe.edu.canchas.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import pe.edu.canchas.usuario.UsuarioAuthDto;

import java.util.Collection;
import java.util.List;

public class UsuarioUserDetails implements UserDetails {

    private final UsuarioAuthDto usuario;

    public UsuarioUserDetails(UsuarioAuthDto usuario) {
        this.usuario = usuario;
    }

    public Long getIdUsuario() {
        return usuario.idUsuario();
    }

    public String getNombres() {
        return usuario.nombres();
    }

    public String getApellidos() {
        return usuario.apellidos();
    }

    public String getNombreCompleto() {
        return usuario.nombres() + " " + usuario.apellidos();
    }

    public String getRol() {
        return usuario.rol();
    }

    public String getCodigoInstitucional() {
        return usuario.codigoInstitucional();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol()));
    }

    @Override
    public String getPassword() {
        return usuario.passwordHash();
    }

    @Override
    public String getUsername() {
        return usuario.email();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return usuario.activo();
    }
}
