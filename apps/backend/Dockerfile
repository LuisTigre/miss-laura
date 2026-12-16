# Build stage
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# Run stage
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Small-memory JVM, same tuning as Personal Finance v2.
ENV JAVA_OPTS="-Xms128m -Xmx512m -XX:+UseSerialGC -Xss256k -XX:MaxMetaspaceSize=128m -Djava.net.preferIPv4Stack=true"

EXPOSE 8081
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
