FROM eclipse-temurin:21-jre
WORKDIR /app
COPY build/libs/wangnyeon.jar app.jar
USER ubuntu
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
