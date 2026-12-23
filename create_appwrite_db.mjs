// BD Enterprises Indore — Automatic Appwrite Database & Collections Setup Script
// Works on Windows (PowerShell/CMD), macOS, and Linux with Node.js 18+.
//
// Usage (PowerShell on Windows):
//   $env:APPWRITE_API_KEY="YOUR_APPWRITE_API_KEY"
//   node create_appwrite_db.mjs
//
// Usage (macOS / Linux / Git Bash):
//   APPWRITE_API_KEY="YOUR_APPWRITE_API_KEY" node create_appwrite_db.mjs
//
// Required API Key Scopes in Appwrite Console (Settings -> API Keys):
//   databases.read, databases.write, collections.read, collections.write,
//   attributes.read, attributes.write, indexes.read, indexes.write
// (Delete this temporary API key from Appwrite Console after setup finishes.)

const ENDPOINT = "https://sgp.cloud.appwrite.io/v1";
const PROJECT_ID = "6b2b677f000210a2cde1";
const DATABASE_ID = "bd_ent_db";
const API_KEY = (process.env.APPWRITE_API_KEY || "").trim();

if (!API_KEY || API_KEY.startsWith("YOUR_")) {
  console.error("ERROR: Set APPWRITE_API_KEY environment variable first.");
  process.exit(1);
}

const HEADERS = {
  "X-Appwrite-Project": PROJECT_ID,
  "X-Appwrite-Key": API_KEY,
  "Content-Type": "application/json",
  Accept: "application/json",
};

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function apiPost(path, body, label) {
  const res = await fetch(`${ENDPOINT}${path}`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify(body),
  });
  if (res.status === 409) {
    console.log(`  [EXISTS] ${label}`);
    return true;
  }
  if (!res.ok) {
    const errText = await res.text().catch(() => "");
    throw new Error(`${label} failed (${res.status}): ${errText.slice(0, 240)}`);
  }
  console.log(`  [OK]     ${label}`);
  return true;
}

async function waitForAttributeAvailable(colId, key) {
  for (let i = 0; i < 30; i++) {
    const res = await fetch(
      `${ENDPOINT}/databases/${DATABASE_ID}/collections/${colId}/attributes/${encodeURIComponent(key)}`,
      { headers: HEADERS }
    );
    if (res.ok) {
      const json = await res.json();
      if (json.status === "available") return true;
      if (json.status === "failed") {
        throw new Error(`Attribute ${colId}.${key} failed: ${json.error || "unknown"}`);
      }
    }
    await sleep(1000);
  }
  console.warn(`  [WARN]   Timed out waiting for ${colId}.${key} to become available.`);
  return false;
}

const s = (key, size) => ({ type: "string", key, size });
const f = (key) => ({ type: "float", key });
const b = (key) => ({ type: "boolean", key });

const COLLECTIONS = [
  {
    id: "orders",
    name: "Orders",
    attrs: [
      s("order_number", 64),
      s("document_type", 32),
      s("party_name", 128),
      s("order_location", 160),
      s("status", 32),
      f("grand_total"),
      s("created_by_uid", 128),
      s("delivery_boy_id", 128),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: ["created_by_uid", "delivery_boy_id"],
  },
  {
    id: "parties",
    name: "Parties",
    attrs: [s("name", 128), s("city", 80), s("updated_at", 64), s("payload_json", 1000000)],
    indexes: [],
  },
  {
    id: "products",
    name: "Products",
    attrs: [
      s("name", 160),
      s("category", 120),
      f("stock_qty"),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: [],
  },
  {
    id: "price_list_items",
    name: "Price List Items",
    attrs: [
      s("name", 160),
      s("category", 120),
      f("rate"),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: [],
  },
  {
    id: "item_group_photos",
    name: "Item Group Photos",
    attrs: [s("group_name", 160), s("updated_at", 64), s("payload_json", 1000000)],
    indexes: [],
  },
  {
    id: "stock_movements",
    name: "Stock Movements",
    attrs: [
      s("product_id", 128),
      s("movement_type", 40),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: [],
  },
  {
    id: "payments",
    name: "Payments",
    attrs: [
      s("party_name", 128),
      s("order_id", 128),
      f("amount"),
      s("created_by_uid", 128),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: ["created_by_uid"],
  },
  {
    id: "staff",
    name: "Staff",
    attrs: [
      s("email", 128),
      s("name", 128),
      s("role", 32),
      b("active"),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: ["email"],
  },
  {
    id: "chat_messages",
    name: "Chat Messages",
    attrs: [
      s("sender_uid", 128),
      s("order_id", 128),
      s("updated_at", 64),
      s("payload_json", 1000000),
    ],
    indexes: [],
  },
];

async function main() {
  console.log(`Setting up Appwrite database '${DATABASE_ID}' on project '${PROJECT_ID}'...`);
  await apiPost("/databases", { databaseId: DATABASE_ID, name: "BD Enterprises DB" }, `Database ${DATABASE_ID}`);

  for (const col of COLLECTIONS) {
    console.log(`\nCollection: ${col.id}`);
    await apiPost(
      `/databases/${DATABASE_ID}/collections`,
      {
        collectionId: col.id,
        name: col.name,
        documentSecurity: false,
        permissions: [],
      },
      `Collection ${col.id}`
    );

    for (const attr of col.attrs) {
      if (attr.type === "string") {
        await apiPost(
          `/databases/${DATABASE_ID}/collections/${col.id}/attributes/string`,
          { key: attr.key, size: attr.size, required: false },
          `Attr ${col.id}.${attr.key} (string ${attr.size})`
        );
      } else if (attr.type === "float") {
        await apiPost(
          `/databases/${DATABASE_ID}/collections/${col.id}/attributes/float`,
          { key: attr.key, required: false },
          `Attr ${col.id}.${attr.key} (float)`
        );
      } else if (attr.type === "boolean") {
        await apiPost(
          `/databases/${DATABASE_ID}/collections/${col.id}/attributes/boolean`,
          { key: attr.key, required: false },
          `Attr ${col.id}.${attr.key} (boolean)`
        );
      }
    }

    for (const idxAttr of col.indexes) {
      await waitForAttributeAvailable(col.id, idxAttr);
      await apiPost(
        `/databases/${DATABASE_ID}/collections/${col.id}/indexes`,
        { key: `idx_${idxAttr}`, type: "key", attributes: [idxAttr] },
        `Index ${col.id}.idx_${idxAttr}`
      );
    }
  }

  console.log("\nDONE! Database, collections, attributes, and indexes are created.");
  console.log("Next steps:");
  console.log("1. Delete your temporary setup API key from Appwrite Console -> Settings -> API Keys.");
  console.log("2. Register Android platform 'com.aistudio.bdent.k7m4vx' and configure collection permissions.");
}

main().catch((err) => {
  console.error("\nSETUP ERROR:", err.message);
  process.exit(1);
});
