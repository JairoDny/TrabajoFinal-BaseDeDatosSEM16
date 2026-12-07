package pe.edu.canchas.comun;

import java.sql.SQLException;

public final class DbErrorUtil {

    private DbErrorUtil() {
    }

    public static String traducir(Throwable ex) {
        SQLException sqlEx = buscarSqlException(ex);
        if (sqlEx == null) {
            return "Ocurrió un error al procesar la operación. Intenta nuevamente.";
        }
        String state = sqlEx.getSQLState();
        if ("23P01".equals(state)) {
            return "Ese horario ya está ocupado";
        }
        if ("P0001".equals(state)) {
            return limpiarMensajePostgres(sqlEx.getMessage());
        }
        if ("23505".equals(state)) {
            return "Ya existe un registro con esos datos (correo, código o participación duplicada).";
        }
        if ("23514".equals(state)) {
            return "Los datos ingresados no cumplen las validaciones permitidas.";
        }
        if ("23503".equals(state)) {
            return "No se encontró alguno de los registros relacionados.";
        }
        return "No se pudo completar la operación en la base de datos.";
    }

    private static SQLException buscarSqlException(Throwable ex) {
        Throwable actual = ex;
        while (actual != null) {
            if (actual instanceof SQLException sqlEx) {
                return sqlEx;
            }
            actual = actual.getCause();
        }
        return null;
    }

    private static String limpiarMensajePostgres(String raw) {
        if (raw == null || raw.isBlank()) {
            return "No se pudo completar la operación.";
        }
        String msg = raw.trim();
        if (msg.startsWith("ERROR:")) {
            msg = msg.substring("ERROR:".length()).trim();
        }
        int idxWhere = msg.indexOf("\n  Where:");
        if (idxWhere >= 0) {
            msg = msg.substring(0, idxWhere).trim();
        }
        int idxDonde = msg.indexOf("\n  Dónde:");
        if (idxDonde >= 0) {
            msg = msg.substring(0, idxDonde).trim();
        }
        int idxLine = msg.indexOf('\n');
        if (idxLine >= 0) {
            msg = msg.substring(0, idxLine).trim();
        }
        return msg;
    }
}
