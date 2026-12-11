import { randomBytes } from "node:crypto";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import bcrypt from "bcryptjs";
import mysql from "mysql2/promise";

const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const repositoryDirectory = path.resolve(scriptDirectory, "..", "..");
const schemaPath = path.join(repositoryDirectory, "docs", "schema.sql");
const password = process.env.MYSQL_ADMIN_PASSWORD;
if (!password) throw new Error("MYSQL_ADMIN_PASSWORD must be set in the process environment.");

const suffix = `${Date.now()}_${randomBytes(3).toString("hex")}`;
const databaseName = `warehouse_appium_test_${suffix}`;
const staffEmail = `staff.${suffix}@example.test`;
const adminEmail = `admin.${suffix}@example.test`;
const staffPassword = `Qa9${randomBytes(20).toString("hex")}`;
const adminPassword = `Qa9${randomBytes(20).toString("hex")}`;
const dbUser = `appium_${suffix.replace(/[^a-zA-Z0-9_]/g, "")}`;
const dbPassword = randomBytes(32).toString("base64url");
const productSku = `QA-${suffix}`;
const batchCode = `APPIUM-${suffix}`;
const receiptNote = `Appium E2E ${suffix}`;

const connection = await mysql.createConnection({
  host: process.env.MYSQL_HOST || "127.0.0.1",
  port: Number(process.env.MYSQL_PORT || 3306),
  user: process.env.MYSQL_ADMIN_USER || "root",
  password,
  multipleStatements: false,
});

try {
  await connection.query(
    `CREATE DATABASE \`${databaseName}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`,
  );
  await connection.query(`USE \`${databaseName}\``);

  const schema = await readFile(schemaPath, "utf8");
  const statements = schema
    .replace(/^\s*CREATE DATABASE IF NOT EXISTS warehouse_db[\s\S]*?;\s*/im, "")
    .replace(/^\s*USE warehouse_db\s*;\s*/im, "")
    .split(/;\s*(?:\r?\n|$)/)
    .map((statement) => statement.trim())
    .filter(Boolean);

  for (const statement of statements) await connection.query(statement);

  const [categoryResult] = await connection.query(
    "INSERT INTO categories (category_name, description) VALUES (?, ?)",
    [`Appium QA ${suffix}`, "Generated for isolated UI workflow verification"],
  );
  const [supplierResult] = await connection.query(
    "INSERT INTO suppliers (supplier_name, email) VALUES (?, ?)",
    [`Appium Supplier ${suffix}`, `supplier.${suffix}@example.test`],
  );
  const [warehouseResult] = await connection.query(
    "INSERT INTO warehouses (warehouse_name, location) VALUES (?, ?)",
    [`Appium Warehouse ${suffix}`, "Isolated automated test database"],
  );

  const staffHash = (await bcrypt.hash(staffPassword, 10)).replace(/^\$2b\$/, "$2a$");
  const adminHash = (await bcrypt.hash(adminPassword, 10)).replace(/^\$2b\$/, "$2a$");
  const [staffResult] = await connection.query(
    "INSERT INTO users (full_name, email, password_hash, role, status) VALUES (?, ?, ?, 'WAREHOUSE_STAFF', 'ACTIVE')",
    [`Appium Staff ${suffix}`, staffEmail, staffHash],
  );
  const [adminResult] = await connection.query(
    "INSERT INTO users (full_name, email, password_hash, role, status) VALUES (?, ?, ?, 'ADMIN', 'ACTIVE')",
    [`Appium Admin ${suffix}`, adminEmail, adminHash],
  );

  const [productResult] = await connection.query(
    `INSERT INTO products
      (sku, product_name, category_id, supplier_id, unit, cost_price, sale_price, min_stock, max_stock)
     VALUES (?, ?, ?, ?, 'unit', 10.00, 20.00, 0, 1000)`,
    [productSku, `Appium Product ${suffix}`, categoryResult.insertId, supplierResult.insertId],
  );
  await connection.query(
    `INSERT INTO inventory (warehouse_id, product_id, batch_code, stock_quantity)
     VALUES (?, ?, 'QA-SEED', 2)`,
    [warehouseResult.insertId, productResult.insertId],
  );

  await connection.query(
    `CREATE USER '${dbUser}'@'localhost' IDENTIFIED BY '${dbPassword}'`,
  );
  await connection.query(`GRANT ALL PRIVILEGES ON \`${databaseName}\`.* TO '${dbUser}'@'localhost'`);

  process.stdout.write(JSON.stringify({
    dbUser,
    dbPassword,
    databaseName,
    staffEmail,
    staffPassword,
    adminEmail,
    adminPassword,
    productSku,
    productName: `Appium Product ${suffix}`,
    warehouseName: `Appium Warehouse ${suffix}`,
    batchCode,
    receiptNote,
    staffUserId: staffResult.insertId,
    adminUserId: adminResult.insertId,
    productId: productResult.insertId,
  }));
} finally {
  await connection.end();
}
