FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/campx-backend-1.0.0.jar app.jar
ENV HOST=0.0.0.0
EXPOSE 5000
ENTRYPOINT ["java", "-jar", "app.jar"]
