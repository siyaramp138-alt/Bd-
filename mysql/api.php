<?php
/**
 * BD Enterprises Indore — Secure MySQL REST API Bridge (PHP 8+ PDO)
 *
 * Host this file on cPanel / Hostinger / GoDaddy / Apache / Nginx over HTTPS.
 * Set these server environment variables (e.g., via hosting panel or .htaccess SetEnv):
 *   MYSQL_HOST       (e.g. 127.0.0.1)
 *   MYSQL_PORT       (e.g. 3306)
 *   MYSQL_DATABASE   (your MySQL database name)
 *   MYSQL_USER       (your MySQL username)
 *   MYSQL_PASSWORD   (your MySQL password)
 *   MYSQL_API_KEY    (a strong secret key, min 16 characters — enter the SAME key in AI Studio Secrets)
 *
 * Security:
 * - Constant-time API key verification on every route.
 * - Strict table & column allowlists (no untrusted SQL identifiers).
 * - 100% parameterized PDO prepared statements.
 * - Saved item group photos cannot be deleted via API.
 */

declare(strict_types=1);

header('Content-Type: application/json; charset=utf-8');
header('X-Content-Type-Options: nosniff');
header('Cache-Control: no-store');

function respond(int $status, array $payload): never {
    http_response_code($status);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

// 1. Validate server configuration and enforce constant-time API key auth
$expectedApiKey = trim((string) (getenv('MYSQL_API_KEY') ?: ''));
if (strlen($expectedApiKey) < 12) {
    respond(500, ['ok' => false, 'error' => 'Server MYSQL_API_KEY environment variable is not configured (min 12 chars).']);
}

$providedKey = '';
if (!empty($_SERVER['HTTP_X_API_KEY'])) {
    $providedKey = trim((string) $_SERVER['HTTP_X_API_KEY']);
} elseif (!empty($_SERVER['HTTP_AUTHORIZATION']) && str_starts_with((string) $_SERVER['HTTP_AUTHORIZATION'], 'Bearer ')) {
    $providedKey = trim(substr((string) $_SERVER['HTTP_AUTHORIZATION'], 7));
}

if ($providedKey === '' || !hash_equals($expectedApiKey, $providedKey)) {
    respond(401, ['ok' => false, 'error' => 'Unauthorized: invalid or missing API key.']);
}

// 2. Connect to MySQL using PDO prepared statements
$dbHost = trim((string) (getenv('MYSQL_HOST') ?: '127.0.0.1'));
$dbPort = trim((string) (getenv('MYSQL_PORT') ?: '3306'));
$dbName = trim((string) (getenv('MYSQL_DATABASE') ?: ''));
$dbUser = trim((string) (getenv('MYSQL_USER') ?: ''));
$dbPass = (string) (getenv('MYSQL_PASSWORD') ?: '');

if ($dbName === '' || $dbUser === '') {
    respond(500, ['ok' => false, 'error' => 'Server MYSQL_DATABASE or MYSQL_USER environment variable is missing.']);
}

try {
    $dsn = sprintf('mysql:host=%s;port=%s;dbname=%s;charset=utf8mb4', $dbHost, $dbPort, $dbName);
    $pdo = new PDO($dsn, $dbUser, $dbPass, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
} catch (Throwable $e) {
    respond(503, ['ok' => false, 'error' => 'MySQL database connection failed.']);
}

// 3. Strict schema allowlist (tables, primary keys, columns, JSON & boolean & numeric metadata)
const TABLE_SCHEMA = [
    'bd_parties' => [
        'pk' => 'id',
        'cols' => ['id', 'created_by_uid', 'created_by_name', 'name', 'mobile', 'gst_or_address', 'city', 'transport_name', 'party_type', 'opening_balance', 'created_at_millis', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => ['opening_balance', 'created_at_millis'],
        'order_by' => '`name` ASC',
    ],
    'bd_products' => [
        'pk' => 'id',
        'cols' => ['id', 'created_by_uid', 'name', 'sku', 'unit', 'category', 'sub_group', 'location', 'purchase_rate', 'selling_rate', 'gst_percent', 'stock_qty', 'min_alert_level', 'description', 'photo_base64', 'created_at_millis', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => ['purchase_rate', 'selling_rate', 'gst_percent', 'stock_qty', 'min_alert_level', 'created_at_millis'],
        'order_by' => '`name` ASC',
    ],
    'bd_price_list_items' => [
        'pk' => 'id',
        'cols' => ['id', 'created_by_uid', 'name', 'name_key', 'category', 'sub_group', 'unit', 'rate', 'gst_percent', 'mrp', 'min_order_qty', 'description', 'photo_base64', 'created_at_millis', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => ['rate', 'gst_percent', 'mrp', 'min_order_qty', 'created_at_millis'],
        'order_by' => '`name` ASC',
    ],
    'bd_item_group_photos' => [
        'pk' => 'id',
        'cols' => ['id', 'group_name', 'photo_base64', 'updated_by_uid', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => [],
        'order_by' => '`group_name` ASC',
    ],
    'bd_stock_movements' => [
        'pk' => 'id',
        'cols' => ['id', 'product_id', 'product_name', 'sku', 'unit', 'change_qty', 'movement_type', 'reason', 'performed_by_uid', 'performed_by_name', 'created_at_millis', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => ['change_qty', 'created_at_millis'],
        'order_by' => '`created_at_millis` DESC',
    ],
    'bd_orders' => [
        'pk' => 'id',
        'cols' => ['id', 'created_by_uid', 'created_by_name', 'order_number', 'document_type', 'party_id', 'party_name', 'party_mobile', 'party_gst_or_address', 'order_location', 'transport_name', 'order_date_millis', 'status', 'items', 'subtotal', 'tax_percent', 'tax_amount', 'gst_inclusive', 'discount_amount', 'grand_total', 'advance_paid', 'notes', 'photo_base64', 'photo_base64_list', 'created_at_millis', 'updated_at'],
        'json_cols' => ['items', 'photo_base64_list'],
        'bool_cols' => ['gst_inclusive'],
        'num_cols' => ['order_date_millis', 'subtotal', 'tax_percent', 'tax_amount', 'discount_amount', 'grand_total', 'advance_paid', 'created_at_millis'],
        'order_by' => '`order_date_millis` DESC',
    ],
    'bd_payments' => [
        'pk' => 'id',
        'cols' => ['id', 'created_by_uid', 'created_by_name', 'party_id', 'party_name', 'order_id', 'order_number', 'amount', 'payment_mode', 'payment_date_millis', 'reference_note', 'created_at_millis', 'updated_at'],
        'json_cols' => [],
        'bool_cols' => [],
        'num_cols' => ['amount', 'payment_date_millis', 'created_at_millis'],
        'order_by' => '`payment_date_millis` DESC',
    ],
    'bd_staff' => [
        'pk' => 'email',
        'cols' => ['email', 'name', 'role', 'active', 'permissions', 'added_by_email', 'created_at_millis', 'updated_at'],
        'json_cols' => ['permissions'],
        'bool_cols' => ['active'],
        'num_cols' => ['created_at_millis'],
        'order_by' => '`email` ASC',
    ],
    'bd_chat_messages' => [
        'pk' => 'id',
        'cols' => ['id', 'sender_uid', 'sender_email', 'sender_name', 'sender_role', 'text', 'photo_base64', 'audio_base64', 'audio_duration_sec', 'reply_to_id', 'reply_to_sender_name', 'reply_to_text', 'order_id', 'order_number', 'order_party_name', 'seen_by_uids', 'seen_by_names', 'created_at_millis', 'updated_at'],
        'json_cols' => ['seen_by_uids', 'seen_by_names'],
        'bool_cols' => [],
        'num_cols' => ['audio_duration_sec', 'created_at_millis'],
        'order_by' => '`created_at_millis` DESC',
    ],
];

function hydrateRow(string $table, array $row): array {
    $meta = TABLE_SCHEMA[$table];
    foreach ($meta['json_cols'] as $col) {
        if (array_key_exists($col, $row) && is_string($row[$col])) {
            $decoded = json_decode($row[$col], true);
            if ($decoded !== null) {
                $row[$col] = $decoded;
            } else {
                $row[$col] = ($col === 'permissions') ? new stdClass() : [];
            }
        }
    }
    foreach ($meta['bool_cols'] as $col) {
        if (array_key_exists($col, $row)) {
            $row[$col] = ((int) $row[$col]) !== 0;
        }
    }
    foreach ($meta['num_cols'] as $col) {
        if (array_key_exists($col, $row) && $row[$col] !== null && $row[$col] !== '') {
            $row[$col] = str_ends_with($col, '_millis') || $col === 'audio_duration_sec'
                ? (int) $row[$col]
                : (float) $row[$col];
        }
    }
    return $row;
}

function fetchTable(PDO $pdo, string $table, ?int $limit = null): array {
    $meta = TABLE_SCHEMA[$table];
    $colsSql = implode(', ', array_map(static fn(string $c) => "`$c`", $meta['cols']));
    $sql = "SELECT $colsSql FROM `$table` ORDER BY {$meta['order_by']}";
    if ($limit !== null) {
        $safeLimit = max(1, min(1000, $limit));
        $sql .= " LIMIT $safeLimit";
    }
    $stmt = $pdo->query($sql);
    $rows = $stmt ? $stmt->fetchAll() : [];
    return array_map(static fn(array $r) => hydrateRow($table, $r), $rows);
}

$action = trim((string) ($_GET['action'] ?? 'health'));
$method = strtoupper((string) ($_SERVER['REQUEST_METHOD'] ?? 'GET'));

try {
    switch ($action) {
        case 'health': {
            $missing = [];
            $checkStmt = $pdo->prepare('SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ? LIMIT 1');
            foreach (array_keys(TABLE_SCHEMA) as $tbl) {
                $checkStmt->execute([$tbl]);
                if (!$checkStmt->fetchColumn()) {
                    $missing[] = $tbl;
                }
            }
            respond(200, [
                'ok' => true,
                'schema_ready' => count($missing) === 0,
                'missing_tables' => $missing,
            ]);
        }

        case 'snapshot': {
            respond(200, [
                'ok' => true,
                'parties' => fetchTable($pdo, 'bd_parties'),
                'products' => fetchTable($pdo, 'bd_products'),
                'price_list_items' => fetchTable($pdo, 'bd_price_list_items'),
                'item_group_photos' => fetchTable($pdo, 'bd_item_group_photos'),
                'stock_movements' => fetchTable($pdo, 'bd_stock_movements', 300),
                'orders' => fetchTable($pdo, 'bd_orders'),
                'payments' => fetchTable($pdo, 'bd_payments'),
                'staff' => fetchTable($pdo, 'bd_staff'),
                'chat_messages' => array_reverse(fetchTable($pdo, 'bd_chat_messages', 300)),
            ]);
        }

        case 'recent': {
            $orderLimit = max(1, min(300, (int) ($_GET['order_limit'] ?? 80)));
            $chatLimit = max(1, min(300, (int) ($_GET['chat_limit'] ?? 160)));
            respond(200, [
                'ok' => true,
                'orders' => fetchTable($pdo, 'bd_orders', $orderLimit),
                'chat_messages' => array_reverse(fetchTable($pdo, 'bd_chat_messages', $chatLimit)),
            ]);
        }

        case 'staff': {
            $email = strtolower(trim((string) ($_GET['email'] ?? '')));
            if ($email === '') {
                respond(400, ['ok' => false, 'error' => 'Missing email parameter.']);
            }
            $meta = TABLE_SCHEMA['bd_staff'];
            $colsSql = implode(', ', array_map(static fn(string $c) => "`$c`", $meta['cols']));
            $stmt = $pdo->prepare("SELECT $colsSql FROM `bd_staff` WHERE `email` = ? LIMIT 1");
            $stmt->execute([$email]);
            $row = $stmt->fetch();
            respond(200, [
                'ok' => true,
                'staff' => $row ? hydrateRow('bd_staff', $row) : null,
            ]);
        }

        case 'upsert': {
            if ($method !== 'POST') {
                respond(405, ['ok' => false, 'error' => 'POST required for upsert.']);
            }
            $table = trim((string) ($_GET['table'] ?? ''));
            if (!isset(TABLE_SCHEMA[$table])) {
                respond(400, ['ok' => false, 'error' => 'Invalid table name.']);
            }
            $rawBody = file_get_contents('php://input');
            if ($rawBody === false || strlen($rawBody) > 20 * 1024 * 1024) {
                respond(413, ['ok' => false, 'error' => 'Payload too large or unreadable.']);
            }
            $decoded = json_decode($rawBody, true);
            if (!is_array($decoded)) {
                respond(400, ['ok' => false, 'error' => 'Expected JSON array of rows.']);
            }
            $rows = array_is_list($decoded) ? $decoded : [$decoded];
            if (count($rows) === 0) {
                respond(200, ['ok' => true, 'upserted' => 0]);
            }

            $meta = TABLE_SCHEMA[$table];
            $cols = $meta['cols'];
            $pk = $meta['pk'];
            $colsSql = implode(', ', array_map(static fn(string $c) => "`$c`", $cols));
            $placeholders = implode(', ', array_fill(0, count($cols), '?'));
            $updateAssignments = implode(', ', array_map(
                static fn(string $c) => "`$c` = VALUES(`$c`)",
                array_filter($cols, static fn(string $c) => $c !== $pk)
            ));
            $sql = "INSERT INTO `$table` ($colsSql) VALUES ($placeholders) ON DUPLICATE KEY UPDATE $updateAssignments";
            $stmt = $pdo->prepare($sql);

            $pdo->beginTransaction();
            $upserted = 0;
            try {
                foreach ($rows as $row) {
                    if (!is_array($row)) {
                        continue;
                    }
                    $pkVal = trim((string) ($row[$pk] ?? ''));
                    if ($pk === 'email') {
                        $pkVal = strtolower($pkVal);
                    }
                    if ($pkVal === '') {
                        continue;
                    }
                    $params = [];
                    foreach ($cols as $col) {
                        $val = $row[$col] ?? null;
                        if ($col === $pk) {
                            $params[] = $pkVal;
                        } elseif (in_array($col, $meta['json_cols'], true)) {
                            if (is_string($val)) {
                                $params[] = $val;
                            } elseif (is_array($val) || is_object($val)) {
                                $params[] = json_encode($val, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES) ?: ($col === 'permissions' ? '{}' : '[]');
                            } else {
                                $params[] = ($col === 'permissions') ? '{}' : '[]';
                            }
                        } elseif (in_array($col, $meta['bool_cols'], true)) {
                            $params[] = $val ? 1 : 0;
                        } elseif (in_array($col, $meta['num_cols'], true)) {
                            $params[] = is_numeric($val) ? (str_ends_with($col, '_millis') || $col === 'audio_duration_sec' ? (int) $val : (float) $val) : 0;
                        } else {
                            $params[] = $val === null ? '' : (string) $val;
                        }
                    }
                    $stmt->execute($params);
                    $upserted++;
                }
                $pdo->commit();
            } catch (Throwable $txErr) {
                if ($pdo->inTransaction()) {
                    $pdo->rollBack();
                }
                throw $txErr;
            }
            respond(200, ['ok' => true, 'upserted' => $upserted]);
        }

        case 'delete': {
            if ($method !== 'POST' && $method !== 'DELETE') {
                respond(405, ['ok' => false, 'error' => 'POST or DELETE required.']);
            }
            $table = trim((string) ($_GET['table'] ?? ''));
            if (!isset(TABLE_SCHEMA[$table])) {
                respond(400, ['ok' => false, 'error' => 'Invalid table name.']);
            }
            if ($table === 'bd_item_group_photos') {
                respond(403, ['ok' => false, 'error' => 'Saved item group photos cannot be deleted.']);
            }
            $id = trim((string) ($_GET['id'] ?? ''));
            if ($id === '') {
                $rawBody = file_get_contents('php://input');
                $decoded = is_string($rawBody) ? json_decode($rawBody, true) : null;
                if (is_array($decoded) && isset($decoded['id'])) {
                    $id = trim((string) $decoded['id']);
                }
            }
            if ($id === '') {
                respond(400, ['ok' => false, 'error' => 'Missing id parameter.']);
            }
            $pk = TABLE_SCHEMA[$table]['pk'];
            if ($pk === 'email') {
                $id = strtolower($id);
            }
            $stmt = $pdo->prepare("DELETE FROM `$table` WHERE `$pk` = ?");
            $stmt->execute([$id]);
            respond(200, ['ok' => true, 'deleted' => $stmt->rowCount()]);
        }

        default:
            respond(400, ['ok' => false, 'error' => 'Unknown action.']);
    }
} catch (PDOException $e) {
    $code = (string) $e->getCode();
    if ($code === '42S02') {
        respond(404, ['ok' => false, 'error' => 'MySQL table missing. Import mysql/schema.sql first.']);
    }
    respond(500, ['ok' => false, 'error' => 'Database operation failed.']);
} catch (Throwable $e) {
    respond(500, ['ok' => false, 'error' => 'Internal server error.']);
}
