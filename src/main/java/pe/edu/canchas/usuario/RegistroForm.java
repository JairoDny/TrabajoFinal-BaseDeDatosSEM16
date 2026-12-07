package pe.edu.canchas.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class RegistroForm {

    @NotBlank(message = "Selecciona un tipo de usuario")
    @Pattern(regexp = "ALUMNO|PROFESOR", message = "Solo puedes registrarte como ALUMNO o PROFESOR")
    private String tipoUsuario = "ALUMNO";

    @NotBlank(message = "Ingresa tu código institucional")
    @Size(max = 20, message = "Máximo 20 caracteres")
    private String codigoInstitucional;

    @NotBlank(message = "Ingresa tus nombres")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String nombres;

    @NotBlank(message = "Ingresa tus apellidos")
    @Size(max = 80, message = "Máximo 80 caracteres")
    private String apellidos;

    @NotBlank(message = "Ingresa tu correo electrónico")
    @Email(message = "Ingresa un correo válido")
    @Size(max = 120, message = "Máximo 120 caracteres")
    private String email;

    @Size(max = 15, message = "Máximo 15 caracteres")
    private String telefono;

    @NotBlank(message = "Ingresa una contraseña")
    @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres")
    private String password;

    public String getTipoUsuario() {
        return tipoUsuario;
    }

    public void setTipoUsuario(String tipoUsuario) {
        this.tipoUsuario = tipoUsuario;
    }

    public String getCodigoInstitucional() {
        return codigoInstitucional;
    }

    public void setCodigoInstitucional(String codigoInstitucional) {
        this.codigoInstitucional = codigoInstitucional;
    }

    public String getNombres() {
        return nombres;
    }

    public void setNombres(String nombres) {
        this.nombres = nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
