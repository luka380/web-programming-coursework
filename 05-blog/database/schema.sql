CREATE TABLE users (
    username VARCHAR(32) PRIMARY KEY,
    password_hash VARCHAR(60) NOT NULL
);

CREATE TABLE posts (
    id SERIAL PRIMARY KEY,
    author VARCHAR(32) NOT NULL REFERENCES users(username),
    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    date TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE comments (
    id SERIAL PRIMARY KEY,
    post_id INTEGER NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    author VARCHAR(32) NOT NULL REFERENCES users(username),
    content TEXT NOT NULL,
    date TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX comments_post_id ON comments(post_id);
