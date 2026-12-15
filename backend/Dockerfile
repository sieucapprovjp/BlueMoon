# Backend image: build with the Maven Wrapper on JDK 17, run on a JRE 17 as a non-root user.
# Build context is backend/. Tests run in CI (`mvnw verify`), not during the image build.
FROM eclipse-temurin:17-jdk AS build
# The Maven Wrapper downloads the .zip distribution that its pinned SHA-256 describes; without `unzip` it
# falls back to a .tar.gz and the checksum check fails.
RUN apt-get update && apt-get install -y --no-install-recommends unzip && rm -rf /var/lib/apt/lists/*
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN bash ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
COPY src src
RUN bash ./mvnw --batch-mode --no-transfer-progress package -DskipTests

FROM eclipse-temurin:17-jre
RUN useradd --system --uid 10001 --no-create-home bluemoon
WORKDIR /app
COPY --from=build /build/target/bluemoon-backend-*.jar app.jar
# JDBC rejects some host timezone names (for example Asia/Saigon); business dates use Asia/Ho_Chi_Minh.
ENV JAVA_TOOL_OPTIONS="-Duser.timezone=UTC"
USER bluemoon
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
