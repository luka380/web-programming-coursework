package coursework.blog;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;

/** Refuses large requests before their body is read into memory. */
@Priority(Priorities.AUTHENTICATION - 1)
class BodyFilter implements ContainerRequestFilter {
    private static final int MAX_BYTES = 64 * 1024;

    @Override
    public void filter(ContainerRequestContext request) {
        if (request.getLength() > MAX_BYTES) {
            request.abortWith(Errors.response(413, "The request can have at most " + MAX_BYTES + " bytes"));
        } else if (request.getHeaderString("Transfer-Encoding") != null) {
            // The size of a chunked body is not known in advance.
            request.abortWith(Errors.response(411, "Content-Length is required"));
        }
    }
}
