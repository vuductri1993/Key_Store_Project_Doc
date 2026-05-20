# Build context = thư mục minikv-lab/ (cha)
FROM eclipse-temurin:21-jdk-alpine AS common-build
WORKDIR /build/kv-common
COPY kv-common/pom.xml .
COPY kv-common/src ./src
RUN apk add --no-cache maven && mvn -B install -DskipTests

FROM eclipse-temurin:21-jdk-alpine AS app-build
WORKDIR /build/kv-gateway
COPY --from=common-build /root/.m2 /root/.m2
COPY kv-gateway/pom.xml .
COPY kv-gateway/src ./src
RUN apk add --no-cache maven && mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=app-build /build/kv-gateway/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
