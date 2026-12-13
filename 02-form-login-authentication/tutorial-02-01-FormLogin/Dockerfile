# Build the jar on your machine first:  ./mvnw package
# The image only holds the JRE and that jar, and runs it as a non-root user.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 spring && mkdir /app/data && chown spring /app/data
COPY target/*.jar app.jar
USER spring
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
