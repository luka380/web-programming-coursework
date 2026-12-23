package coursework.blog;

import coursework.blog.models.Comment;
import coursework.blog.models.Post;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import java.sql.SQLException;
import java.util.List;

@Path("/posts")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class PostResource {
    // The forms in the frontend have the same limits.
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_POST_LENGTH = 5_000;
    private static final int MAX_COMMENT_LENGTH = 500;

    private final PostRepository posts;

    PostResource(PostRepository posts) {
        this.posts = posts;
    }

    @GET
    public List<Post> getAll() throws SQLException {
        return posts.findAll();
    }

    @GET
    @Path("/{id}")
    public Post getById(@PathParam("id") int id) throws SQLException {
        return posts.findById(id).orElseThrow(() -> Errors.exception(404, "Post not found"));
    }

    @POST
    public Post create(Post post, @Context ContainerRequestContext request) throws SQLException {
        if (post == null) {
            throw Errors.exception(400, "Title and content are required");
        }
        requireText("Title", post.title, MAX_TITLE_LENGTH);
        requireText("Content", post.content, MAX_POST_LENGTH);
        return posts.create(currentUser(request), post.title, post.content);
    }

    @POST
    @Path("/{id}/comments")
    public Comment addComment(@PathParam("id") int postId, Comment comment, @Context ContainerRequestContext request)
            throws SQLException {
        requireText("Comment", comment == null ? null : comment.content, MAX_COMMENT_LENGTH);
        return posts.addComment(postId, currentUser(request), comment.content)
                .orElseThrow(() -> Errors.exception(404, "Post not found"));
    }

    private static String currentUser(ContainerRequestContext request) {
        return (String) request.getProperty(AuthFilter.USERNAME);
    }

    private static void requireText(String name, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            throw Errors.exception(400, name + " is required");
        }
        if (value.length() > maxLength) {
            throw Errors.exception(400, name + " can have at most " + maxLength + " characters");
        }
        if (value.indexOf('\0') >= 0) {
            throw Errors.exception(400, name + " contains a character that cannot be saved");
        }
    }
}
