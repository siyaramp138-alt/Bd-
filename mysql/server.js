/**
 * BD Enterprises Indore — Secure MySQL REST API Bridge (Node.js + Express + mysql2)
 *
 * Deploy on Railway / Render / VPS / Google Cloud Run (with Cloud SQL for MySQL) over HTTPS.
 * Required server environment variables:
 *   MYSQL_HOST       (e.g. 127.0.0.1 or your MySQL host)
 *   MYSQL_PORT       (default 3306)
 *   MYSQL_DATABASE   (your MySQL database name)
 *   MYSQL_USER       (your MySQL username)
 *   MYSQL_PASSWORD   (your MySQL password)
 *   MYSQL_API_KEY    (strong secret key, min 16 characters — enter the SAME key in AI Studio Secrets)
 *   PORT             (default 3000)
 */

'use strict';

const crypto = require('crypto');
const express = require('express');
const mysql = require('mysql2/promise');

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '20mb' }));

const EXPECTED_API_KEY = (process.env.MYSQL_API_KEY || '').trim();
if (EXPECTED_API_KEY.length < 12) {
  console.error('FATAL: MYSQL_API_KEY environment variable must be set (min 12 characters).');
  process.exit(1);
}

const pool = mysql.createPool({
  host: process.env.MYSQL_HOST || '127.0.0.1',
  port: Number(process.env.MYSQL_PORT || 3306),
  database: process.env.MYSQL_DATABASE || '',
  user: process.env.MYSQL_USER || '',
  password: process.env.MYSQL_PASSWORD || '',
  waitForConnections: true,
  connectionLimit: 10,
  charset: 'utf8mb4',
});

const TABLE_SCHEMA = Object.freeze({
  bd_parties: {
    pk: 'id',
    cols: ['id', 'created_by_uid', 'created_by_name', 'name', 'mobile', 'gst_or_address', 'city', 'transport_name', 'party_type', 'opening_balance', 'created_at_millis', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: ['opening_balance', 'created_at_millis'],
    orderBy: '`name` ASC',
  },
  bd_products: {
    pk: 'id',
    cols: ['id', 'created_by_uid', 'name', 'sku', 'unit', 'category', 'sub_group', 'location', 'purchase_rate', 'selling_rate', 'gst_percent', 'stock_qty', 'min_alert_level', 'description', 'photo_base64', 'created_at_millis', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: ['purchase_rate', 'selling_rate', 'gst_percent', 'stock_qty', 'min_alert_level', 'created_at_millis'],
    orderBy: '`name` ASC',
  },
  bd_price_list_items: {
    pk: 'id',
    cols: ['id', 'created_by_uid', 'name', 'name_key', 'category', 'sub_group', 'unit', 'rate', 'gst_percent', 'mrp', 'min_order_qty', 'description', 'photo_base64', 'created_at_millis', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: ['rate', 'gst_percent', 'mrp', 'min_order_qty', 'created_at_millis'],
    orderBy: '`name` ASC',
  },
  bd_item_group_photos: {
    pk: 'id',
    cols: ['id', 'group_name', 'photo_base64', 'updated_by_uid', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: [],
    orderBy: '`group_name` ASC',
  },
  bd_stock_movements: {
    pk: 'id',
    cols: ['id', 'product_id', 'product_name', 'sku', 'unit', 'change_qty', 'movement_type', 'reason', 'performed_by_uid', 'performed_by_name', 'created_at_millis', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: ['change_qty', 'created_at_millis'],
    orderBy: '`created_at_millis` DESC',
  },
  bd_orders: {
    pk: 'id',
    cols: ['id', 'created_by_uid', 'created_by_name', 'order_number', 'document_type', 'party_id', 'party_name', 'party_mobile', 'party_gst_or_address', 'order_location', 'transport_name', 'order_date_millis', 'status', 'items', 'subtotal', 'tax_percent', 'tax_amount', 'gst_inclusive', 'discount_amount', 'grand_total', 'advance_paid', 'notes', 'photo_base64', 'photo_base64_list', 'created_at_millis', 'updated_at'],
    jsonCols: ['items', 'photo_base64_list'],
    boolCols: ['gst_inclusive'],
    numCols: ['order_date_millis', 'subtotal', 'tax_percent', 'tax_amount', 'discount_amount', 'grand_total', 'advance_paid', 'created_at_millis'],
    orderBy: '`order_date_millis` DESC',
  },
  bd_payments: {
    pk: 'id',
    cols: ['id', 'created_by_uid', 'created_by_name', 'party_id', 'party_name', 'order_id', 'order_number', 'amount', 'payment_mode', 'payment_date_millis', 'reference_note', 'created_at_millis', 'updated_at'],
    jsonCols: [],
    boolCols: [],
    numCols: ['amount', 'payment_date_millis', 'created_at_millis'],
    orderBy: '`payment_date_millis` DESC',
  },
  bd_staff: {
    pk: 'email',
    cols: ['email', 'name', 'role', 'active', 'permissions', 'added_by_email', 'created_at_millis', 'updated_at'],
    jsonCols: ['permissions'],
    boolCols: ['active'],
    numCols: ['created_at_millis'],
    orderBy: '`email` ASC',
  },
  bd_chat_messages: {
    pk: 'id',
    cols: ['id', 'sender_uid', 'sender_email', 'sender_name', 'sender_role', 'text', 'photo_base64', 'audio_base64', 'audio_duration_sec', 'reply_to_id', 'reply_to_sender_name', 'reply_to_text', 'order_id', 'order_number', 'order_party_name', 'seen_by_uids', 'seen_by_names', 'created_at_millis', 'updated_at'],
    jsonCols: ['seen_by_uids', 'seen_by_names'],
    boolCols: [],
    numCols: ['audio_duration_sec', 'created_at_millis'],
    orderBy: '`created_at_millis` DESC',
  },
});

function constantTimeEquals(a, b) {
  const bufA = Buffer.from(a, 'utf8');
  const bufB = Buffer.from(b, 'utf8');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function requireApiKey(req, res, next) {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('Cache-Control', 'no-store');
  let provided = (req.header('x-api-key') || '').trim();
  if (!provided) {
    const auth = (req.header('authorization') || '').trim();
    if (auth.startsWith('Bearer ')) {
      provided = auth.slice(7).trim();
    }
  }
  if (!provided || !constantTimeEquals(EXPECTED_API_KEY, provided)) {
    return res.status(401).json({ ok: false, error: 'Unauthorized: invalid or missing API key.' });
  }
  return next();
}

function hydrateRow(table, row) {
  const meta = TABLE_SCHEMA[table];
  const out = { ...row };
  for (const col of meta.jsonCols) {
    if (typeof out[col] === 'string') {
      try {
        out[col] = JSON.parse(out[col]);
      } catch {
        out[col] = col === 'permissions' ? {} : [];
      }
    }
  }
  for (const col of meta.boolCols) {
    if (col in out) {
      out[col] = Number(out[col]) !== 0;
    }
  }
  for (const col of meta.numCols) {
    if (out[col] !== null && out[col] !== undefined && out[col] !== '') {
      out[col] = Number(out[col]);
    }
  }
  return out;
}

async function fetchTable(table, limit = null) {
  const meta = TABLE_SCHEMA[table];
  const colsSql = meta.cols.map((c) => `\`${c}\``).join(', ');
  let sql = `SELECT ${colsSql} FROM \`${table}\` ORDER BY ${meta.orderBy}`;
  if (limit !== null) {
    const safeLimit = Math.max(1, Math.min(1000, Math.floor(limit)));
    sql += ` LIMIT ${safeLimit}`;
  }
  const [rows] = await pool.query(sql);
  return rows.map((r) => hydrateRow(table, r));
}

async function handleApiRequest(req, res) {
  const action = String(req.query.action || 'health').trim();
  try {
    if (action === 'health') {
      const missing = [];
      for (const tbl of Object.keys(TABLE_SCHEMA)) {
        const [rows] = await pool.execute(
          'SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ? LIMIT 1',
          [tbl]
        );
        if (rows.length === 0) missing.push(tbl);
      }
      return res.json({ ok: true, schema_ready: missing.length === 0, missing_tables: missing });
    }

    if (action === 'snapshot') {
      const [
        parties,
        products,
        priceListItems,
        itemGroupPhotos,
        stockMovements,
        orders,
        payments,
        staff,
        chatMessages,
      ] = await Promise.all([
        fetchTable('bd_parties'),
        fetchTable('bd_products'),
        fetchTable('bd_price_list_items'),
        fetchTable('bd_item_group_photos'),
        fetchTable('bd_stock_movements', 300),
        fetchTable('bd_orders'),
        fetchTable('bd_payments'),
        fetchTable('bd_staff'),
        fetchTable('bd_chat_messages', 300),
      ]);
      return res.json({
        ok: true,
        parties,
        products,
        price_list_items: priceListItems,
        item_group_photos: itemGroupPhotos,
        stock_movements: stockMovements,
        orders,
        payments,
        staff,
        chat_messages: chatMessages.reverse(),
      });
    }

    if (action === 'recent') {
      const orderLimit = Math.max(1, Math.min(300, Number(req.query.order_limit || 80)));
      const chatLimit = Math.max(1, Math.min(300, Number(req.query.chat_limit || 160)));
      const [orders, chatMessages] = await Promise.all([
        fetchTable('bd_orders', orderLimit),
        fetchTable('bd_chat_messages', chatLimit),
      ]);
      return res.json({ ok: true, orders, chat_messages: chatMessages.reverse() });
    }

    if (action === 'staff') {
      const email = String(req.query.email || '').trim().toLowerCase();
      if (!email) {
        return res.status(400).json({ ok: false, error: 'Missing email parameter.' });
      }
      const colsSql = TABLE_SCHEMA.bd_staff.cols.map((c) => `\`${c}\``).join(', ');
      const [rows] = await pool.execute(
        `SELECT ${colsSql} FROM \`bd_staff\` WHERE \`email\` = ? LIMIT 1`,
        [email]
      );
      return res.json({
        ok: true,
        staff: rows.length > 0 ? hydrateRow('bd_staff', rows[0]) : null,
      });
    }

    if (action === 'upsert') {
      if (req.method !== 'POST') {
        return res.status(405).json({ ok: false, error: 'POST required for upsert.' });
      }
      const table = String(req.query.table || '').trim();
      const meta = TABLE_SCHEMA[table];
      if (!meta) {
        return res.status(400).json({ ok: false, error: 'Invalid table name.' });
      }
      const body = req.body;
      const rows = Array.isArray(body) ? body : (body && typeof body === 'object' ? [body] : null);
      if (!rows) {
        return res.status(400).json({ ok: false, error: 'Expected JSON array of rows.' });
      }
      if (rows.length === 0) {
        return res.json({ ok: true, upserted: 0 });
      }

      const colsSql = meta.cols.map((c) => `\`${c}\``).join(', ');
      const placeholders = meta.cols.map(() => '?').join(', ');
      const updates = meta.cols
        .filter((c) => c !== meta.pk)
        .map((c) => `\`${c}\` = VALUES(\`${c}\`)`)
        .join(', ');
      const sql = `INSERT INTO \`${table}\` (${colsSql}) VALUES (${placeholders}) ON DUPLICATE KEY UPDATE ${updates}`;

      const conn = await pool.getConnection();
      let upserted = 0;
      try {
        await conn.beginTransaction();
        for (const row of rows) {
          if (!row || typeof row !== 'object') continue;
          let pkVal = String(row[meta.pk] ?? '').trim();
          if (meta.pk === 'email') pkVal = pkVal.toLowerCase();
          if (!pkVal) continue;

          const params = meta.cols.map((col) => {
            const val = row[col];
            if (col === meta.pk) return pkVal;
            if (meta.jsonCols.includes(col)) {
              if (typeof val === 'string') return val;
              if (val && typeof val === 'object') return JSON.stringify(val);
              return col === 'permissions' ? '{}' : '[]';
            }
            if (meta.boolCols.includes(col)) return val ? 1 : 0;
            if (meta.numCols.includes(col)) {
              const n = Number(val);
              return Number.isFinite(n) ? n : 0;
            }
            return val === null || val === undefined ? '' : String(val);
          });
          await conn.execute(sql, params);
          upserted++;
        }
        await conn.commit();
      } catch (err) {
        await conn.rollback();
        throw err;
      } finally {
        conn.release();
      }
      return res.json({ ok: true, upserted });
    }

    if (action === 'delete') {
      if (req.method !== 'POST' && req.method !== 'DELETE') {
        return res.status(405).json({ ok: false, error: 'POST or DELETE required.' });
      }
      const table = String(req.query.table || '').trim();
      const meta = TABLE_SCHEMA[table];
      if (!meta) {
        return res.status(400).json({ ok: false, error: 'Invalid table name.' });
      }
      if (table === 'bd_item_group_photos') {
        return res.status(403).json({ ok: false, error: 'Saved item group photos cannot be deleted.' });
      }
      let id = String(req.query.id || (req.body && req.body.id) || '').trim();
      if (!id) {
        return res.status(400).json({ ok: false, error: 'Missing id parameter.' });
      }
      if (meta.pk === 'email') id = id.toLowerCase();
      const [result] = await pool.execute(
        `DELETE FROM \`${table}\` WHERE \`${meta.pk}\` = ?`,
        [id]
      );
      return res.json({ ok: true, deleted: result.affectedRows || 0 });
    }

    return res.status(400).json({ ok: false, error: 'Unknown action.' });
  } catch (err) {
    if (err && err.code === 'ER_NO_SUCH_TABLE') {
      return res.status(404).json({ ok: false, error: 'MySQL table missing. Import mysql/schema.sql first.' });
    }
    return res.status(500).json({ ok: false, error: 'Database operation failed.' });
  }
}

app.all('/', requireApiKey, handleApiRequest);
app.all('/api', requireApiKey, handleApiRequest);

const PORT = Number(process.env.PORT || 3000);
app.listen(PORT, () => {
  console.log(`BD Enterprises MySQL API listening on port ${PORT}`);
});
