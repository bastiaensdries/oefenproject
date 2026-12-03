# ---- build stage -------------------------------------------------------------------
# The JDK is only needed to compile; it never reaches the final image (729 MB vs 462 MB).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy the build files before the sources: Docker caches this layer, so a code change
# later does not trigger a new dependency download.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# chmod because the executable bit of mvnw is not preserved on a Windows checkout.
RUN chmod +x mvnw && ./mvnw -B -ntp -DskipTests dependency:go-offline

COPY src/ src/
# -DskipTests skips running the tests, not compiling them. They run in the GitHub Actions
# pipeline (step 6): Testcontainers cannot start Docker inside a docker build.
RUN ./mvnw -B -ntp -DskipTests package

# ---- runtime stage -----------------------------------------------------------------
FROM eclipse-temurin:21-jre
# Never run as root: a dedicated system user owns the jar and the working directory.
RUN groupadd --system app && useradd --system --gid app --create-home --home-dir /app app
WORKDIR /app
# target/*.jar matches only the executable jar; the .jar.original file does not end in .jar.
COPY --from=build --chown=app:app /workspace/target/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
