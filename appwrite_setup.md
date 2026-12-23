# Appwrite Setup Guide (BD Enterprises Indore)

- **Endpoint:** `https://sgp.cloud.appwrite.io/v1`
- **Project ID:** `6b2b677f000210a2cde1`
- **Database ID:** `bd_ent_db`

## 1. Create Database
1. Open **Appwrite Console** → select project `6b2b677f000210a2cde1`.
2. Go to **Databases** → **Create database**.
3. Set **Database ID** to exactly: `bd_ent_db`.

## 2. Create Collections & Attributes
Every collection stores indexed filter fields plus `payload_json` (String, size `1000000`, required) for lossless real-time sync of all line items, discounts, firms, delivery metadata, and photos.

| Collection ID | Attributes (name : type / size) | Indexes |
| --- | --- | --- |
| `orders` | `order_number` (string 64), `document_type` (string 32), `party_name` (string 128), `order_location` (string 160), `status` (string 32), `grand_total` (double), `created_by_uid` (string 128), `delivery_boy_id` (string 128), `updated_at` (string 64), `payload_json` (string 1000000) | `created_by_uid` (key), `delivery_boy_id` (key) |
| `parties` | `name` (string 128), `city` (string 80), `updated_at` (string 64), `payload_json` (string 1000000) | — |
| `products` | `name` (string 160), `category` (string 120), `stock_qty` (double), `updated_at` (string 64), `payload_json` (string 1000000) | — |
| `price_list_items` | `name` (string 160), `category` (string 120), `rate` (double), `updated_at` (string 64), `payload_json` (string 1000000) | — |
| `item_group_photos` | `group_name` (string 160), `updated_at` (string 64), `payload_json` (string 1000000) | — |
| `stock_movements` | `product_id` (string 128), `movement_type` (string 40), `updated_at` (string 64), `payload_json` (string 1000000) | — |
| `payments` | `party_name` (string 128), `order_id` (string 128), `amount` (double), `created_by_uid` (string 128), `updated_at` (string 64), `payload_json` (string 1000000) | `created_by_uid` (key) |
| `staff` | `email` (string 128), `name` (string 128), `role` (string 32), `active` (boolean), `updated_at` (string 64), `payload_json` (string 1000000) | `email` (key) |
| `chat_messages` | `sender_uid` (string 128), `order_id` (string 128), `updated_at` (string 64), `payload_json` (string 1000000) | — |

## 3. Android Platform Registration & Security
1. In **Appwrite Console → Overview → Add Platform → Android**:
   - **Package name:** `com.aistudio.bdent.k7m4vx`
2. Configure **Collection Permissions** appropriately in Appwrite Console.
   - **Important:** Do **not** embed an Appwrite server API key inside the Android APK. Because the app currently authenticates via Firebase Google Sign-In, tighten collection access with Appwrite Auth sessions / JWT exchange before opening the app publicly.
