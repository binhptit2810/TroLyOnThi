FROM eclipse-temurin:21-jdk-jammy AS builder
WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw .mvn/wrapper/maven-wrapper.properties && chmod +x mvnw

COPY src src
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:21-jre-jammy AS runtime
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app app
COPY --from=builder /workspace/target/*.jar app.jar
RUN mkdir /app/keys && chown app:app app.jar /app/keys && chmod 700 /app/keys

USER app
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
