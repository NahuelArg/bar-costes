# Imagen de la DEMO pública: la misma app con datos inventados y su PostgreSQL dentro.
# La app del bar NO usa este archivo (usa el Dockerfile de la raíz).
#
#   docker build -f demo/Dockerfile -t bar-costes-demo .
#   docker run --rm -p 8080:8080 bar-costes-demo      ->  http://localhost:8080/demo
#
# Base de datos dentro del contenedor: no se haría en producción (se pierde al reiniciar),
# pero aquí es justo lo que se quiere: nada que pagar ni limpiar, y sin conexión posible
# con la base de datos del bar.

FROM node:22-alpine AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
COPY demo/ticket-ejemplo.png public/ticket-ejemplo.png
RUN VITE_DEMO=true npm run build

FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
COPY --from=frontend /app/frontend/dist src/main/resources/static
RUN sh ./mvnw -B -q package -DskipTests

# Mismo PostgreSQL que producción (16); el JRE se copia de la imagen oficial de Temurin.
FROM postgres:16
COPY --from=eclipse-temurin:25-jre /opt/java/openjdk /opt/java/openjdk
COPY --from=backend /app/target/bar-costes-*.jar /app/app.jar
COPY demo/arrancar.sh /app/arrancar.sh
USER postgres
# 512 MB para Java y PostgreSQL juntos: menos memoria para Java que en la app del bar.
ENV SPRING_PROFILES_ACTIVE=prod,demo \
    PATH=/opt/java/openjdk/bin:$PATH \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=40 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["bash", "/app/arrancar.sh"]
