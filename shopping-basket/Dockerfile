# Use a lightweight base image with JDK to compile project
FROM eclipse-temurin:17-jdk-alpine AS builder

RUN apk add --no-cache bash curl
RUN curl -L -o sbt.tgz https://github.com/sbt/sbt/releases/download/v1.9.6/sbt-1.9.6.tgz && \
    tar -xzf sbt.tgz && \
    mv sbt /usr/local/ && \
    ln -s /usr/local/sbt/bin/sbt /usr/local/bin/sbt && \
    rm sbt.tgz


WORKDIR /app
COPY build.sbt .
COPY project/ project/
RUN sbt update

COPY src/ src/
RUN sbt test && sbt assembly

# Use a smaller runtime image for Java Runtime Env
FROM eclipse-temurin:17-jre-alpine


RUN apk add --no-cache bash
WORKDIR /app
# Copy the JAR file from builder stage
COPY --from=builder /app/target/scala-2.13/shopping-basket.jar .

COPY startup.sh .
RUN chmod +x startup.sh
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/health || exit 1


CMD ["./startup.sh"]