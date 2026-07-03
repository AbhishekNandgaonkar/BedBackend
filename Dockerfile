# ------------------------------------------------------------------
# Bedmast API - Dockerfile
# Render has no native Java runtime, so we deploy this backend as a
# small Docker image instead. Two stages: compile with a full JDK,
# then run on a slim JRE so the final image stays small.
# ------------------------------------------------------------------

# ---- Stage 1: compile ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
COPY lib ./lib
RUN javac -cp "lib/*" -d bin src/*.java

# ---- Stage 2: run ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/bin ./bin
COPY lib ./lib

# Render sets $PORT at runtime; ApiServer.java reads it (falls back to 8088
# for local `docker run`). Configure the database with BEDMAST_DB_URL /
# BEDMAST_DB_USER / BEDMAST_DB_PASSWORD as environment variables in Render's
# dashboard -- do not bake real credentials into this image.
ENV PORT=8088
EXPOSE 8088

CMD ["sh", "-c", "java -cp bin:lib/* ApiServer"]
