const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const { Builder, By } = require('selenium-webdriver');

const projectRoot = path.resolve(__dirname, '..', '..');
const appPath = path.resolve(
  process.env.ANDROID_APP_PATH ||
    path.join(projectRoot, 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk')
);
const appiumServerUrl = process.env.APPIUM_SERVER_URL || 'http://127.0.0.1:4723';
const timeoutMs = 12_000;

function xpathLiteral(value) {
  if (!value.includes("'")) return `'${value}'`;
  if (!value.includes('"')) return `"${value}"`;
  return `concat(${value.split("'").map((part, index) =>
    `${index ? `, "'", ` : ''}'${part}'`
  ).join('')})`;
}

function textLocator(text) {
  const literal = xpathLiteral(text);
  return By.xpath(`//*[@text=${literal} or @content-desc=${literal}]`);
}

async function visibleText(driver, text) {
  const elements = await driver.findElements(textLocator(text));
  return elements[0] || null;
}

async function scrollMenu(driver) {
  const { width, height } = await driver.manage().window().getRect();
  await driver.executeScript('mobile: scrollGesture', {
    left: Math.floor(width * 0.05),
    top: Math.floor(height * 0.15),
    width: Math.floor(width * 0.9),
    height: Math.floor(height * 0.72),
    direction: 'down',
    percent: 0.65
  });
}

async function scrollSheetToBottom(driver) {
  const { width, height } = await driver.manage().window().getRect();
  await driver.executeScript('mobile: swipeGesture', {
    left: Math.floor(width * 0.08),
    top: Math.floor(height * 0.4),
    width: Math.floor(width * 0.84),
    height: Math.floor(height * 0.5),
    direction: 'up',
    percent: 0.65
  });
}

async function clickText(driver, text) {
  for (let attempt = 0; attempt < 5; attempt += 1) {
    const element = await visibleText(driver, text);
    if (element) {
      await element.click();
      return;
    }
    await scrollMenu(driver);
  }
  throw new Error(`Không tìm thấy phần tử hiển thị có text/content-description: ${text}`);
}

async function clickLastText(driver, text) {
  const elements = await driver.findElements(textLocator(text));
  const element = elements[elements.length - 1];
  if (!element) throw new Error(`Không tìm thấy phần tử có text/content-description: ${text}`);
  await element.click();
}

function textContainingLocator(text) {
  const literal = xpathLiteral(text);
  return By.xpath(`//*[contains(@text, ${literal}) or contains(@content-desc, ${literal})]`);
}

async function clickTextContaining(driver, text) {
  for (let attempt = 0; attempt < 5; attempt += 1) {
    const elements = await driver.findElements(textContainingLocator(text));
    if (elements.length > 0) {
      await elements[0].click();
      return;
    }
    await scrollMenu(driver);
  }
  throw new Error(`Không tìm thấy nội dung chứa: ${text}`);
}

async function waitForTextContaining(driver, text, timeout = timeoutMs) {
  return driver.wait(async () => {
    const elements = await driver.findElements(textContainingLocator(text));
    return elements[0] || false;
  }, timeout, `Không thấy nội dung chứa: ${text}`);
}

async function waitForAnyText(driver, texts, timeout = timeoutMs) {
  return driver.wait(async () => {
    for (const text of texts) {
      const element = await visibleText(driver, text);
      if (element) return element;
    }
    return false;
  }, timeout, `Không thấy nội dung nào trong: ${texts.join(', ')}`);
}

async function waitForText(driver, text, timeout = timeoutMs) {
  return driver.wait(async () => visibleText(driver, text), timeout, `Không thấy nội dung: ${text}`);
}

async function createDriver(t) {
  if (!fs.existsSync(appPath)) {
    throw new Error(`Không tìm thấy APK: ${appPath}. Hãy build :app:assembleDebug trước.`);
  }

  const capabilities = {
    platformName: 'Android',
    'appium:automationName': 'UiAutomator2',
    'appium:deviceName': process.env.ANDROID_DEVICE_NAME || 'Android Emulator',
    'appium:app': appPath,
    'appium:appPackage': 'com.sis.android',
    'appium:appActivity': '.MainActivity',
    'appium:fullReset': true,
    'appium:autoGrantPermissions': true,
    'appium:adbExecTimeout': 60_000,
    'appium:disableWindowAnimation': true,
    'appium:newCommandTimeout': 180
  };
  if (process.env.ANDROID_UDID) capabilities['appium:udid'] = process.env.ANDROID_UDID;

  const driver = await new Builder()
    .usingServer(appiumServerUrl)
    .withCapabilities(capabilities)
    .forBrowser('')
    .build();
  t.after(async () => driver.quit());
  await driver.manage().setTimeouts({ implicit: 0 });
  const compatibilityButton = await visibleText(driver, "Don't Show Again");
  if (compatibilityButton) await compatibilityButton.click();
  await waitForText(driver, 'Chào mừng trở lại', 30_000);
  return driver;
}

async function login(driver, role, email, password) {
  await clickText(driver, role === 'ADMIN' ? 'ADMIN' : 'NHÂN VIÊN');
  const fields = await driver.wait(async () => {
    const found = await driver.findElements(By.className('android.widget.EditText'));
    return found.length >= 2 ? found : false;
  }, timeoutMs, 'Không tìm thấy hai trường email và mật khẩu');

  await fields[0].sendKeys(email);
  await fields[1].sendKeys(password);
  await driver.executeScript('mobile: hideKeyboard');
  await clickText(driver, 'Đăng nhập');
  await waitForText(driver, 'Menu', 30_000);
}

async function openInventorySection(driver, destination) {
  await clickText(driver, 'Menu');
  const listEntry = await driver.findElements(textLocator('Danh sách tồn kho'));
  if (listEntry.length === 0) {
    await clickText(driver, 'Quản lý tồn kho');
  }
  await clickText(driver, destination);
}

async function returnToInventoryList(driver) {
  await clickText(driver, 'Quay lại');
  await waitForText(driver, 'Tồn kho');
}

const adminCredentials = {
  email: process.env.SIS_ADMIN_EMAIL,
  password: process.env.SIS_ADMIN_PASSWORD
};
const staffCredentials = {
  email: process.env.SIS_STAFF_EMAIL,
  password: process.env.SIS_STAFF_PASSWORD
};
const sampleInventoryProduct = process.env.SIS_TEST_INVENTORY_PRODUCT;
const sampleTransactionId = process.env.SIS_TEST_TRANSACTION_ID || process.env.SIS_TEST_TRANSACTION_CODE;

test('login form rejects empty and malformed email values', { timeout: 90_000 }, async (t) => {
  const driver = await createDriver(t);
  await clickText(driver, 'Đăng nhập');
  await waitForText(driver, 'Vui lòng nhập email.');

  const fields = await driver.findElements(By.className('android.widget.EditText'));
  assert.ok(fields.length >= 2, 'Login must show email and password fields');
  await fields[0].sendKeys('not-an-email');
  await fields[1].sendKeys('test-password');
  await driver.executeScript('mobile: hideKeyboard');
  await clickText(driver, 'Đăng nhập');
  await waitForText(driver, 'Email không hợp lệ.');
});

test('UC29: inventory list shows the sample product, lot, stock and availability', {
  skip: !adminCredentials.email || !adminCredentials.password || !sampleInventoryProduct,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);

  await openInventorySection(driver, 'Danh sách tồn kho');
  await waitForText(driver, 'Danh sách tồn kho');
  await waitForText(driver, 'Tìm theo SKU, tên sản phẩm...');
  await waitForText(driver, sampleInventoryProduct);
  await waitForTextContaining(driver, 'Lô:');
  await waitForText(driver, 'Tồn kho');
  await waitForText(driver, 'Khả dụng');
  await clickText(driver, 'Còn hàng');
  await clickText(driver, 'Hết hàng');
  await clickText(driver, 'Có giữ chỗ');
});

test('UC34-35: alerts show low-stock and over-stock lists', {
  skip: !adminCredentials.email || !adminCredentials.password,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openInventorySection(driver, 'Cảnh báo tồn kho');

  await waitForText(driver, 'Cảnh báo tồn kho');
  await waitForText(driver, 'Danh sách tồn thấp');
  await clickLastText(driver, 'Vượt mức');
  await waitForText(driver, 'Danh sách vượt mức');
});

test('UC36: stock ledger exposes period and warehouse filters', {
  skip: !adminCredentials.email || !adminCredentials.password,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openInventorySection(driver, 'Sổ ghi nhận');
  await waitForText(driver, 'Sổ ghi nhận tồn kho');

  await clickText(driver, 'Mở bộ lọc');
  await waitForText(driver, 'Từ ngày');
  await waitForText(driver, 'Đến ngày');
  await waitForText(driver, 'Kho');
  await waitForText(driver, 'Danh mục');
  await waitForText(driver, 'Tìm theo SKU hoặc tên sản phẩm');
});

test('UC39: admin valuation shows current-cost summary', {
  skip: !adminCredentials.email || !adminCredentials.password,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openInventorySection(driver, 'Định giá tồn kho');

  await waitForText(driver, 'Giá trị tồn kho');
  await waitForTextContaining(driver, 'không phản ánh giá vốn lịch sử');
  await waitForText(driver, 'Tổng số lượng');
  await waitForText(driver, 'Tổng giá trị');
});

test('WAREHOUSE_STAFF can view thresholds read-only but not valuation', {
  skip: !staffCredentials.email || !staffCredentials.password,
  timeout: 240_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'WAREHOUSE_STAFF', staffCredentials.email, staffCredentials.password);

  await openInventorySection(driver, 'Danh sách tồn kho');
  await waitForText(driver, 'Tồn kho');
  await openInventorySection(driver, 'Cảnh báo tồn kho');
  await waitForText(driver, 'Cảnh báo tồn kho');
  await returnToInventoryList(driver);

  await openInventorySection(driver, 'Ngưỡng tồn kho');
  await waitForText(driver, 'Thiết lập ngưỡng');
  await waitForText(driver, 'Tồn tối thiểu');
  await waitForText(driver, 'Tồn tối đa');
  assert.equal((await driver.findElements(textLocator('Lưu ngưỡng'))).length, 0,
    'Staff may view thresholds but must not be offered the save action');
  await returnToInventoryList(driver);

  await clickText(driver, 'Menu');
  const listEntry = await driver.findElements(textLocator('Danh sách tồn kho'));
  if (listEntry.length === 0) {
    await clickText(driver, 'Quản lý tồn kho');
  }
  assert.equal((await driver.findElements(textLocator('Định giá tồn kho'))).length, 0,
    'Staff must not see the admin-only valuation menu entry');
  await clickText(driver, 'Sổ ghi nhận');
  await waitForText(driver, 'Sổ ghi nhận tồn kho');
});

async function openTransactionHistory(driver) {
  await openInventorySection(driver, 'Lịch sử biến động');
  await waitForText(driver, 'Lịch sử biến động');
}

test('UC30-32: inventory row opens detail and validates reserved quantity', {
  skip: !adminCredentials.email || !adminCredentials.password || !sampleInventoryProduct,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openInventorySection(driver, 'Danh sách tồn kho');
  await clickText(driver, sampleInventoryProduct);

  await waitForText(driver, 'Chi tiết tồn kho');
  await waitForText(driver, 'Dòng tồn đang xem');
  await waitForText(driver, 'Ngày sản xuất');
  await waitForText(driver, 'Hạn sử dụng');
  await waitForText(driver, 'Khả dụng = Tồn thực tế − Giữ chỗ');
  await clickText(driver, 'Cập nhật giữ chỗ');
  await waitForText(driver, 'Số lượng giữ chỗ mới');

  const fields = await driver.findElements(By.className('android.widget.EditText'));
  assert.ok(fields.length > 0, 'Reservation form must expose an editable quantity');
  const reservedField = fields[fields.length - 1];
  await reservedField.clear();
  await reservedField.sendKeys('-1');
  await driver.executeScript('mobile: hideKeyboard');
  await waitForText(driver, 'Số lượng giữ chỗ không được âm.');

  await reservedField.clear();
  await reservedField.sendKeys('999999999');
  await driver.executeScript('mobile: hideKeyboard');
  await waitForText(driver, 'Số lượng giữ chỗ không được vượt tồn thực tế.');
});

test('UC33: admin threshold form rejects maximum below minimum', {
  skip: !adminCredentials.email || !adminCredentials.password,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openInventorySection(driver, 'Cảnh báo tồn kho');
  await clickText(driver, 'Ngưỡng');
  await waitForText(driver, 'Thiết lập ngưỡng');

  const fields = await driver.wait(async () => {
    const found = await driver.findElements(By.className('android.widget.EditText'));
    return found.length >= 4 ? found : false;
  }, timeoutMs, 'Cần ít nhất một sản phẩm để kiểm tra validation ngưỡng');
  const minimumField = fields[2];
  const maximumField = fields[3];
  await minimumField.clear();
  await minimumField.sendKeys('10');
  await maximumField.clear();
  await maximumField.sendKeys('1');
  await driver.executeScript('mobile: hideKeyboard');
  await waitForText(driver, 'Phải >= tối thiểu');
});

test('UC37: transaction history filters by product, warehouse, type, dates, status and user', {
  skip: !adminCredentials.email || !adminCredentials.password,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openTransactionHistory(driver);
  await clickText(driver, 'Lọc');
  await waitForText(driver, 'Lọc lịch sử biến động');
  await waitForText(driver, 'Mã sản phẩm');
  await waitForText(driver, 'Mã người dùng');
  await waitForText(driver, 'Kho');
  await waitForText(driver, 'Loại phiếu');
  await waitForText(driver, 'Trạng thái');
  await waitForText(driver, 'Từ ngày (yyyy-MM-dd)');
  await waitForText(driver, 'Đến ngày (yyyy-MM-dd)');

  const fields = await driver.wait(async () => {
    const found = await driver.findElements(By.className('android.widget.EditText'));
    return found.length >= 7 ? found : false;
  }, timeoutMs, 'Cần các trường lọc ngày của lịch sử giao dịch');
  const fromDateField = fields[5];
  const toDateField = fields[6];
  const toDate = new Date();
  const fromDate = new Date(toDate.getTime() - 7 * 24 * 60 * 60 * 1000);
  await fromDateField.clear();
  await fromDateField.sendKeys(fromDate.toISOString().slice(0, 10));
  await toDateField.clear();
  await toDateField.sendKeys(toDate.toISOString().slice(0, 10));
  await driver.executeScript('mobile: hideKeyboard');
  await scrollSheetToBottom(driver);
  await clickText(driver, 'Áp dụng');
  await driver.wait(async () => (await driver.findElements(textLocator('Lọc lịch sử biến động'))).length === 0,
    timeoutMs, 'Bộ lọc phải đóng sau khi áp dụng khoảng ngày hợp lệ');
});

test('UC38: transaction trace shows header, status and product lines', {
  skip: !adminCredentials.email || !adminCredentials.password || !sampleTransactionId,
  timeout: 180_000
}, async (t) => {
  const driver = await createDriver(t);
  await login(driver, 'ADMIN', adminCredentials.email, adminCredentials.password);
  await openTransactionHistory(driver);
  await clickTextContaining(driver, `Phiếu #${sampleTransactionId}`);
  await waitForText(driver, `Truy vết phiếu #${sampleTransactionId}`);
  await waitForText(driver, 'Tạo lúc');
  await waitForText(driver, 'Kho');
  await waitForText(driver, 'Người lập');
  await waitForAnyText(driver, ['Nháp', 'Chờ duyệt', 'Đã duyệt', 'Hoàn tất', 'Từ chối', 'Đã hủy']);
  await waitForText(driver, 'Chi tiết sản phẩm');
  await waitForTextContaining(driver, 'dòng');
  await waitForText(driver, 'Tổng số lượng');
  await waitForText(driver, 'Tổng giá trị');
});
