package coursework.blog;

import coursework.blog.models.Comment;
import coursework.blog.models.Post;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class PostRepository {
    private final Database database;

    PostRepository(Database database) {
        this.database = database;
    }

    /** Loads all posts, newest first, using one query for posts and one for all their comments. */
    List<Post> findAll() throws SQLException {
        Map<Integer, Post> posts = new LinkedHashMap<>();
        try (Connection connection = database.connect();
             PreparedStatement postQuery = connection.prepareStatement("SELECT * FROM posts ORDER BY id DESC");
             PreparedStatement commentQuery = connection.prepareStatement("SELECT * FROM comments ORDER BY id")) {
            try (ResultSet rows = postQuery.executeQuery()) {
                while (rows.next()) {
                    Post post = readPost(rows);
                    posts.put(post.id, post);
                }
            }
            try (ResultSet rows = commentQuery.executeQuery()) {
                while (rows.next()) {
                    Comment comment = readComment(rows);
                    Post post = posts.get(comment.postId);
                    if (post != null) {
                        post.comments.add(comment);
                    }
                }
            }
        }
        return new ArrayList<>(posts.values());
    }

    Optional<Post> findById(int id) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement postQuery = connection.prepareStatement("SELECT * FROM posts WHERE id = ?");
             PreparedStatement commentQuery =
                     connection.prepareStatement("SELECT * FROM comments WHERE post_id = ? ORDER BY id")) {
            postQuery.setInt(1, id);
            commentQuery.setInt(1, id);
            Post post;
            try (ResultSet row = postQuery.executeQuery()) {
                if (!row.next()) {
                    return Optional.empty();
                }
                post = readPost(row);
            }
            try (ResultSet rows = commentQuery.executeQuery()) {
                while (rows.next()) {
                    post.comments.add(readComment(rows));
                }
            }
            return Optional.of(post);
        }
    }

    Post create(String author, String title, String content) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO posts (author, title, content) VALUES (?, ?, ?) RETURNING *")) {
            statement.setString(1, author);
            statement.setString(2, title);
            statement.setString(3, content);
            try (ResultSet row = statement.executeQuery()) {
                row.next();
                return readPost(row);
            }
        }
    }

    /** Adds a comment. Returns an empty result if the post does not exist. */
    Optional<Comment> addComment(int postId, String author, String content) throws SQLException {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement("""
                     INSERT INTO comments (post_id, author, content)
                     SELECT id, ?, ? FROM posts WHERE id = ?
                     RETURNING *""")) {
            statement.setString(1, author);
            statement.setString(2, content);
            statement.setInt(3, postId);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Optional.of(readComment(row)) : Optional.empty();
            }
        }
    }

    private static Post readPost(ResultSet row) throws SQLException {
        Post post = new Post();
        post.id = row.getInt("id");
        post.author = row.getString("author");
        post.title = row.getString("title");
        post.content = row.getString("content");
        post.date = row.getTimestamp("date").toInstant().toString();
        return post;
    }

    private static Comment readComment(ResultSet row) throws SQLException {
        Comment comment = new Comment();
        comment.id = row.getInt("id");
        comment.postId = row.getInt("post_id");
        comment.author = row.getString("author");
        comment.content = row.getString("content");
        comment.date = row.getTimestamp("date").toInstant().toString();
        return comment;
    }
}
