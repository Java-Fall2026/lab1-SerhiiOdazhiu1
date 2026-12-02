# Робота з AI

## Якщо ви користувалися AI

**Інструменти й промпти** (ключові — дослівно): 
1. Claud Sonnet 5.5
2. як зробити багаторівневий компаратор з thenComparing і reversed
3. чому TreeSet з компаратором по типу вважає два номери рівними

**Що AI зробив неправильно або не так, як вимагає завдання, і як ви це помітили:**
1. У RoomRepository спочатку пропонувалось super("rooms", Room::getRoomNumber), але getRoomNumber() повертає int, а екстрактор має повертати String. Помітив при компіляції.
2. У тесті aggregationOnEmptyReturnsZero був виклик неіснуючого методу oldestBirthDateEmptyCheck(). Помітив, коли запустив тести.
3. У oldestBirthDate спочатку повертався null на порожній колекції, що суперечило правилу з Optional. Помітив при перевірці вимог.

3. **Що виправили самостійно і чому:**
1. Додав у Room метод identity(), який повертає String.valueOf(roomNumber), і використав посилання Room::identity, щоб зберегти вимогу посилання на метод.
2. Замінив неіснуючий виклик на перевірку GuestRepository.oldestBirthDate().isEmpty()
3. Змінив тип результату на Optional<LocalDate>