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
    private static final int MAX_TITLE_LENGTH = 100;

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
        if (post == null || isBlank(post.title) || isBlank(post.content)) {
            throw Errors.exception(400, "Title and content are required");
        }
        if (post.title.length() > MAX_TITLE_LENGTH) {
            throw Errors.exception(400, "Title can have at most " + MAX_TITLE_LENGTH + " characters");
        }
        return posts.create(currentUser(request), post.title, post.content);
    }

    @POST
    @Path("/{id}/comments")
    public Comment addComment(@PathParam("id") int postId, Comment comment, @Context ContainerRequestContext request)
            throws SQLException {
        if (comment == null || isBlank(comment.content)) {
            throw Errors.exception(400, "Comment is required");
        }
        return posts.addComment(postId, currentUser(request), comment.content)
                .orElseThrow(() -> Errors.exception(404, "Post not found"));
    }

    private static String currentUser(ContainerRequestContext request) {
        return (String) request.getProperty(AuthFilter.USERNAME);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
