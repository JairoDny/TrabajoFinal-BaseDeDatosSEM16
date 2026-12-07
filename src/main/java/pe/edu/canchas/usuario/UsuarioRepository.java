package pe.edu.canchas.usuario;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UsuarioRepository {

    private final JdbcClient jdbc;

    public UsuarioRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UsuarioAuthDto> buscarPorEmail(String email) {
        String sql = """
                SELECT u.id_usuario, tu.nombre AS rol, u.codigo_institucional,
                       u.nombres, u.apellidos, u.email, u.password_hash, u.activo, u.es_demo
                FROM usuario u
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                WHERE LOWER(u.email) = LOWER(:email)
                """;
        return jdbc.sql(sql)
                .param("email", email)
                .query(UsuarioAuthDto.class)
                .optional();
    }

    public Optional<UsuarioAuthDto> buscarDemoPorId(Long idUsuario) {
        String sql = """
                SELECT u.id_usuario, tu.nombre AS rol, u.codigo_institucional,
                       u.nombres, u.apellidos, u.email, u.password_hash, u.activo, u.es_demo
                FROM usuario u
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                WHERE u.id_usuario = :id AND u.es_demo = TRUE AND u.activo = TRUE
                """;
        return jdbc.sql(sql)
                .param("id", idUsuario)
                .query(UsuarioAuthDto.class)
                .optional();
    }

    public List<DemoUsuarioRow> listarDemoUsuarios() {
        String sql = """
                SELECT u.id_usuario,
                       u.nombres || ' ' || u.apellidos AS nombre_completo,
                       tu.nombre AS rol,
                       u.email,
                       u.codigo_institucional,
                       EXISTS (
                           SELECT 1
                           FROM matricula m
                           JOIN semestre s ON s.id_semestre = m.id_semestre
                           WHERE m.id_usuario = u.id_usuario
                             AND m.estado = 'ACTIVA'
                             AND fn_ahora_lima()::date BETWEEN s.fecha_inicio AND s.fecha_fin
                       ) AS matriculado
                FROM usuario u
                JOIN tipo_usuario tu ON tu.id_tipo_usuario = u.id_tipo_usuario
                WHERE u.es_demo = TRUE AND u.activo = TRUE
                ORDER BY CASE tu.nombre
                             WHEN 'ADMINISTRADOR' THEN 1
                             WHEN 'PROFESOR' THEN 2
                             ELSE 3
                         END,
                         u.id_usuario
                """;
        return jdbc.sql(sql).query(DemoUsuarioRow.class).list();
    }

    public boolean existeEmail(String email) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM usuario WHERE LOWER(email) = LOWER(:email)")
                .param("email", email)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    public boolean existeCodigo(String codigo) {
        Integer count = jdbc.sql("SELECT COUNT(*) FROM usuario WHERE LOWER(codigo_institucional) = LOWER(:codigo)")
                .param("codigo", codigo)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    public void registrar(String tipoUsuario, String codigo, String nombres, String apellidos,
                          String email, String passwordHash, String telefono) {
        String sql = """
                INSERT INTO usuario (id_tipo_usuario, codigo_institucional, nombres, apellidos, email, password_hash, telefono)
                SELECT tu.id_tipo_usuario, :codigo, :nombres, :apellidos, :email, :passwordHash, :telefono
                FROM tipo_usuario tu
                WHERE tu.nombre = :tipoUsuario
                """;
        jdbc.sql(sql)
                .param("tipoUsuario", tipoUsuario)
                .param("codigo", codigo)
                .param("nombres", nombres)
                .param("apellidos", apellidos)
                .param("email", email)
                .param("passwordHash", passwordHash)
                .param("telefono", telefono, java.sql.Types.VARCHAR)
                .update();
    }

    public record DemoUsuarioRow(
            Long idUsuario,
            String nombreCompleto,
            String rol,
            String email,
            String codigoInstitucional,
            boolean matriculado
    ) {
    }
}
