FROM eclipse-temurin:21-jdk-jammy

ENV DEBIAN_FRONTEND=noninteractive
ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_SDK_ROOT=/opt/android-sdk
ENV GRADLE_HOME=/opt/gradle/gradle-9.3.1
ENV PATH="${GRADLE_HOME}/bin:${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${PATH}"

RUN apt-get update && apt-get install -y --no-install-recommends \
    curl ca-certificates unzip git python3 make g++ \
  && curl -fsSL https://deb.nodesource.com/setup_20.x | bash - \
  && apt-get install -y --no-install-recommends nodejs \
  && rm -rf /var/lib/apt/lists/*

# Install Gradle 9.3.1
RUN mkdir -p /opt/gradle \
  && curl -fsSL https://services.gradle.org/distributions/gradle-9.3.1-bin.zip -o /tmp/gradle.zip \
  && unzip -q /tmp/gradle.zip -d /opt/gradle \
  && rm -f /tmp/gradle.zip

# Install Android SDK Command-Line Tools & Platforms 35 / 36
RUN mkdir -p "${ANDROID_HOME}/cmdline-tools" \
  && curl -fsSL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o /tmp/cmdline.zip \
  && unzip -q /tmp/cmdline.zip -d "${ANDROID_HOME}/cmdline-tools" \
  && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
  && rm -f /tmp/cmdline.zip \
  && yes | sdkmanager --licenses > /dev/null || true \
  && sdkmanager --install "platform-tools" "platforms;android-35" "build-tools;35.0.0" "platforms;android-36" "build-tools;36.0.0"

WORKDIR /app
COPY package*.json ./
RUN npm install --omit=dev
COPY src ./src

ENV PORT=4000
ENV ARTIFACT_DIR=/app/storage/artifacts
ENV WORKSPACE_ROOT=/tmp/negm-builds
EXPOSE 4000

CMD ["npm", "start"]
