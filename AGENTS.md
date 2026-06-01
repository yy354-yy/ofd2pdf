# Repository Guidelines

## Project Structure & Module Organization

This is a Spring Boot 2.7 Java service for OFD/PDF/image/text conversion. Main code is under `src/main/java/com/example/ofd`:

- `OfdConverterApplication.java` starts the web service.
- `OfdConvertCli.java` provides command-line conversion entry points.
- `web/` contains controllers and exception handling.
- `service/` contains conversion logic and result cleanup.

Runtime configuration is in `src/main/resources/application.properties`; the web UI template is `src/main/resources/templates/index.html`. Root-level scripts and deployment assets include `build.sh`, `start.sh`, `stop.sh`, `deploy-start.sh`, `Dockerfile`, `Dockerfile.runtime`, and `docker-compose.yml`. Do not commit generated `target/`, `logs/`, or `runtime/` files.

## Build, Test, and Development Commands

- `mvn clean package` builds the executable jar and runs tests if present.
- `./build.sh` creates `target/ofd-converter-service.jar` with `-DskipTests` and prepares runtime directories.
- `./start.sh` starts the built jar in the background and writes logs under `logs/`.
- `./stop.sh` stops the background service using the PID file in `runtime/`.
- `./deploy-start.sh` rebuilds, restarts the service, and performs a health check.
- `docker compose up -d --build` builds and runs the containerized service.
- `curl http://127.0.0.1:5006/api/v1/health` verifies the local service.

## Coding Style & Naming Conventions

Use Java 8-compatible code. Follow the existing style: four-space indentation, constructor injection, controller/service separation, and explicit `Path`-based file handling. Class names use `PascalCase`, methods and fields use `camelCase`, constants use `UPPER_SNAKE_CASE`, and REST routes stay under `/api/v1`. Keep conversion behavior in `ConversionService`; controllers should validate request shape and stream responses.

## Testing Guidelines

No test tree is currently present. Add tests under `src/test/java` using Maven/Spring Boot conventions when changing behavior. Prefer unit tests for filename validation, parameter clamping, cleanup, and error handling; use integration tests for endpoints and streaming responses. Name tests after the unit under test, for example `ConversionServiceTest` or `ConvertControllerTest`. Run `mvn test` before opening a pull request.

## Commit & Pull Request Guidelines

Git history uses short, imperative commit subjects such as `Add one-click background startup script`. Keep commits focused and describe the user-visible change. Pull requests should include a concise summary, test results or an explanation if tests were not run, linked issues when available, and screenshots or sample `curl` output for UI/API changes.

## Security & Configuration Tips

Configure deployments with environment variables: `PORT`, `HOST`, `WORK_DIR`, `MAX_FILE_SIZE`, and `MAX_REQUEST_SIZE`. Keep uploaded and converted documents in the configured work directory, avoid logging file contents, and clean up temporary task directories after streaming results.
