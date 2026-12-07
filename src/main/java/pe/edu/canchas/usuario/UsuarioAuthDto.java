package pe.edu.canchas.usuario;

public record UsuarioAuthDto(
        Long idUsuario,
        String rol,
        String codigoInstitucional,
        String nombres,
        String apellidos,
        String email,
        String passwordHash,
        boolean activo,
        boolean esDemo
) {
}
