# Dockerfile para desplegar el backend Spring Boot en Render (runtime Docker)
# Va en la raíz del repo inventario-ferreteria, junto al pom.xml.
# Render no ofrece Java como runtime nativo: con este archivo despliega igual.
# CORREGIDO el 1 dic: el -D va ANTES de -jar y el puerto lee la variable PORT de Render.
# Verificado contra el pom.xml real: java.version 21, artefacto inventario 0.0.1-SNAPSHOT.

# Etapa 1: compilar con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B clean package -DskipTests

# Etapa 2: ejecutar solo con el JRE
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/inventario-0.0.1-SNAPSHOT.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# Render asigna el puerto en PORT (por defecto 10000). Sin esto: "no open ports detected".
CMD ["sh", "-c", "java -Dserver.port=${PORT:-8080} -jar app.jar"]
