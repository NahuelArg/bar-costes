# Imagen para publicar la app (Render). Multi-stage build (construcción en varias etapas):
# las herramientas de compilación (Node, JDK, Maven) no acaban en la imagen final.

# 1) Frontend React -> archivos estáticos (frontend/dist)
FROM node:22-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Backend Spring Boot -> jar, con el frontend dentro (classpath:/static)
FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
# Las dependencias se descargan en una capa aparte: si solo cambia el código, se reutilizan.
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
COPY --from=frontend /app/frontend/dist src/main/resources/static
# Los tests ya pasan en CI (GitHub Actions) con su PostgreSQL; aquí no hay base de datos.
RUN sh ./mvnw -B -q package -DskipTests

# 3) Imagen final: solo el JRE y el jar
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=backend /app/target/bar-costes-*.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
