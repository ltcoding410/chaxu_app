# 多阶段构建：构建阶段 + 运行阶段（镜像更小）
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY backend/pom.xml .
RUN mvn -B dependency:go-offline          # 先拉依赖，利用 Docker 层缓存
COPY backend/src ./src
RUN mvn -B -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
ENV JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
COPY --from=build /app/target/chaxu-api-0.1.0.jar app.jar
EXPOSE 8082
# 健康检查：Docker 内置 HEALTHCHECK，每 30s 一次，3 次失败标记 unhealthy
HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD wget -qO- http://localhost:8082/api/health || exit 1
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
