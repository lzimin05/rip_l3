# ЛР3 — Профилирование и оптимизация (Вариант 5)

## Запуск сервисов

В одном терминале запустите Service B (с JFR):

```bash
cd service-b
mvn clean package -DskipTests
java -XX:StartFlightRecording=filename=profile.jfr,dumponexit=true -jar target/service-b-1.0.0.jar
```

Во втором терминале запустите Service A:

```bash
cd service-a
mvn clean package -DskipTests
java -jar target/service-a-1.0.0.jar
```

## Генерация нагрузки

Через `curl` отправьте серию запросов на поиск по автору:

```bash

# Или используйте --data-urlencode:
for i in $(seq 1 500); do curl -s -G --data-urlencode "author=Толстой" "http://localhost:8081/api/books/search" > /dev/null; done

# Через A, который вызывает B по WebClient
for i in $(seq 1 500); do curl -s -G --data-urlencode "author=Толстой" "http://localhost:8080/client/books/search" > /dev/null; done
```

## Анализ профилей

### Открытие профиля в Java Mission Control (JMC)

1. **Открытие файла профиля**:
   - После остановки Service B файл `profile.jfr` появится в текущей директории
   - Запустите JMC: `jmc` или через GUI
   - Меню: File → Open File → выберите `profile.jfr`

## Что было оптимизировано

- Убраны сложные regex с backtracking (перешли на `startsWith`/`contains`).
- Исключены множественные сериализации CSV→POJO внутри цикла.
- Генерация большой коллекции выполняется один раз при старте (`@PostConstruct`).
- Добавлен индекс по автору для быстрых точных совпадений.
