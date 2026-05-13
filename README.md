# Система управления банковскими картами

REST API для управления банковскими картами на Java 17 с использованием Spring Boot 3, JWT аутентификации, PostgreSQL и Liquibase.

## Функциональность

**Администратор:**
- Создание, блокировка, активация и удаление карт
- Управление пользователями (активация/деактивация, удаление)
- Просмотр всех карт с пагинацией и фильтрацией по статусу

**Пользователь:**
- Просмотр своих карт с пагинацией и фильтрацией по статусу
- Запрос на блокировку карты
- Переводы между своими картами
- Проверка баланса карты

**Безопасность:**
- Шифрование номеров карт алгоритмом AES/CBC с случайным IV
- JWT токены для stateless аутентификации
- Хеширование паролей через BCrypt
- Маскировка номеров карт в API ответах (`**** **** **** 1234`)

## Быстрый запуск

### Через Docker Compose (рекомендуется)

```bash
git clone <url-репозитория>
cd bank-card-system
docker-compose up --build
```

API будет доступен по адресу http://localhost:8080
Swagger UI: http://localhost:8080/swagger-ui.html

### Локальная разработка

**Требования:**
- Java 17+
- Maven 3.8+
- PostgreSQL 14+

**Настройка базы данных:**

```sql
CREATE DATABASE bankdb;
CREATE USER bankuser WITH PASSWORD 'bankpass';
GRANT ALL PRIVILEGES ON DATABASE bankdb TO bankuser;
```

**Переменные окружения:**

```bash
export DB_URL=jdbc:postgresql://localhost:5432/bankdb
export DB_USERNAME=bankuser
export DB_PASSWORD=bankpass
export JWT_SECRET=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970
export ENCRYPTION_KEY=mySecretEncKey16
```

**Запуск:**

```bash
mvn spring-boot:run
```

Liquibase автоматически создаст таблицы и заполнит их тестовыми данными.

## Тестовые аккаунты

| Логин  | Пароль    | Роль  |
|--------|-----------|-------|
| admin  | admin123  | ADMIN |
| user1  | user123   | USER  |

## API

### Аутентификация

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "admin123"
}
```

В ответе будет JWT токен. Добавляйте его в заголовок всех последующих запросов:

```http
Authorization: Bearer <токен>
```

### Пользовательские эндпоинты

- `GET /api/cards` - список своих карт (поддерживает пагинацию и фильтр `?status=ACTIVE|BLOCKED|EXPIRED`)
- `GET /api/cards/{id}/balance` - баланс карты
- `POST /api/cards/{id}/block-request` - запрос на блокировку карты
- `POST /api/cards/transfer` - перевод между своими картами

Пример перевода:
```json
{
  "fromCardId": 1,
  "toCardId": 2,
  "amount": 150.00
}
```

### Административные эндпоинты

**Управление картами:**
- `GET /api/admin/cards` - все карты с пагинацией и фильтрацией
- `POST /api/admin/cards` - создать карту
- `PATCH /api/admin/cards/{id}/block` - заблокировать карту
- `PATCH /api/admin/cards/{id}/activate` - активировать карту
- `DELETE /api/admin/cards/{id}` - удалить карту

**Управление пользователями:**
- `GET /api/admin/users` - все пользователи
- `PATCH /api/admin/users/{id}/enable` - активировать пользователя
- `PATCH /api/admin/users/{id}/disable` - деактивировать пользователя
- `DELETE /api/admin/users/{id}` - удалить пользователя

Пример создания карты:
```json
{
  "cardNumber": "1234567890123456",
  "ownerId": 2,
  "expiryDate": "2027-12-31",
  "initialBalance": 1000.00
}
```

## База данных

Миграции Liquibase находятся в `src/main/resources/db/migration/`:

- `V1__create_users_table.xml` - создание таблицы пользователей
- `V2__create_cards_table.xml` - создание таблицы карт с внешним ключом
- `V3__insert_initial_data.xml` - тестовые данные (admin и user1)

## Тестирование

```bash
mvn test
```

Тесты используют H2 базу в памяти. Покрытие включает:
- Бизнес-логику сервисов (переводы, блокировка, валидация)
- Шифрование и маскировку номеров карт
- REST эндпоинты с проверкой безопасности
- Аутентификацию и авторизацию

## Архитектура

```
src/main/java/com/bank/card/
├── config/          # Конфигурация Spring Security, JPA, OpenAPI
├── controller/      # REST контроллеры
├── dto/             # Объекты передачи данных
├── entity/          # JPA сущности
├── exception/       # Обработка исключений
├── repository/      # Репозитории Spring Data JPA
├── security/        # JWT фильтры и утилиты
├── service/         # Бизнес-логика
└── util/            # Утилиты шифрования
```

## Технологии

- **Java 17** - основной язык
- **Spring Boot 3.2.5** - фреймворк
- **Spring Security 6.x** - безопасность
- **Spring Data JPA 3.x** - работа с БД
- **PostgreSQL 15** - основная БД
- **H2** - БД для тестов
- **Liquibase 4.27** - миграции
- **JWT (jjwt) 0.11.5** - токены
- **SpringDoc OpenAPI 2.5.0** - документация API
- **Lombok** - генерация кода
- **Docker Compose** - контейнеризация