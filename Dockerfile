FROM maven:3.10.2-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/streetwear-backend-0.0.1-SNAPSHOT.jar ./app.jar
ENV JAVA_TOOL_OPTIONS="-Xms32m -Xmx256m"
USER 10001:10001
EXPOSE 10000
ENTRYPOINT ["sh","-ec",": \"${CAOS_DB_CONNECTION:?Falta la conexion de PostgreSQL}\"; export CAOS_DB_URL=\"jdbc:postgresql://${CAOS_DB_CONNECTION##*@}\"; exec java -Dserver.port=\"${PORT:-10000}\" -jar /app/app.jar"]
