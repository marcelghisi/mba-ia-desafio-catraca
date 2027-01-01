# ---- frontend ----
FROM node:24-alpine AS frontend
WORKDIR /src/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./

FROM frontend AS frontend-build
RUN npm run build

# ---- backend ----
FROM maven:3-eclipse-temurin-25 AS backend-deps
WORKDIR /src/backend
COPY backend/pom.xml ./
# A throwaway project goes through the whole build once: this downloads every dependency and plugin,
# so the layer is reused until pom.xml changes and the next stages run offline.
RUN mkdir -p src/main/java src/test/java \
    && echo 'public class Warmup { public static void main(String[] a) {} }' > src/main/java/Warmup.java \
    && echo 'class WarmupTest { @org.junit.jupiter.api.Test void warmup() {} }' > src/test/java/WarmupTest.java \
    && mvn -B -ntp -q package \
    && rm -rf src target

FROM backend-deps AS backend
COPY backend/ ./

# Tests run in ./scripts/gates.sh, which needs a database; here they are not even compiled.
FROM backend AS backend-build
COPY --from=frontend-build /src/frontend/dist/catraca/browser/ src/main/resources/static/
RUN mvn -B -ntp -q -o package -Dmaven.test.skip=true

# ---- gates: run by compose.gates.yaml ----
FROM frontend AS frontend-gates
WORKDIR /src/tools/api-types
COPY tools/api-types/package.json tools/api-types/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY tools/api-types/ ./
COPY api/ /src/api/
WORKDIR /src/frontend
ENV CI=1

FROM backend AS backend-gates
COPY api/ /src/api/
CMD ["mvn", "-B", "-ntp", "-o", "test"]

# ---- product ----
FROM eclipse-temurin:25-jre-alpine AS product
RUN addgroup -S catraca && adduser -S catraca -G catraca
WORKDIR /app
COPY --from=backend-build /src/backend/target/catraca.jar ./
USER catraca
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx256m", "-jar", "catraca.jar"]
