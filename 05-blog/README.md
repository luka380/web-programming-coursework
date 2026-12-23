# Blog

A small blog where logged-in users write posts and comment on them.

- **Backend**: REST API in Java with Jersey, running on an embedded Grizzly server. Data is stored in PostgreSQL through JDBC.
- **Frontend**: React and TypeScript, built with Vite. The backend serves the built files.
- **Login**: passwords are hashed with bcrypt. After login, the API expects a signed token (JWT) that is valid for 24 hours.

## Run

1. Create the settings file and fill in the empty values:

   ```bash
   cp .env.example .env
   set -a; source .env; set +a
   ```

2. Start the database. The tables are created on the first start.

   ```bash
   docker compose up -d
   ```

   The database uses PostgreSQL 18, which cannot read a volume created by PostgreSQL 17. If you ran
   this project before, remove the old volume first with `docker compose down -v`. This deletes its data.

3. Build the frontend:

   ```bash
   (cd frontend && npm ci && npm run build)
   ```

4. Create a user. There is no sign-up page, so this tool asks for a password and saves its hash.

   ```bash
   cd backend
   mvn -q compile exec:java -Dexec.mainClass=coursework.blog.CreateUser -Dexec.args="ana"
   ```

5. Start the backend and open <http://localhost:8080/>:

   ```bash
   mvn -q compile exec:java
   ```

For frontend development, keep the backend on port 8080 and run `npm run dev` in `frontend`. It forwards API calls to the backend. Run the backend tests with `mvn test`.

## Settings

| Variable | Required | Meaning |
| --- | --- | --- |
| `DB_URL` | Yes | JDBC address of the database |
| `DB_USER` | Yes | Database user |
| `DB_PASSWORD` | Yes | Database password |
| `JWT_SECRET` | Yes | Signs login tokens, at least 32 bytes. Generate one with `openssl rand -hex 32`. |
| `PORT` | No | Backend port, 8080 by default |
| `DB_PORT` | No | Port that Docker opens for the database, 5432 by default. If you change it, change `DB_URL` too. |

The backend does not start if a required value is missing.

## API

All requests except login need the header `Authorization: Bearer <token>`.

| Request | Result |
| --- | --- |
| `POST /api/login` | A token for `{"username": "...", "password": "..."}` |
| `GET /api/posts` | All posts with their comments, newest first |
| `GET /api/posts/{id}` | One post with its comments |
| `POST /api/posts` | Creates a post from `{"title": "...", "content": "..."}` |
| `POST /api/posts/{id}/comments` | Adds a comment from `{"content": "..."}` |
