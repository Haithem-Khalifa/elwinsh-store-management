# =========================================================================
# Stage 1: Build the executable Spring Boot JAR (Maven + JDK 25 pre-installed)
# =========================================================================
FROM maven:3-eclipse-temurin-25-noble AS build
WORKDIR /app

# Copy pom.xml first so Docker caches downloaded dependencies
COPY pom.xml ./
RUN mvn dependency:go-offline -B

# Copy source code and build the production JAR (skip tests during image build)
COPY src/ src/
RUN mvn clean package -DskipTests -B

# Isolate the executable Spring Boot fat JAR (ignore any *-plain.jar)
RUN find target -maxdepth 1 -name "*.jar" ! -name "*-plain.jar" -exec cp {} /app/app.jar \;

# =========================================================================
# Stage 2: Lightweight JRE 25 Runtime tuned for 512 MB RAM containers
# =========================================================================
FROM eclipse-temurin:25-jre-noble
WORKDIR /app

COPY --from=build /app/app.jar app.jar

EXPOSE 8080

# Memory flags keep total JVM footprint (Heap + Metaspace + Stacks) safely under 512 MB
ENTRYPOINT ["java", \
  "-XX:+UseSerialGC", \
  "-Xms128m", \
  "-Xmx260m", \
  "-XX:MaxMetaspaceSize=120m", \
  "-Xss512k", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
