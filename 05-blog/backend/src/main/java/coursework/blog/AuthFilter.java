package coursework.blog;

import com.auth0.jwt.exceptions.JWTVerificationException;
import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;

/** Requires a valid token for every API call except login. */
@Priority(Priorities.AUTHENTICATION)
class AuthFilter implements ContainerRequestFilter {
    static final String USERNAME = "username";
    private static final String BEARER = "Bearer ";

    private final Tokens tokens;

    AuthFilter(Tokens tokens) {
        this.tokens = tokens;
    }

    @Override
    public void filter(ContainerRequestContext request) {
        if (request.getUriInfo().getPath().equals("login")) {
            return;
        }
        String header = request.getHeaderString("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            request.abortWith(Errors.response(401, "Login required"));
            return;
        }
        try {
            request.setProperty(USERNAME, tokens.verifyAndGetUsername(header.substring(BEARER.length())));
        } catch (JWTVerificationException e) {
            request.abortWith(Errors.response(401, "Session is invalid or has expired"));
        }
    }
}
