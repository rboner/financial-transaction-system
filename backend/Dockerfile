FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q -DskipTests package && cp target/finance-*.jar app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 finance
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
USER finance
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
