# Deploying the EcoPulse backend (Docker / Railway)

The backend runs in two ways:

| Where | Profile | How it is selected | Config files used |
|---|---|---|---|
| Laptop (`mvn spring-boot:run`, IDE) | `local` | `spring.profiles.active: local` in `application.yml` (the default) | `application.yml` + `application-local.yml` (git-ignored) |
| Docker / Railway | `prod` | environment variable `SPRING_PROFILES_ACTIVE=prod` (set in the Dockerfile) | `application.yml` + `application-prod.yml` |

An environment variable always wins over `application.yml`, so `SPRING_PROFILES_ACTIVE=prod` replaces `local`
completely: `application-local.yml` is not loaded in prod (and `.dockerignore` keeps it out of the image anyway).
Nothing changes for laptop runs.

## Environment variables (prod profile)

No real values belong in this file or in Git. Set them in Railway (or with `-e` on `docker run`).

| Name | Required | Example format | What it is |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | already set in the image | `prod` | Selects `application-prod.yml`. |
| `DB_URL` | yes | `jdbc:mysql://HOST:PORT/DBNAME?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true` | Full JDBC URL of the MySQL 8.4 database. Startup fails if it is missing. |
| `DB_USER` | yes | `ecopulse_app` / `root` | Database user. |
| `DB_PASSWORD` | yes | (secret) | Database password. |
| `PORT` | no (Railway sets it) | `8080` | HTTP port. Default `8080`. |
| `PHOTO_DIR` | no | `/data/photos` | Folder for report photos. Default `uploads/photos`, i.e. `/app/uploads/photos` in the container. Must be on a volume to survive redeploys. |
| `JAVA_TOOL_OPTIONS` | no | `-XX:MaxRAMPercentage=75 ...` | JVM flags. The image sets defaults for a 512 MB container; setting this replaces all of them. |

### JDBC URL options

`DB_URL` is used exactly as given, so append the driver options after `?`, joined with `&`:

- `serverTimezone=UTC`: the driver talks to MySQL in UTC. (Hibernate also writes timestamps in UTC through
  `hibernate.jdbc.time_zone=UTC` in `application.yml`, so the two agree.)
- `useSSL=false&allowPublicKeyRetrieval=true`: needed on Railway's private network, where the connection is not TLS;
  MySQL 8.4 uses `caching_sha2_password`, which then needs public key retrieval. If you connect over the public
  internet instead, use `sslMode=REQUIRED` and drop these two.

No Hibernate dialect is configured: Hibernate 6 reads the server version from the connection and picks `MySQLDialect`
for MySQL 8.4 itself.

## What the app writes to disk

Only the report photo folder (`PHOTO_DIR`). Logs go to standard output (Railway collects them). Tomcat also uses the
JVM temp folder (`/tmp`) for in-flight multipart uploads; that is scratch space and does not need a volume.

## Test the image locally

Docker must be installed. From the repo root:

```sh
docker build -t ecopulse-backend backend
```

Run it against the MySQL on your laptop (`host.docker.internal` is the host machine as seen from the container on
Docker Desktop for Windows/Mac). Your password goes in on the command line only, never in a file in the repo:

```sh
docker run --rm -p 8080:8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/ecopulse?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true" \
  -e DB_USER=ecopulse_app \
  -e DB_PASSWORD="<your local password>" \
  -e PHOTO_DIR=/data/photos \
  -v ecopulse-photos:/data/photos \
  ecopulse-backend
```

On PowerShell, put the command on one line or replace each trailing `\` with a backtick.

Then open http://localhost:8080/api/v1/stations (should return the station list) and
http://localhost:8080/swagger-ui.html.

If MySQL refuses the connection, the `ecopulse_app` user may be limited to `'ecopulse_app'@'localhost'`; connections
from Docker arrive from another address. Use a user allowed from `%` for this test.

## Railway

1. **Project and database.** Create a new project. Add **Database → MySQL**. Railway creates the service with the
   variables `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD`.
2. **Backend service.** Add **GitHub Repo** and pick this repository. In the service **Settings**:
   - **Root Directory**: `backend` (Railway then finds `backend/Dockerfile` and builds with it).
   - **Branch**: the branch to deploy (e.g. `main`).
3. **Variables** (backend service → Variables). Use Railway references so no password is typed by hand:

   ```
   DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?serverTimezone=UTC&useSSL=false&allowPublicKeyRetrieval=true
   DB_USER=${{MySQL.MYSQLUSER}}
   DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
   PHOTO_DIR=/data/photos
   ```

   (`MySQL` is the name of the database service; adjust if you renamed it.) `SPRING_PROFILES_ACTIVE=prod` is already
   set by the Dockerfile and `PORT` is set by Railway.
4. **Volume.** Backend service → right-click / **Attach Volume**, mount path `/data/photos` (the same path as
   `PHOTO_DIR`). Without a volume, photos are lost on every redeploy.
5. **Public domain.** Backend service → Settings → Networking → **Generate Domain**. Railway serves it over HTTPS
   and forwards to the app's `PORT`. Use `https://<generated-domain>/api/v1/` as the base URL in the Android app.
6. **Health check.** Backend service → Settings → Deploy → **Healthcheck Path**: `/api/v1/stations`. It answers
   200 only once the app has started, Flyway has migrated, and the database is reachable.
7. **Deploy.** On the first start Flyway creates the schema and seed data (V1 to V6) in the empty Railway database.
   Check the deploy logs for `Successfully applied` and `Started EcoPulseApplication`.

Memory: the image is tuned for a 512 MB container (heap up to 75% of it). If Railway's limit is different, the heap
follows it automatically.
