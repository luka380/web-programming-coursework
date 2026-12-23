package coursework.blog;

import coursework.blog.models.Credentials;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.sql.SQLException;
import java.util.Map;

@Path("/login")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {
    private final UserRepository users;
    private final Tokens tokens;

    AuthResource(UserRepository users, Tokens tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @POST
    public Map<String, String> login(Credentials credentials) throws SQLException {
        if (credentials == null || credentials.username == null || credentials.password == null) {
            throw Errors.exception(400, "Username and password are required");
        }
        // Only valid names are looked up. PostgreSQL cannot even compare some other strings.
        String hash = UserRepository.isValidUsername(credentials.username)
                ? users.findPasswordHash(credentials.username)
                : null;
        if (!Passwords.matches(credentials.password, hash)) {
            throw Errors.exception(401, "Invalid credentials");
        }
        return Map.of("token", tokens.create(credentials.username));
    }
}
