# ---- Stage 1: Build JAR with Maven & Java 21 ----
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

# ---- Stage 2: Minimal Java 21 runtime (fits within 512 MB RAM) ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S bhidu && adduser -S bhidu -G bhidu
COPY --from=build /app/target/bhidu-*.jar /app/app.jar
RUN chown bhidu:bhidu /app/app.jar
USER bhidu

ENV PORT=8080
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:+UseSerialGC -Xms64m -Xmx280m -XX:MaxMetaspaceSize=128m -Xss512k"

EXPOSE 8080

# Bind to 0.0.0.0 and Render's dynamic PORT; exec keeps java as PID 1 for graceful SIGTERM.
ENTRYPOINT ["sh", "-c", "exec java -Dserver.address=0.0.0.0 -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
