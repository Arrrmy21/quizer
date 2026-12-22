FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# The execute bit may be lost on checkouts where git does not track file modes.
RUN chmod +x mvnw
RUN ./mvnw -q -B dependency:go-offline
COPY src src
# Tests need Docker (Testcontainers) and run outside the image build.
RUN ./mvnw -q -B package -DskipTests -Dspotless.check.skip=true

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /app/target/backend-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
