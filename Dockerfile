FROM eclipse-temurin:21-jre
WORKDIR /app
COPY build/libs/cms-service.jar application.jar
USER 1001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
