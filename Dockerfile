# Baut TimeCraft und startet es. Auf dem Rechner ist nur Docker noetig, siehe INSTALLATION.md.
FROM maven:3.9-eclipse-temurin-21 AS bauen
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -Pproduction -DskipTests package

FROM eclipse-temurin:21-jre
COPY --from=bauen /app/target/*.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.language=de", "-Duser.country=DE", "-jar", "/app.jar"]
