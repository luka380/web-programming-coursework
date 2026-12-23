package coursework.blog;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import java.sql.SQLException;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Builds JSON error responses and keeps internal details out of them. */
class Errors implements ExceptionMapper<Exception> {
    /** The SQL standard code for a row that refers to a missing row. */
    private static final String FOREIGN_KEY_VIOLATION = "23503";
    private static final Logger LOGGER = Logger.getLogger(Errors.class.getName());

    static Response response(int status, String message) {
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(Map.of("message", message)).build();
    }

    static WebApplicationException exception(int status, String message) {
        return new WebApplicationException(response(status, message));
    }

    @Override
    public Response toResponse(Exception exception) {
        if (exception instanceof WebApplicationException e) {
            Response response = e.getResponse();
            return response.hasEntity() ? response : withMessage(response);
        }
        if (exception instanceof ProcessingException) {
            return response(400, "Invalid request body");
        }
        if (exception instanceof SQLException e && FOREIGN_KEY_VIOLATION.equals(e.getSQLState())) {
            // Posts and comments refer to their author. The token is still valid, but its user was deleted.
            return response(401, "This account no longer exists");
        }
        LOGGER.log(Level.SEVERE, "Request failed", exception);
        return response(500, "Internal server error");
    }

    /** Errors that Jersey raises itself, such as 404 for an unknown address, have headers but no body. */
    private static Response withMessage(Response response) {
        return Response.fromResponse(response)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("message", response.getStatusInfo().getReasonPhrase()))
                .build();
    }
}
