# =========================================================================
# Stage 1: Build the executable Spring Boot JAR using JDK 25
# =========================================================================
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# Copy Maven wrapper and pom.xml first so Docker caches downloaded dependencies
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copy source code and build the production JAR (skip tests during image build)
COPY src/ src/
RUN ./mvnw clean package -DskipTests -B

# Isolate the executable Spring Boot fat JAR (ignore any *-plain.jar)
RUN find target -maxdepth 1 -name "*.jar" ! -name "*-plain.jar" -exec cp {} /app/app.jar \;

# =========================================================================
# Stage 2: Lightweight JRE 25 Runtime tuned for Render Free Tier (512 MB RAM)
# =========================================================================
FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=build /app/app.jar app.jar

EXPOSE 8080

# Memory flags keep total JVM footprint (Heap + Metaspace + Stacks) safely under 512 MB:
#   -XX:+UseSerialGC         : Low-overhead garbage collector ideal for single-vCPU free containers
#   -Xmx260m -Xms128m        : Caps heap at 260 MB
#   -XX:MaxMetaspaceSize=120m: Caps class metadata memory
#   -Xss512k                 : Reduces per-thread stack memory
ENTRYPOINT ["java", \
  "-XX:+UseSerialGC", \
  "-Xms128m", \
  "-Xmx260m", \
  "-XX:MaxMetaspaceSize=120m", \
  "-Xss512k", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
