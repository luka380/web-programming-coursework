package coursework.blog;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Refuses large bodies and reads the others completely. Without this, Grizzly waits 30 seconds for more data
 * when a client that offers HTTP/2 sends JSON that ends too early.
 */
@Priority(Priorities.AUTHENTICATION - 1)
class BodyFilter implements ContainerRequestFilter {
    private static final int MAX_BYTES = 64 * 1024;

    @Override
    public void filter(ContainerRequestContext request) throws IOException {
        int length = request.getLength();
        if (length > MAX_BYTES) {
            request.abortWith(Errors.response(413, "The request can have at most " + MAX_BYTES + " bytes"));
        } else if (request.getHeaderString("Transfer-Encoding") != null) {
            // The size of a chunked body is not known in advance.
            request.abortWith(Errors.response(411, "Content-Length is required"));
        } else {
            byte[] body = request.getEntityStream().readNBytes(Math.max(length, 0));
            request.setEntityStream(new ByteArrayInputStream(body));
        }
    }
}
