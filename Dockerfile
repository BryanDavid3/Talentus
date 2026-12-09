FROM node:22-bookworm-slim

ENV DEBIAN_FRONTEND=noninteractive

# Java 17 is sufficient for the project's source syntax and runs the backend.
RUN apt-get update \
    && apt-get install -y --no-install-recommends openjdk-17-jdk-headless \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Keep the existing Yarn 1 workflow used by the project.
RUN npm install --global yarn@1.22.22

COPY package.json ./
RUN yarn install --non-interactive

COPY . .

# Download the JDBC driver and compile the Java backend during image build.
RUN node scripts/baixar-libs.js
RUN yarn build

EXPOSE 8080

# Railway provides PORT at runtime. Java Config reads TALENTUS_SERVER_PORT.
CMD ["sh", "-c", "export TALENTUS_SERVER_PORT=\"$PORT\"; exec npm start"]
