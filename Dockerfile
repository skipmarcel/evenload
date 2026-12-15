# The whole app in one image: the screen is built first, then packed into the Java server, which serves both.
FROM node:24-alpine AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/ ./
RUN npm run build

FROM eclipse-temurin:21-jdk AS api
WORKDIR /api
COPY api/.mvn .mvn
COPY api/mvnw api/pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY api/src src
COPY --from=web /web/dist src/main/resources/static
RUN ./mvnw -q package -DskipTests && java -Djarmode=tools -jar target/api-0.0.1-SNAPSHOT.jar extract --destination /app

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /app ./
# A practice start that saves the loaded classes, so real starts are quicker.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -jar api-0.0.1-SNAPSHOT.jar
EXPOSE 80
CMD ["sh", "-c", "exec java -XX:SharedArchiveFile=app.jsa -XX:TieredStopAtLevel=1 -Dserver.port=${PORT:-80} -jar api-0.0.1-SNAPSHOT.jar"]
