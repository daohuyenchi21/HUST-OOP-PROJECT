FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/smartexam-1.0.0.jar app.jar
COPY --from=build /app/target/lib lib
COPY public public
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-cp", "app.jar:lib/*", "com.smartexam.Main"]
