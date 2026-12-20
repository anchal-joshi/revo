# ---- Build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Windows line endings would break the script inside Linux
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
# Tests need a database, so they run in your normal workflow, not in the image build
RUN ./mvnw -q -B -DskipTests package

# ---- Run stage ----
FROM eclipse-temurin:21-jre
RUN useradd --system --create-home revo
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER revo
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-jar", "app.jar"]