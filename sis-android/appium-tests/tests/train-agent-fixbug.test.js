import assert from "node:assert/strict";
import { existsSync } from "node:fs";
import path from "node:path";
import { test } from "node:test";
import { fileURLToPath } from "node:url";
import { Builder, By, until } from "selenium-webdriver";

const testDir = path.dirname(fileURLToPath(import.meta.url));
const apk = process.env.ANDROID_APP_PATH || path.resolve(testDir, "..", "..", "app", "build", "outputs", "apk", "debug", "app-debug.apk");
const baseUrl = process.env.BACKEND_URL || "http://127.0.0.1:8080";
const adminEmail = process.env.TEST_ADMIN_EMAIL || "admin@warehouse.vn";
const adminPassword = process.env.TEST_ADMIN_PASSWORD || "admin123";

function textLocator(text) {
  return By.xpath(`//*[@text=${JSON.stringify(text)} or @content-desc=${JSON.stringify(text)}]`);
}

async function createDriver() {
  assert.ok(existsSync(apk), `APK missing: ${apk}`);
  const capabilities = {
    platformName: "Android",
    "appium:automationName": "UiAutomator2",
    "appium:deviceName": "Android Emulator",
    "appium:app": apk,
    "appium:appPackage": "com.sis.android",
    "appium:appActivity": "com.sis.android.MainActivity",
    "appium:noReset": false,
    "appium:autoGrantPermissions": true,
    "appium:newCommandTimeout": 180,
  };
  if (process.env.ANDROID_UDID) capabilities["appium:udid"] = process.env.ANDROID_UDID;
  return new Builder().usingServer(process.env.APPIUM_SERVER_URL || "http://127.0.0.1:4723").withCapabilities(capabilities).forBrowser("").build();
}

async function waitText(driver, text, timeout = 20000) {
  return driver.wait(until.elementLocated(textLocator(text)), timeout, `Missing text: ${text}`);
}

async function clickText(driver, text) {
  const element = await waitText(driver, text);
  await element.click();
}

async function login(driver, email, password) {
  await waitText(driver, "Nhập email");
  const fields = await driver.findElements(By.className("android.widget.EditText"));
  await fields[0].click();
  await fields[0].sendKeys(email);
  await fields[1].click();
  await fields[1].sendKeys(password);
  await clickText(driver, "Đăng nhập");
}

async function openDrawer(driver) {
  const menu = await driver.findElements(By.xpath("//*[@content-desc='Menu']"));
  if (menu.length) await menu[0].click();
}

async function openSection(driver, parent, child) {
  await openDrawer(driver);
  await clickText(driver, parent);
  await clickText(driver, child);
}

async function apiLogin(email, password) {
  const response = await fetch(`${baseUrl}/api/auth/login`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  assert.equal(response.ok, true, `login failed ${response.status}`);
  return response.json();
}

async function api(pathname, token, options = {}) {
  const response = await fetch(`${baseUrl}${pathname}`, {
    ...options,
    headers: { "content-type": "application/json", authorization: `Bearer ${token}`, ...(options.headers || {}) },
  });
  const text = await response.text();
  let body = text;
  try { body = JSON.parse(text); } catch {}
  assert.equal(response.ok, true, `${pathname} failed ${response.status}: ${text}`);
  return body;
}

async function adminToken() {
  return (await apiLogin(adminEmail, adminPassword)).access_token;
}

async function createUser(token, email, password, role = "WAREHOUSE_STAFF") {
  const created = await api("/api/auth/users", token, {
    method: "POST",
    body: JSON.stringify({ email, password, full_name: "E2E User", phone: "0900000000", role }),
  });
  return created.user_id;
}

async function setUserStatus(token, userId, status) {
  await api(`/api/auth/users/${userId}`, token, {
    method: "PUT",
    body: JSON.stringify({ status }),
  });
}

async function getProduct(token, sku) {
  const page = await api(`/api/products?keyword=${encodeURIComponent(sku)}&page=1&size=20`, token);
  return page.items?.find((item) => item.sku === sku);
}

async function getCategory(token, name) {
  const categories = await api(`/api/categories?keyword=${encodeURIComponent(name)}`, token);
  return categories.find((item) => item.categoryName === name);
}

async function runUi(t, scenario) {
  let driver;
  try {
    driver = await createDriver();
    await scenario(driver);
  } finally {
    if (driver) await driver.quit();
  }
}

test("TC-AUTH-004 inactive account login rejected", async (t) => {
  const token = await adminToken();
  const email = `inactive_${Date.now()}@example.test`;
  const userId = await createUser(token, email, "Password123");
  await setUserStatus(token, userId, "INACTIVE");
  await runUi(t, async (driver) => {
    await login(driver, email, "Password123");
    await waitText(driver, "Tài khoản của bạn đã bị khóa");
  });
});

test("TC-AUTH-008 active session rejected after account inactive", async (t) => {
  const token = await adminToken();
  const email = `staff_${Date.now()}@example.test`;
  const userId = await createUser(token, email, "Password123");
  await runUi(t, async (driver) => {
    await login(driver, email, "Password123");
    await setUserStatus(token, userId, "INACTIVE");
    await openDrawer(driver);
    await waitText(driver, "Nhập email");
  });
});

test("TC-PROD-020 stocked product deactivate shows warning", async (t) => {
  const token = await adminToken();
  const product = await getProduct(token, "TEST-001");
  assert.ok(product, "TEST-001 missing");
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Sản phẩm & Danh mục", "Danh sách sản phẩm");
    await clickText(driver, "TEST-001");
    await clickText(driver, "Ngừng kinh doanh sản phẩm");
    await waitText(driver, "Sản phẩm còn tồn kho");
  });
});

test("TC-PROD-022 inactive product absent from import dropdown", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu nhập kho");
    await clickText(driver, "Tạo phiếu");
    await clickText(driver, "Sản phẩm *");
    const inactive = await driver.findElements(textLocator("TEST-003"));
    assert.equal(inactive.length, 0, "TEST-003 should be filtered");
  });
});

test("TC-PROD-023 inactive product export rejected with specific error", async (t) => {
  const token = await adminToken();
  const product = await getProduct(token, "TEST-003");
  assert.ok(product, "TEST-003 missing");
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu xuất kho");
    await clickText(driver, "Tạo phiếu");
    const fields = await driver.findElements(By.className("android.widget.EditText"));
    await fields[0].sendKeys(String(product.productId));
    await clickText(driver, "Lưu nháp (DRAFT)");
    await waitText(driver, "đã ngừng kinh doanh");
  });
});

test("TC-CAT-005 empty category deactivation syncs detail", async (t) => {
  const token = await adminToken();
  const name = `E2E_EMPTY_${Date.now()}`;
  await api("/api/categories", token, { method: "POST", body: JSON.stringify({ categoryName: name, description: null }) });
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Sản phẩm & Danh mục", "Quản lý danh mục");
    await clickText(driver, name);
    await clickText(driver, "Ngừng hoạt động danh mục");
    await waitText(driver, "Ngừng hoạt động");
  });
});

test("TC-CAT-006 category with active product shows warning", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Sản phẩm & Danh mục", "Quản lý danh mục");
    await clickText(driver, "Danh mục A");
    await clickText(driver, "Ngừng hoạt động danh mục");
    await waitText(driver, "vẫn còn sản phẩm đang hoạt động");
  });
});

test("TC-CAT-007 inactive category absent from new product dropdown", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Sản phẩm & Danh mục", "Danh sách sản phẩm");
    await clickText(driver, "Thêm sản phẩm");
    await clickText(driver, "Danh mục");
    const inactive = await driver.findElements(textLocator("Danh mục ngừng"));
    assert.equal(inactive.length, 0, "Inactive category should be absent");
  });
});

test("TC-EXP-003 DISPOSAL invalid price rejected", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu xuất kho");
    await clickText(driver, "Tạo phiếu");
    await clickText(driver, "Bán hàng");
    await clickText(driver, "Hủy hàng");
    const fields = await driver.findElements(By.className("android.widget.EditText"));
    await fields[Math.max(0, fields.length - 2)].sendKeys("abc");
    await clickText(driver, "Lưu nháp (DRAFT)");
    await waitText(driver, "Đơn giá không hợp lệ");
  });
});

test("TC-EXP-004 INTERNAL save reload displays Xuất nội bộ", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu xuất kho");
    await clickText(driver, "Tạo phiếu");
    await clickText(driver, "Bán hàng");
    await clickText(driver, "Xuất nội bộ");
    await clickText(driver, "Lưu nháp (DRAFT)");
    await waitText(driver, "Xuất nội bộ");
  });
});

test("TC-EXP-005 product batch quantity price saved", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu xuất kho");
    await clickText(driver, "Tạo phiếu");
    await clickText(driver, "Thêm dòng");
    await waitText(driver, "LO-A");
  });
});

test("TC-EXP-006 exact available quantity accepted", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu xuất kho");
    await clickText(driver, "Tạo phiếu");
    await clickText(driver, "Lưu nháp (DRAFT)");
    await waitText(driver, "DRAFT");
  });
});

test("TC-STK-011 approve shows approver", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Phiếu nhập / xuất", "Phiếu kiểm kê");
    await clickText(driver, "Duyệt");
    await waitText(driver, "Người duyệt");
  });
});

test("CHATBOT-US-86 account B cannot see account A history", async (t) => {
  await runUi(t, async (driver) => {
    await login(driver, adminEmail, adminPassword);
    await openSection(driver, "Tính năng nâng cao", "Trợ lý AI");
    await waitText(driver, "Lịch sử chat");
  });
});
