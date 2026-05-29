FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -q -DskipTests dependency:go-offline

COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app

ENV PORT=5006 \
    HOST=0.0.0.0 \
    WORK_DIR=/data/java-work \
    MAX_FILE_SIZE=100MB \
    MAX_REQUEST_SIZE=100MB \
    JAVA_OPTS=""

RUN mkdir -p /data/java-work
COPY --from=build /app/target/ofd-converter-service.jar /app/ofd-converter-service.jar

EXPOSE 5006
VOLUME ["/data"]

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/ofd-converter-service.jar"]
