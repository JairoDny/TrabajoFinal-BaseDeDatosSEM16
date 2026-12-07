package pe.edu.canchas.resena;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ResenaRepository {

    private final JdbcClient jdbc;

    public ResenaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<ResenaDto> listarPorReserva(Long idReserva) {
        String sql = """
                SELECT rs.id_resena, rs.id_reserva, rs.id_usuario,
                       u.nombres || ' ' || u.apellidos AS autor,
                       rs.puntuacion, rs.comentario, rs.fecha
                FROM resena rs
                JOIN usuario u ON u.id_usuario = rs.id_usuario
                WHERE rs.id_reserva = :idReserva
                ORDER BY rs.fecha DESC
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .query(ResenaDto.class)
                .list();
    }

    public Optional<ResenaDto> buscarPorReservaYUsuario(Long idReserva, Long idUsuario) {
        String sql = """
                SELECT rs.id_resena, rs.id_reserva, rs.id_usuario,
                       u.nombres || ' ' || u.apellidos AS autor,
                       rs.puntuacion, rs.comentario, rs.fecha
                FROM resena rs
                JOIN usuario u ON u.id_usuario = rs.id_usuario
                WHERE rs.id_reserva = :idReserva AND rs.id_usuario = :idUsuario
                """;
        return jdbc.sql(sql)
                .param("idReserva", idReserva)
                .param("idUsuario", idUsuario)
                .query(ResenaDto.class)
                .optional();
    }

    public void guardar(Long idReserva, Long idUsuario, short puntuacion, String comentario) {
        String sql = """
                INSERT INTO resena (id_reserva, id_usuario, puntuacion, comentario)
                VALUES (:idReserva, :idUsuario, :puntuacion, :comentario)
                """;
        jdbc.sql(sql)
                .param("idReserva", idReserva)
                .param("idUsuario", idUsuario)
                .param("puntuacion", puntuacion)
                .param("comentario", comentario, java.sql.Types.VARCHAR)
                .update();
    }
}
