"use strict";

const byId = id => document.getElementById(id);
const form = byId("questionnaire");
const fields = byId("fields");
const generate = byId("generate");
const result = byId("result");
const formStatus = byId("form-status");
const mapStatus = byId("map-status");
const initialHint = mapStatus.textContent;
const optionalFields = ["applicationGround", "groundDate", "documentsReadyDate", "permitIssueDate"];
let saved = false;
let busy = false;

function showScenario() {
  const choice = form.elements.namedItem("permit").value;
  byId("application").hidden = choice !== "no";
  byId("permit").hidden = choice !== "yes";
}

function fillForm(data) {
  form.elements.namedItem("permit").value = data.hasPermit ? "yes" : "no";
  byId("years").value = data.residenceMonths === null ? "" : Math.floor(data.residenceMonths / 12);
  byId("months").value = data.residenceMonths === null ? "" : data.residenceMonths % 12;
  for (const name of optionalFields) {
    byId(name).value = data[name] ?? "";
  }
  showScenario();
}

function invalid(input, message) {
  byId("form-error").textContent = message;
  input.focus();
  return null;
}

function readForm() {
  const choice = form.elements.namedItem("permit").value;
  if (!choice) {
    return invalid(form.querySelector("input[name=permit]"), "Укажите, есть ли у вас ВНЖ.");
  }
  const hasPermit = choice === "yes";
  let residenceMonths = null;
  if (!hasPermit) {
    const years = byId("years");
    const months = byId("months");
    if (!Number.isSafeInteger(years.valueAsNumber) || years.valueAsNumber < 0) {
      return invalid(years, "Укажите целое число лет, не меньше нуля.");
    }
    if (!Number.isInteger(months.valueAsNumber) || !months.validity.valid) {
      return invalid(months, "Укажите целое число месяцев от 0 до 11.");
    }
    residenceMonths = years.valueAsNumber * 12 + months.valueAsNumber;
    if (residenceMonths > 2147483647) {
      return invalid(years, "Срок проживания превышает допустимое количество месяцев (2 147 483 647).");
    }
  }
  for (const date of form.querySelectorAll('div:not([hidden]) > input[type="date"]')) {
    if (!date.validity.valid) return invalid(date, "Укажите дату полностью или оставьте поле пустым.");
  }
  const ground = byId("applicationGround").value;
  return {
    hasPermit,
    residenceMonths,
    applicationGround: hasPermit || !ground.trim() ? null : ground,
    groundDate: hasPermit ? null : byId("groundDate").value || null,
    documentsReadyDate: hasPermit ? null : byId("documentsReadyDate").value || null,
    permitIssueDate: hasPermit ? byId("permitIssueDate").value || null : null
  };
}

function formatDate(iso) {
  return iso.split("-").reverse().join(".");
}

function append(parent, tag, text, className = "") {
  const element = document.createElement(tag);
  element.textContent = text;
  element.className = className;
  parent.append(element);
  return element;
}

function renderRoadmap(map) {
  result.replaceChildren();
  if (!map.items.length) {
    append(result, "p", map.message);
    return;
  }
  append(result, "p", `Дата формирования: ${formatDate(map.creationDate)}`, "created");
  const list = append(result, "ol", "");
  for (const item of map.items) {
    const row = append(list, "li", "");
    row.value = item.position;
    append(row, "strong", `Правило ${item.number}`);
    append(row, "p", item.action, "action");
    append(row, "p", `Опорное событие: ${item.referenceEvent}`);
    if (item.referenceDate) append(row, "p", `Опорная дата: ${formatDate(item.referenceDate)}`);
    const units = item.dayType === "WORKING" ? "рабочих" : "календарных";
    const deadline = item.dueDate ? `Крайний срок: ${formatDate(item.dueDate)}`
      : `Срок: ${item.days} ${units} дней после опорного события`;
    append(row, "strong", deadline);
    if (item.explanation) {
      append(row, "p", item.explanation, item.explanation === "Срок истёк" ? "overdue" : "help");
    }
  }
}

function setBusy(value) {
  busy = value;
  fields.disabled = value;
  generate.disabled = value || !saved;
}

async function request(method, data) {
  const building = method === "POST";
  const error = byId(building ? "map-error" : "form-error");
  const status = building ? mapStatus : formStatus;
  const messages = { GET: "Загрузка анкеты…", PUT: "Сохранение анкеты…", POST: "Формирование карты…" };
  error.textContent = "";
  status.textContent = messages[method];
  setBusy(true);
  try {
    const options = { method, credentials: "same-origin" };
    if (data) {
      options.headers = { "Content-Type": "application/json" };
      options.body = JSON.stringify(data);
    }
    const response = await fetch(building ? "/api/roadmap" : "/api/questionnaire", options);
    status.textContent = "";
    if (response.status === 204) return;
    const body = await response.json();
    if (!response.ok || (method === "PUT" && !body.saved)) {
      if (response.status === 409) {
        saved = false;
        formStatus.textContent = "";
      }
      error.textContent = body.errors?.join(" ") || "Не удалось выполнить запрос. Повторите попытку.";
      return;
    }
    if (building) {
      renderRoadmap(body);
    } else {
      fillForm(method === "GET" ? body : data);
      byId("map-error").textContent = "";
      saved = true;
      formStatus.textContent = "Анкета сохранена.";
      mapStatus.textContent = "";
    }
  } catch {
    status.textContent = "";
    error.textContent = "Не удалось получить ответ сервера. Проверьте соединение и повторите попытку.";
  } finally {
    setBusy(false);
  }
}

form.addEventListener("input", () => {
  showScenario();
  saved = false;
  generate.disabled = true;
  result.replaceChildren();
  byId("form-error").textContent = "";
  byId("map-error").textContent = "";
  formStatus.textContent = "Есть несохранённые изменения.";
  mapStatus.textContent = initialHint;
});

form.addEventListener("submit", event => {
  event.preventDefault();
  if (busy) return;
  const data = readForm();
  if (data) request("PUT", data);
});

generate.addEventListener("click", () => {
  if (!saved || busy) return;
  result.replaceChildren();
  request("POST");
});

request("GET");
