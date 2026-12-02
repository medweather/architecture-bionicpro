# syntax=docker/dockerfile:1.7
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build
COPY yandex-provider/pom.xml ./pom.xml
COPY yandex-provider/src ./src
RUN mvn -q -DskipTests package

FROM quay.io/keycloak/keycloak:26.0

COPY --from=build /build/target/*.jar /opt/keycloak/providers/
RUN /opt/keycloak/bin/kc.sh build
