# Лабораторная работа № 5. Диаграмма классов проектирования

Документ определяет структуру приложения, обязанности классов, атрибуты, операции и связи. 

## 1. Диаграмма классов

![Диаграмма классов проектирования](diagrams/LAB-05-UML.svg)

[Исходник PlantUML](diagrams/LAB-05-UML.puml).

## 2. Состав модели

Пять предметных классов сохраняют атрибуты и кратности LAB-02. Пять проектных классов обеспечивают выполнение операций LAB-03 согласно взаимодействиям LAB-04.

| Класс | Ответственность |
|---|---|
| Citizen | Владение анкетой и её создание |
| Questionnaire | Данные анкеты и жизненный цикл карты |
| Roadmap | Упорядоченная коллекция пунктов |
| RoadmapItem | Персональный пункт и сроки |
| RoadmapRule | Условие применимости и относительный срок |
| MigrationController | Системный интерфейс |
| QuestionnaireValidator | Проверка и нормализация данных |
| RoadmapBuilder | Построение карты |
| RuleCatalog | Правила 11.1–11.3 в исходном порядке |
| DeadlineCalculator | Расчёт доступных сроков |

## 3. Атрибуты и операции

Обозначения: `+` — открытая операция, `-` — внутренний атрибут или операция. `[0..1]` — необязательное значение. `create` обозначает создание экземпляра, а не обязательный метод конкретного языка.

### MigrationController

- `+ getQuestionnaire(): QuestionnaireData [0..1]`
- `+ saveQuestionnaire(data: QuestionnaireData): SaveResult`
- `+ generateRoadmap(): Roadmap`

### Citizen

- `+ getQuestionnaire(): Questionnaire [0..1]`
- `+ saveQuestionnaire(data: QuestionnaireData): void`
- `- attachQuestionnaire(q: Questionnaire): void`

### Questionnaire

- `- hasPermit: Boolean`
- `- residenceMonths: Integer [0..1]`
- `- applicationGround: String [0..1]`
- `- groundDate: Date [0..1]`
- `- documentsReadyDate: Date [0..1]`
- `- permitIssueDate: Date [0..1]`
- `+ create(data: QuestionnaireData)`
- `+ getData(): QuestionnaireData`
- `+ updateIfChanged(data: QuestionnaireData): void`
- `- applyData(data: QuestionnaireData): void`
- `- detachRoadmap(): void`
- `+ replaceRoadmap(newRoadmap: Roadmap): void`
- `- removeOldRoadmapAndItems(): void`
- `- attachRoadmap(newRoadmap: Roadmap): void`

### QuestionnaireValidator

- `+ validateAndNormalize(data: QuestionnaireData): ValidationResult`

### RoadmapBuilder

- `+ build(data: QuestionnaireData): Roadmap`

### RuleCatalog

- `+ getRules(): RoadmapRule [*]`

### RoadmapRule

- `- number: String`
- `- condition: String`
- `- action: String`
- `- days: Integer`
- `- dayType: DayType`
- `- referenceEvent: String`
- `+ matches(data: QuestionnaireData): Boolean`

### DeadlineCalculator

- `+ calculate(rule: RoadmapRule, data: QuestionnaireData): DeadlineResult`

### Roadmap

- `- creationDate: Date`
- `+ create(currentDate: Date)`
- `+ addItem(rule: RoadmapRule, dates: DeadlineResult, explanation: String): void`
- `+ clearItems(): void`

### RoadmapItem

- `- position: Integer`
- `- referenceDate: Date [0..1]`
- `- dueDate: Date [0..1]`
- `- explanation: String [0..1]`
- `+ create(position: Integer, rule: RoadmapRule, dates: DeadlineResult, explanation: String)`

## 4. Типы данных интерфейсов

Типы ниже описывают передаваемые значения, а не дополнительные предметные сущности. Их реализация не определена.

| Тип | Состав |
|---|---|
| QuestionnaireData | Шесть значений атрибутов Questionnaire |
| ValidationResult | Нормализованные данные при успехе либо список ошибок |
| SaveResult | Подтверждение либо список ошибок |
| DeadlineResult | Необязательные referenceDate, dueDate, explanation |
| DayType | CALENDAR, WORKING |

В сообщениях LAB-04 обозначение `dates` соответствует DeadlineResult; отдельный параметр explanation сохранён для соответствия диаграммам. При создании пункта он соответствует пояснению результата расчёта.

## 5. Связи и ограничения

Композиция отражает исключительное владение анкетой, картой и пунктами. Удаление карты не удаляет общие правила. RuleCatalog предоставляет три правила; пункт связан ровно с одним правилом. Пунктирные стрелки обозначают зависимости, возникающие при вызовах операций. Способ получения текущего гражданина не определён.

## 6. Согласованность с диаграммами взаимодействия

| Диаграмма | Операции объектов |
|---|---|
| SD-01 | MigrationController.getQuestionnaire; Citizen.getQuestionnaire; Questionnaire.getData |
| SD-02 | MigrationController.saveQuestionnaire; QuestionnaireValidator.validateAndNormalize; Citizen.saveQuestionnaire, getQuestionnaire, attachQuestionnaire; Questionnaire.create, updateIfChanged, applyData, detachRoadmap; Roadmap.clearItems |
| SD-03 | MigrationController.generateRoadmap; Citizen.getQuestionnaire; Questionnaire.getData, replaceRoadmap, removeOldRoadmapAndItems, attachRoadmap; RoadmapBuilder.build; RuleCatalog.getRules; RoadmapRule.matches; DeadlineCalculator.calculate; Roadmap.create, addItem; RoadmapItem.create |

## 7. Инварианты и ограничения реализации

- У гражданина не более одной анкеты; у анкеты не более одной актуальной карты.
- Ошибки проверки не изменяют состояние. Изменение нормализованных данных удаляет старую карту и пункты; повторное сохранение тех же данных сохраняет карту.
- Формирование новой карты заменяет предыдущую целиком. Пустая карта допустима.
- Правила 11.1 и 11.2 применяются при отсутствии ВНЖ и сроке более 36 месяцев; 11.3 — при наличии ВНЖ.
- При невозможности точного расчёта сохраняется относительный срок. Производственный календарь, выбор годовщины и обработка 29 февраля не определены.
- Изменения анкеты и замена карты выполняются целостно. Механизм хранения и доступа к данным определяется при реализации.

## Связанные спецификации

LAB-02 — предметная модель; LAB-03 — контракты; LAB-04 — взаимодействия. Проверка соответствия выполнена по сообщениям трёх диаграмм. SVG построен Graphviz; рендеринг PlantUML не проверен. Программная реализация отсутствует.
