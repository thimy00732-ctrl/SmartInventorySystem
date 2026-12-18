import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { existsSync } from "node:fs";
import mysql from "mysql2/promise";
import path from "node:path";
import { test } from "node:test";
import { fileURLToPath } from "node:url";
import { Builder, By, until } from "selenium-webdriver";
import { Pointer } from "selenium-webdriver/lib/input.js";

if (!process.env.ANDROID_HOME) {
  process.env.ANDROID_HOME = "C:\\Users\\PC\\AppData\\Local\\Android\\Sdk";
}
if (!process.env.ANDROID_SDK_ROOT) {
  process.env.ANDROID_SDK_ROOT = process.env.ANDROID_HOME;
}

const testDirectory = path.dirname(fileURLToPath(import.meta.url));
const androidProjectDirectory = path.resolve(testDirectory, "..", "..");
const defaultApk = path.join(
  androidProjectDirectory,
  "app",
  "build",
  "outputs",
  "apk",
  "debug",
  "app-debug.apk",
);

function xpathLiteral(value) {
  if (!value.includes("'")) return `'${value}'`;
  if (!value.includes('"')) return `"${value}"`;
  return `concat(${value.split("'").map((part) => `'${part}'`).join(', "\'", ')})`;
}

function textLocator(text) {
  const literal = xpathLiteral(text);
  return By.xpath(`//*[@text=${literal} or @content-desc=${literal}]`);
}

function readinessReason(emailKey, passwordKey) {
  const apk = process.env.ANDROID_APP_PATH || defaultApk;
  if (!existsSync(apk)) return `Debug APK not found at ${apk}; build :app:assembleDebug first.`;
  if (!process.env[emailKey] || !process.env[passwordKey]) {
    return `Set ${emailKey} and ${passwordKey} for a dedicated QA account.`;
  }
  return null;
}

async function createDriver() {
  const apk = path.resolve(process.env.ANDROID_APP_PATH || defaultApk);
  const capabilities = {
    platformName: "Android",
    "appium:automationName": "UiAutomator2",
    "appium:deviceName": process.env.ANDROID_DEVICE_NAME || "Android Emulator",
    "appium:app": apk,
    "appium:appPackage": "com.sis.android",
    "appium:appActivity": "com.sis.android.MainActivity",
    "appium:noReset": false,
    "appium:autoGrantPermissions": true,
    "appium:newCommandTimeout": 180,
  };
  if (process.env.ANDROID_UDID) capabilities["appium:udid"] = process.env.ANDROID_UDID;

  const driver = await new Builder()
    .usingServer(process.env.APPIUM_SERVER_URL || "http://127.0.0.1:4723")
    .withCapabilities(capabilities)
    .forBrowser("")
    .build();

  const compatibilityWarning = await driver.findElements(
    textLocator("Android App Compatibility"),
  );
  if (compatibilityWarning.length > 0) await clickText(driver, "OK");
  return driver;
}

async function waitForText(driver, text, timeout = 20000) {
  const locator = textLocator(text);
  try {
    await driver.wait(until.elementLocated(locator), timeout, `Text not found: ${text}`);
    return driver.findElement(locator);
  } catch (error) {
    const source = await driver.getPageSource();
    const screenText = [...source.matchAll(/text="([^"]*)"/g)]
      .map((match) => match[1])
      .filter((value) => value && !value.includes("@") && !/^\*+$/.test(value));
    const nodes = [...source.matchAll(/<[^>]+>/g)]
      .map((match) => match[0])
      .filter((node) => /EditText|content-desc=|clickable="true"/.test(node))
      .map((node) => [...node.matchAll(/(class|text|content-desc|hint|bounds|enabled|clickable)="([^"]*)"/g)]
        .map((attribute) => `${attribute[1]}=${attribute[2].includes("@") ? "[redacted]" : attribute[2]}`)
        .join(" "))
      .slice(0, 60);
    throw new Error(`${error.message}; visible screen text: ${screenText.join(" | ").slice(0, 1200)}; interactive UI nodes: ${nodes.join(" | ").slice(0, 4500)}`);
  }
}

async function clickText(driver, text) {
  const element = await waitForText(driver, text);
  await element.click();
  return element;
}

async function performTouch(driver, steps) {
  const pointer = new Pointer("qa-touch", Pointer.Type.TOUCH);
  const actions = driver.actions();
  for (const step of steps) {
    if (step.type === "move") {
      actions.insert(pointer, pointer.move({ x: step.x, y: step.y, duration: step.duration || 0 }));
    } else if (step.type === "down") {
      actions.insert(pointer, pointer.press());
    } else {
      actions.insert(pointer, pointer.release());
    }
  }
  await actions.perform();
}

async function tapScreenPosition(driver, horizontalRatio, verticalRatio) {
  const { width, height } = await driver.manage().window().getRect();
  await performTouch(driver, [
    { type: "move", x: Math.round(width * horizontalRatio), y: Math.round(height * verticalRatio) },
    { type: "down" },
    { type: "up" },
  ]);
}

async function login(driver, emailKey, passwordKey) {
  await waitForText(driver, "Nhập email");
  await waitForText(driver, "Nhập mật khẩu");
  const emailField = await driver.wait(
    until.elementLocated(By.className("android.widget.EditText")),
    5000,
    "Login screen should expose an editable email field.",
  );
  await emailField.click();
  await emailField.sendKeys(process.env[emailKey]);
  const passwordField = await driver.wait(async () => {
    const fields = await driver.findElements(By.className("android.widget.EditText"));
    return fields.length >= 2 ? fields[1] : false;
  }, 5000, "Login screen should expose an editable password field.");
  await passwordField.click();
  await passwordField.sendKeys(process.env[passwordKey]);
  const formSource = await driver.getPageSource();
  assert.ok(formSource.includes(process.env[emailKey]), "The generated email must be present in the email field before submission.");

  await clickText(driver, "Đăng nhập");
  try {
    await waitForText(driver, "Sản phẩm", 12000);
  } catch (error) {
    const source = await driver.getPageSource();
    const visibleText = [...source.matchAll(/text="([^"]*)"/g)]
      .map((match) => match[1])
      .filter((text) => text && !text.includes("@") && !/^\*+$/.test(text));
    let requestEmailMatches = false;
    let requestPasswordMatches = false;
    let requestPort = "unknown";
    try {
      const adb = path.join(process.env.ANDROID_SDK_ROOT, "platform-tools", "adb.exe");
      const logcat = execFileSync(adb, ["logcat", "-d", "-t", "5000"], { encoding: "utf8" });
      const loginUrl = [...logcat.matchAll(/--> POST http:\/\/10\.0\.2\.2:(\d+)\/api\/auth\/login/g)].at(-1);
      if (loginUrl) {
        requestPort = loginUrl[1];
        const requestStart = loginUrl.index + loginUrl[0].length;
        const requestEnd = logcat.indexOf("--> END POST", requestStart);
        const requestBody = logcat.slice(requestStart, requestEnd < 0 ? undefined : requestEnd)
          .split(/\r?\n/)
          .find((line) => line.trim().startsWith("{\"email\""));
        if (requestBody) {
          const payload = JSON.parse(requestBody.trim());
          requestEmailMatches = payload.email === process.env[emailKey];
          requestPasswordMatches = payload.password === process.env[passwordKey];
        }
      }
    } catch {
      // Keep diagnostics credential-free if local log parsing fails.
    }
    throw new Error(`${error.message}; visible screen text: ${visibleText.join(" | ").slice(0, 1200)}; login request port: ${requestPort}; email matches: ${requestEmailMatches}; password matches: ${requestPasswordMatches}`);
  }
}

async function openAppDrawer(driver) {
  const menu = await driver.findElements(By.xpath("//*[@content-desc='Menu']"));
  if (menu.length > 0) {
    await menu[0].click();
    return;
  }

  const { width, height } = await driver.manage().window().getRect();
  await performTouch(driver, [
    { type: "move", x: 100, y: Math.floor(height / 2) },
    { type: "down" },
    { type: "move", x: Math.floor(width * 0.8), y: Math.floor(height / 2), duration: 500 },
    { type: "up" },
  ]);
  await waitForText(driver, "Đăng xuất");
}

async function openDrawerSection(driver, section, child) {
  await openAppDrawer(driver);
  await clickText(driver, section);
  await clickText(driver, child);
}

async function textIsOnScreen(driver, text) {
  const [source, screenRect] = await Promise.all([
    driver.getPageSource(),
    driver.manage().window().getRect(),
  ]);
  for (const [node] of source.matchAll(/<[^>]+>/g)) {
    const attributes = Object.fromEntries(
      [...node.matchAll(/(text|content-desc|bounds)="([^"]*)"/g)].map((match) => [match[1], match[2]]),
    );
    if (attributes.text !== text && attributes["content-desc"] !== text) continue;
    const bounds = attributes.bounds?.match(/\[(\d+),(\d+)\]\[(\d+),(\d+)\]/);
    if (!bounds) continue;
    const [, left, top, right, bottom] = bounds.map(Number);
    if (right > left && bottom > top && left < screenRect.width && right > 0
      && top < screenRect.height && bottom > 0) return true;
  }
  return false;
}

async function scrollUntilText(driver, text, attempts = 8) {
  const locator = textLocator(text);
  for (let attempt = 0; attempt < attempts; attempt += 1) {
    const matches = await driver.findElements(locator);
    if (matches.length > 0 && await textIsOnScreen(driver, text)) return matches[0];
    const { width, height } = await driver.manage().window().getRect();
    await performTouch(driver, [
      { type: "move", x: Math.floor(width * 0.8), y: Math.floor(height * 0.8) },
      { type: "down" },
      { type: "move", x: Math.floor(width * 0.8), y: Math.floor(height * 0.35), duration: 350 },
      { type: "up" },
    ]);
  }
  return waitForText(driver, text);
}

function parseNodeBounds(bounds) {
  const match = bounds?.match(/\[(\d+),(\d+)\]\[(\d+),(\d+)\]/);
  return match ? match.slice(1).map(Number) : null;
}

async function findFieldBoundsForLabel(driver, label) {
  const source = await driver.getPageSource();
  const nodes = [...source.matchAll(/<[^>]+>/g)].map(([node]) =>
    Object.fromEntries([...node.matchAll(/([\w:-]+)="([^"]*)"/g)].map((match) => [match[1], match[2]])),
  );
  const labels = nodes.filter((node) => node.text === label && parseNodeBounds(node.bounds));
  const fields = nodes.filter((node) => node.class === "android.widget.EditText" && parseNodeBounds(node.bounds));
  let bestBounds = null;
  let bestOverlap = 0;
  for (const labelNode of labels) {
    const [labelLeft, labelTop, labelRight, labelBottom] = parseNodeBounds(labelNode.bounds);
    for (const fieldNode of fields) {
      const [fieldLeft, fieldTop, fieldRight, fieldBottom] = parseNodeBounds(fieldNode.bounds);
      const overlapWidth = Math.max(0, Math.min(labelRight, fieldRight) - Math.max(labelLeft, fieldLeft));
      const overlapHeight = Math.max(0, Math.min(labelBottom, fieldBottom) - Math.max(labelTop, fieldTop));
      const overlap = overlapWidth * overlapHeight;
      if (overlap > bestOverlap) {
        bestOverlap = overlap;
        bestBounds = fieldNode.bounds;
      }
    }
  }
  return bestBounds;
}

async function setFieldAfterLabel(driver, label, value) {
  await scrollUntilText(driver, label);
  const bounds = await findFieldBoundsForLabel(driver, label);
  if (!bounds) throw new Error(`Editable field for ${label} was not associated with its visible label.`);
  const field = await driver.wait(
    until.elementLocated(By.xpath(`//*[@class='android.widget.EditText' and @bounds=${xpathLiteral(bounds)}]`)),
    5000,
    `Editable field for ${label} not found`,
  );
  await field.click();
  await field.clear();
  try {
    await field.sendKeys(value);
  } catch (error) {
    const source = await driver.getPageSource();
    const nodes = [...source.matchAll(/<[^>]+>/g)].map(([node]) => {
      const attributes = Object.fromEntries(
        [...node.matchAll(/(class|text|hint|bounds|enabled|focused|clickable)="([^"]*)"/g)]
          .map((match) => [match[1], match[1] === "text" && /EditText/.test(node) ? "[redacted]" : match[2]]),
      );
      return attributes;
    });
    const labelIndex = nodes.findIndex((node) => node.text === label);
    const nearby = nodes.slice(Math.max(0, labelIndex - 2), labelIndex + 5)
      .map((node) => Object.entries(node).map(([key, item]) => `${key}=${item}`).join(" "));
    throw new Error(`Could not enter value for ${label}: ${error.message}; nearby UI nodes: ${nearby.join(" | ")}`);
  }
}

async function logout(driver) {
  await openAppDrawer(driver);
  await clickText(driver, "Đăng xuất");
  await waitForText(driver, "Xác nhận đăng xuất");
  const confirmations = await driver.findElements(textLocator("Đăng xuất"));
  assert.ok(confirmations.length > 0, "Logout confirmation action should be shown.");
  await confirmations[confirmations.length - 1].click();
  await waitForText(driver, "Nhập email");
}

async function runForRole(t, emailKey, passwordKey, scenario) {
  const reason = readinessReason(emailKey, passwordKey);
  if (reason) return t.skip(reason);

  let driver;
  try {
    driver = await createDriver();
    await login(driver, emailKey, passwordKey);
    await scenario(driver);
  } finally {
    if (driver) await driver.quit();
  }
}

test("App launches and displays the login form", async (t) => {
  const apk = process.env.ANDROID_APP_PATH || defaultApk;
  if (!existsSync(apk)) return t.skip(`Debug APK not found at ${apk}; build :app:assembleDebug first.`);

  let driver;
  try {
    driver = await createDriver();
    await waitForText(driver, "Nhập email");
    await waitForText(driver, "Nhập mật khẩu");
    await waitForText(driver, "Đăng nhập");
  } finally {
    if (driver) await driver.quit();
  }
});

test("Staff can open advanced batch and date filters", async (t) => {
  await runForRole(t, "TEST_STAFF_EMAIL", "TEST_STAFF_PASSWORD", async (driver) => {
    await openDrawerSection(driver, "Quản lý tồn kho", "Danh sách tồn kho");
    const filterButton = await driver.findElement(
      By.xpath("//*[@content-desc='Lọc']"),
    );
    await filterButton.click();

    for (const label of [
      "Lọc tồn kho",
      "Mã lô",
      "NSX từ ngày",
      "NSX đến ngày",
      "HSD từ ngày",
      "HSD đến ngày",
    ]) {
      await waitForText(driver, label);
    }
  });
});

test("Staff cannot see Admin-only inventory valuation", async (t) => {
  await runForRole(t, "TEST_STAFF_EMAIL", "TEST_STAFF_PASSWORD", async (driver) => {
    const menu = await driver.findElement(By.xpath("//*[@content-desc='Menu']"));
    await menu.click();
    await clickText(driver, "Quản lý tồn kho");
    await waitForText(driver, "Ngưỡng tồn kho");

    const valuationItems = await driver.findElements(textLocator("Định giá tồn kho"));
    assert.equal(valuationItems.length, 0, "Staff must not see the valuation menu.");
  });
});

test("Admin can see inventory valuation", async (t) => {
  await runForRole(t, "TEST_ADMIN_EMAIL", "TEST_ADMIN_PASSWORD", async (driver) => {
    const menu = await driver.findElement(By.xpath("//*[@content-desc='Menu']"));
    await menu.click();
    await clickText(driver, "Quản lý tồn kho");
    await waitForText(driver, "Ngưỡng tồn kho");
    await waitForText(driver, "Định giá tồn kho");
  });
});

test("Staff can open import receipts and the draft form", async (t) => {
  await runForRole(t, "TEST_STAFF_EMAIL", "TEST_STAFF_PASSWORD", async (driver) => {
    await openDrawerSection(driver, "Phiếu nhập / xuất", "Phiếu nhập kho");
    await clickText(driver, "Tạo phiếu");
    await waitForText(driver, "Chọn Kho nhập *");
    await waitForText(driver, "Sản phẩm *");
  });
});

test("Staff creates, Admin approves, and Staff confirms an import into inventory", async (t) => {
  const required = [
    "TEST_STAFF_EMAIL",
    "TEST_STAFF_PASSWORD",
    "TEST_ADMIN_EMAIL",
    "TEST_ADMIN_PASSWORD",
    "QA_DB_NAME",
    "QA_DB_PASSWORD",
    "QA_PRODUCT_ID",
    "QA_STAFF_USER_ID",
    "QA_ADMIN_USER_ID",
    "QA_PRODUCT_SKU",
    "QA_PRODUCT_NAME",
    "QA_BATCH_CODE",
    "QA_RECEIPT_NOTE",
  ];
  const missing = required.filter((key) => !process.env[key]);
  if (missing.length > 0) return t.skip(`Run the isolated QA launcher; missing: ${missing.join(", ")}.`);

  const driver = await createDriver();
  const database = await mysql.createConnection({
    host: "localhost",
    port: Number(process.env.MYSQL_PORT || 3306),
    user: process.env.QA_DB_USER,
    password: process.env.QA_DB_PASSWORD,
    database: process.env.QA_DB_NAME,
  });
  let phase = "STAFF creates and submits the draft";

  try {
    await login(driver, "TEST_STAFF_EMAIL", "TEST_STAFF_PASSWORD");
    await openDrawerSection(driver, "Phiếu nhập / xuất", "Phiếu nhập kho");
    await clickText(driver, "Tạo phiếu");
    await waitForText(driver, "Thêm dòng");
    await clickText(driver, "Thêm dòng");
    await waitForText(driver, "Dòng sản phẩm #1");
    await tapScreenPosition(driver, 0.5, 0.655);
    await clickText(driver, `${process.env.QA_PRODUCT_SKU} - ${process.env.QA_PRODUCT_NAME}`);
    await setFieldAfterLabel(driver, "Ghi chú phiếu nhập", process.env.QA_RECEIPT_NOTE);
    await setFieldAfterLabel(driver, "Số lượng *", "3");
    await setFieldAfterLabel(driver, "Đơn giá", "14");
    await setFieldAfterLabel(driver, "Mã lô", process.env.QA_BATCH_CODE);
    await (await scrollUntilText(driver, "Lưu Phiếu Nhập (DRAFT)")).click();

    const receiptTitle = await driver.wait(
      until.elementLocated(By.xpath("//*[starts-with(@text,'Phiếu #')]")),
      30000,
      "Draft receipt detail did not open after save",
    );
    const receiptId = Number((await receiptTitle.getText()).match(/Phiếu #(\d+)/)?.[1]);
    assert.ok(Number.isInteger(receiptId) && receiptId > 0, "A saved receipt ID should be visible.");
    await waitForText(driver, "Nháp");
    await clickText(driver, "Gửi duyệt");
    await waitForText(driver, "Chờ duyệt", 30000);

    phase = "STAFF logs out";
    await clickText(driver, "Quay lại");
    await logout(driver);

    phase = "ADMIN logs in and approves";
    await login(driver, "TEST_ADMIN_EMAIL", "TEST_ADMIN_PASSWORD");
    await openDrawerSection(driver, "Phiếu nhập / xuất", "Phiếu nhập kho");
    const importTab = await driver.findElements(textLocator("Nhập"));
    if (importTab.length > 0) await importTab[0].click();
    await clickText(driver, `P#${receiptId} · Phiếu nhập`);
    await waitForText(driver, "Chờ duyệt");
    await clickText(driver, "Phê duyệt");
    await waitForText(driver, "Đã duyệt", 30000);

    phase = "ADMIN logs out";
    await clickText(driver, "Quay lại");
    await logout(driver);

    phase = "STAFF logs back in and confirms";
    await login(driver, "TEST_STAFF_EMAIL", "TEST_STAFF_PASSWORD");
    await openDrawerSection(driver, "Phiếu nhập / xuất", "Phiếu nhập kho");
    const staffImportTab = await driver.findElements(textLocator("Nhập"));
    if (staffImportTab.length > 0) await staffImportTab[0].click();
    await clickText(driver, `P#${receiptId} · Phiếu nhập`);
    await waitForText(driver, "Đã duyệt");
    await clickText(driver, "Xác nhận nhập kho");
    await waitForText(driver, "Hoàn tất", 30000);

    await clickText(driver, "Quay lại");
    await openDrawerSection(driver, "Quản lý tồn kho", "Danh sách tồn kho");
    await driver.findElement(By.xpath("//*[@content-desc='Lọc']")).click();
    await setFieldAfterLabel(driver, "Mã lô", process.env.QA_BATCH_CODE);
    await clickText(driver, "Áp dụng");
    await waitForText(driver, process.env.QA_BATCH_CODE, 30000);
    await waitForText(driver, process.env.QA_PRODUCT_NAME, 30000);

    phase = "verify completed receipt and inventory in database";
    const [receiptRows] = await database.query(
      `SELECT user_id, approved_by, status FROM transactions WHERE transaction_id = ?`,
      [receiptId],
    );
    const receipt = receiptRows[0];
    assert.equal(receipt.status, "COMPLETED");
    assert.equal(Number(receipt.user_id), Number(process.env.QA_STAFF_USER_ID));
    assert.equal(Number(receipt.approved_by), Number(process.env.QA_ADMIN_USER_ID));
    assert.notEqual(Number(receipt.user_id), Number(receipt.approved_by));

    const [detailRows] = await database.query(
      `SELECT batch_code, quantity, unit_price FROM transaction_details WHERE transaction_id = ?`,
      [receiptId],
    );
    const detail = detailRows[0];
    assert.equal(detail.batch_code, process.env.QA_BATCH_CODE);
    assert.equal(Number(detail.quantity), 3);
    assert.equal(Number(detail.unit_price), 14);

    const [stockRows] = await database.query(
      `SELECT i.stock_quantity, i.available_quantity, p.cost_price
       FROM inventory i JOIN products p ON p.product_id = i.product_id
       WHERE i.product_id = ? AND i.batch_code = ?`,
      [process.env.QA_PRODUCT_ID, process.env.QA_BATCH_CODE],
    );
    const stock = stockRows[0];
    assert.equal(Number(stock.stock_quantity), 3, "The imported batch should have 3 units.");
    assert.equal(Number(stock.available_quantity), 3);
    assert.equal(String(stock.cost_price), "12.40", "Weighted-average product cost should be recalculated.");
  } catch (error) {
    throw new Error(`Workflow failed during ${phase}: ${error.message}`);
  } finally {
    await database.end();
    await driver.quit();
  }
});
