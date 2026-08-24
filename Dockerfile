FROM maven:3.9.16-eclipse-temurin-25-noble

RUN apt-get update \
    && apt-get install -y tesseract-ocr tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

ENV TESSERACT_PATH=/usr/bin/tesseract
ENV TESSDATA_PATH=/usr/share/tesseract-ocr/5/tessdata
ENV PORT=10000

EXPOSE 10000

CMD ["sh", "-c", "java -jar target/*.jar --server.port=${PORT}"]