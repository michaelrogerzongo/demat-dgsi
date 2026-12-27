FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:resolve -DskipTests
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:17-jre
# LibreOffice : remplit et convertit les modèles Word des actes en PDF. Polices équivalentes à Arial, Times, Calibri et Cambria.
RUN apt-get update && apt-get install -y --no-install-recommends curl \
      libreoffice-writer-nogui fonts-liberation fonts-crosextra-carlito fonts-crosextra-caladea \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/demat-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/api/actuator/health || exit 1
ENTRYPOINT ["java","-jar","/app/app.jar"]
