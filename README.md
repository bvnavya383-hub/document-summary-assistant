# Document Summary Assistant

Document Summary Assistant is a web application that allows users to upload documents and generate concise summaries, key points, and improvement suggestions.

## Features

- Upload PDF, PPT, PPTX, TXT, JPG, JPEG, and PNG files
- File picker support
- Drag-and-drop file upload
- PDF, PPT, PPTX, and TXT text extraction using Apache Tika
- OCR for image/scanned documents using Tesseract
- Short, Medium, and Long summary options
- Key points extraction
- Improvement suggestions
- Loading indicator during document processing
- Error handling for unsupported or unreadable files
- Responsive interface for desktop and mobile devices

## Technology Stack

### Backend
- Java
- Spring Boot
- Apache Tika
- Tesseract OCR

### Frontend
- HTML
- CSS
- JavaScript

### Build Tool
- Maven

## How It Works

1. The user selects or drops a document into the upload area.
2. The Spring Boot backend receives the uploaded file.
3. PDF, PPT, PPTX, and TXT files are processed using Apache Tika.
4. Images and scanned documents are processed using Tesseract OCR.
5. The extracted text is cleaned and analyzed.
6. The application generates a summary based on the selected length.
7. Key points and improvement suggestions are displayed to the user.

## Project Structure

```text
documentsummaryassistant/
├── .mvn/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/documentsummaryassistant/
│   │   │       ├── DocumentController.java
│   │   │       └── DocumentsummaryassistantApplication.java
│   │   └── resources/
│   │       ├── application.properties
│   │       └── static/
│   │           └── index.html
│   └── test/
├── .gitignore
├── .gitattributes
├── mvnw
├── mvnw.cmd
├── pom.xml
└── README.md