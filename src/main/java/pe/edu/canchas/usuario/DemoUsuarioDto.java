package pe.edu.canchas.usuario;

public record DemoUsuarioDto(
        Long idUsuario,
        String nombreCompleto,
        String rol,
        String email,
        String nota
) {
}
