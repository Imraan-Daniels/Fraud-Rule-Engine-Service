# ── Stage 1: Build ──────────────────────────────────────────
# Uses a full JDK + Maven image to compile and package the JAR.
# Nothing from this stage reaches the final image except the JAR.
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# Copy Maven wrapper and pom first so dependency downloads are cached
# and only re-run when pom.xml changes, not on every code change.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

RUN chmod +x mvnw && ./mvnw dependency:go-offline -q

# Copy source and build the JAR (skip tests — run them in CI separately)
COPY src/ src/
RUN ./mvnw package -DskipTests -q

# ── Stage 2: Runtime ─────────────────────────────────────────
# Lean JRE-only image — no compiler, no Maven, no source code.
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Run as non-root user for security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

# Copy only the built JAR from the builder stage
COPY --from=builder /build/target/fraud-rule-engine-service-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8081

ENV TZ="Africa/Johannesburg"

ENTRYPOINT ["java", "-jar", "app.jar"]
