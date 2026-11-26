# Spring Boot 서버 컨테이너 이미지. AWS EC2 배포(deploy/)와 별개로, Fly.io 같은 컨테이너 호스팅에 올릴 때 쓴다.
#
# 2단계로 나눈다.
#   1) build: JDK와 Gradle로 실행 가능한 jar를 만든다.
#   2) runtime: JRE와 jar만 담는다. 소스, Gradle, 컴파일러는 최종 이미지에 들어가지 않는다.
#
# 비밀 값(JWT_SECRET, DB 비밀번호, Vertex 키 등)은 이미지에 넣지 않는다. 실행할 때 호스팅의 secrets로 환경 변수를 넣는다.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 의존성 내려받기를 소스와 나눠서, 소스만 바뀌면 이 단계는 캐시를 쓴다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon -q > /dev/null

# jar에 행동요령 원문을 넣기 위해 복사한다.
COPY data/action-guides data/action-guides
COPY src src
# 테스트는 CI(GitHub Actions)가 돌린다. Testcontainers가 Docker를 써야 해서 이미지 빌드 안에서는 돌리지 않는다.
RUN ./gradlew bootJar --no-daemon -q \
    && find build/libs -name '*.jar' ! -name '*-plain.jar' -exec cp {} app.jar \;

FROM eclipse-temurin:21-jre
WORKDIR /app

# root가 아닌 전용 사용자로 실행한다.
RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build --chown=app:app /workspace/app.jar app.jar
USER app

EXPOSE 8080

# deploy/run.sh와 같은 메모리 설정. 메모리가 모자라면 멈춰 있지 않고 종료해서 호스팅이 다시 띄운다.
ENTRYPOINT ["java", "-Xms256m", "-Xmx512m", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
