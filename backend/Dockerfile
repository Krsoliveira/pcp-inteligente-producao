# Imagem da API para o deploy (ADR-0033). Duas etapas: o Maven gera o JAR; a imagem final só tem o JRE e o JAR.
# Gerar localmente: docker build -t pcp-backend ./backend

FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /app
# O Checkstyle roda na fase validate e lê o checkstyle.xml; o pom vem antes do código para reaproveitar o cache das
# dependências quando só o código muda.
COPY pom.xml checkstyle.xml ./
# Coordenadas completas: pelo prefixo, o Maven consulta o Central por vários plugins até achar este.
RUN mvn -B -q org.apache.maven.plugins:maven-dependency-plugin:3.10.0:go-offline
COPY src ./src
# Os testes rodam no CI (mvn -B verify), que precisa do Docker para o Testcontainers; aqui só se empacota.
# O formato também: o Spotless baixaria o formatador nesta etapa, fora do go-offline, e o Maven Central pode responder 429.
RUN mvn -B -q -DskipTests -Dspotless.check.skip package

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
# A imagem base demora dias para ser refeita quando sai correção de pacote do Alpine (ex.: OpenSSL, BusyBox): cada
# build aplica as correções já publicadas, e o scan do CI (Trivy, HIGH/CRITICAL com correção) confirma.
RUN apk upgrade --no-cache
RUN addgroup -S pcp && adduser -S -G pcp pcp
COPY --from=build --chown=pcp:pcp /app/target/pcp-backend-*.jar app.jar
USER pcp
# A JVM usa até 75% da memória do contêiner e encerra no OutOfMemoryError, para a plataforma reiniciar o serviço em
# vez de deixá-lo meio vivo.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
