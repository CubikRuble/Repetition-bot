FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package dependency:copy-dependencies -DoutputDirectory=target/lib

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/target/FirstBot-1.0-SNAPSHOT.jar app.jar
COPY --from=build /build/target/lib lib
CMD ["java", "-cp", "app.jar:lib/*", "org.example.Main"]
