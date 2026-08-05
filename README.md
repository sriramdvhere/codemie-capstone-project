# My Todo App

A simple RESTful Todo application built with Spring Boot, Spring Data JPA, and an in-memory H2 database.

## Tech Stack

- Java 17
- Spring Boot 3.4.1
  - Spring Web
  - Spring Data JPA
- H2 Database (in-memory, runtime)
- Maven

## Prerequisites

- JDK 17+
- Maven (or use the included `mvnw` / `mvnw.cmd` wrapper)
- Docker (optional, for containerized run)

## Getting Started

### Run locally with Maven

```bash
./mvnw spring-boot:run
```

On Windows:

```bash
mvnw.cmd spring-boot:run
```

The application starts on `http://localhost:8080`.

### Build the jar

```bash
./mvnw clean package
java -jar target/my.todo.app-0.0.1-SNAPSHOT.jar
```

### Run with Docker

```bash
docker build -t my-todo-app .
docker run -p 8080:8080 my-todo-app
```

## Database

Uses an in-memory H2 database (data is reset on each restart).

- JDBC URL: `jdbc:h2:mem:testdb`
- Username: `sriram`
- Password: `password`
- H2 Console: `http://localhost:8080/h2-console`

## API Endpoints

Base path: `/api/todos`

| Method | Endpoint                    | Description             |
|--------|------------------------------|--------------------------|
| GET    | `/api/todos`                 | Get all todos            |
| POST   | `/api/todos`                 | Create a new todo         |
| DELETE | `/api/todos/{id}`            | Delete a todo by id       |
| PUT    | `/api/todos/{id}/completed`  | Mark a todo as completed  |

### Todo Model

```json
{
  "id": 1,
  "title": "Buy groceries",
  "completed": false
}
```

## Project Structure

```
src/main/java/com/sriram/my/todo/app/
├── controller/   # REST controllers
├── model/        # JPA entities
├── repository/   # Spring Data JPA repositories
└── service/      # Business logic
```

## Testing

```bash
./mvnw test
```
