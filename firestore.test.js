const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "bossgoldy1000@gmail.com";

const EMP_UID = "emp_rahul_2";
const EMP_EMAIL = "rahul.bdent@gmail.com";

const EMP2_UID = "emp_amit_3";
const EMP2_EMAIL = "amit.bdent@gmail.com";

const SECOND_ADMIN_UID = "admin_second_4";
const SECOND_ADMIN_EMAIL = "manager.bdent@gmail.com";

const OUTSIDER_UID = "outsider_99";
const OUTSIDER_EMAIL = "random.user@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function employeeContext() {
  return testEnv.authenticatedContext(EMP_UID, {
    email: EMP_EMAIL,
    email_verified: true,
  });
}

function employee2Context() {
  return testEnv.authenticatedContext(EMP2_UID, {
    email: EMP2_EMAIL,
    email_verified: true,
  });
}

function secondAdminContext() {
  return testEnv.authenticatedContext(SECOND_ADMIN_UID, {
    email: SECOND_ADMIN_EMAIL,
    email_verified: true,
  });
}

function outsiderContext() {
  return testEnv.authenticatedContext(OUTSIDER_UID, {
    email: OUTSIDER_EMAIL,
    email_verified: true,
  });
}

function spoofedUnverifiedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function staffPayload(
  email,
  role = "EMPLOYEE",
  active = true,
  canCreateOrder = true,
  canCreateEstimate = true
) {
  const ts = pastTimestamp(10000);
  return {
    email,
    name: "Rahul Verma",
    role,
    active,
    canCreateOrder,
    canCreateEstimate,
    addedByEmail: ADMIN_EMAIL,
    createdAt: ts,
    updatedAt: ts,
  };
}

function partyPayload(uid = ADMIN_UID, transportName = "Indore Cargo Carriers") {
  const ts = pastTimestamp(10000);
  return {
    createdByUid: uid,
    createdByName: "BD Admin",
    name: "Indore Electricals",
    mobile: "9876543210",
    gstOrAddress: "23ABCDE1234F1Z5, Indore",
    transportName,
    partyType: "CUSTOMER",
    openingBalance: 1200.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function productPayload(uid = ADMIN_UID) {
  const ts = pastTimestamp(10000);
  return {
    createdByUid: uid,
    name: "Copper Cable 2.5mm",
    sku: "CC-250",
    unit: "Box",
    category: "Electrical",
    location: "Rack A-2",
    purchaseRate: 900.0,
    sellingRate: 1250.0,
    stockQty: 30.0,
    minAlertLevel: 5.0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function stockMovementPayload(uid = ADMIN_UID, productId = "prod_1", changeQty = 10.0, movementType = "RESTOCK") {
  return {
    productId,
    productName: "Copper Cable 2.5mm",
    sku: "CC-250",
    unit: "Box",
    changeQty,
    movementType,
    reason: "Supplier delivery",
    performedByUid: uid,
    performedByName: "BD Admin",
    createdAt: pastTimestamp(4000),
  };
}

function orderPayload(uid = EMP_UID, partyId = "party_1", documentType = "ORDER", photoBase64 = "") {
  const ts = pastTimestamp(8000);
  return {
    createdByUid: uid,
    createdByName: uid === EMP2_UID ? "Amit Joshi" : "Rahul Verma",
    orderNumber: documentType === "ESTIMATE" ? "EST-2026-0001" : "BD-2026-0001",
    documentType,
    partyId,
    partyName: "Indore Electricals",
    partyMobile: "9876543210",
    partyGstOrAddress: "23ABCDE1234F1Z5, Indore",
    orderLocation: "Vijay Nagar, Indore",
    transportName: "Malwa Roadlines",
    orderDateMillis: Date.now() - 5000,
    status: "PENDING",
    items: [
      {
        productId: "prod_1",
        productName: "Copper Cable 2.5mm",
        sku: "CC-250",
        unit: "Box",
        quantity: 2.0,
        unitPrice: 1250.0,
        lineTotal: 2500.0,
      },
    ],
    subtotal: 2500.0,
    taxPercent: 18.0,
    taxAmount: 450.0,
    discountAmount: 50.0,
    grandTotal: 2900.0,
    advancePaid: documentType === "ESTIMATE" ? 0.0 : 1000.0,
    notes: documentType === "ESTIMATE" ? "Sale estimate quote" : "Urgent dispatch",
    photoBase64,
    createdAt: ts,
    updatedAt: ts,
  };
}

function paymentPayload(uid = EMP_UID, partyId = "party_1") {
  const ts = pastTimestamp(6000);
  return {
    createdByUid: uid,
    createdByName: "Rahul Verma",
    partyId,
    partyName: "Indore Electricals",
    orderId: "order_1",
    orderNumber: "BD-2026-0001",
    amount: 1000.0,
    paymentMode: "UPI",
    paymentDateMillis: Date.now() - 4000,
    referenceNote: "UPI Ref 98123",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Security: unauthenticated, outsider, and unverified spoofed admin are denied all business access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("parties").get());
  await assertFails(unauthDb.collection("products").get());
  await assertFails(unauthDb.collection("stock_movements").get());
  await assertFails(unauthDb.collection("staff").get());

  const outsiderDb = outsiderContext().firestore();
  await assertFails(outsiderDb.collection("parties").get());
  await assertFails(outsiderDb.collection("products").get());
  await assertFails(outsiderDb.collection("stock_movements").get());
  await assertFails(outsiderDb.collection("orders").get());
  await assertFails(outsiderDb.collection("payments").get());
  await assertFails(outsiderDb.collection("staff").get());
  await assertFails(
    outsiderDb.collection("staff").doc(OUTSIDER_EMAIL).set(staffPayload(OUTSIDER_EMAIL, "ADMIN"))
  );

  const spoofDb = spoofedUnverifiedAdminContext().firestore();
  await assertFails(spoofDb.collection("products").get());
  await assertFails(spoofDb.collection("stock_movements").get());
  await assertFails(spoofDb.collection("staff").get());
});

test("Inventory CRUD & Audit Ledger: Add, Update, Adjust Stock + Movement Log, and Remove", async () => {
  const adminDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true),
      canCreateItem: true,
    })
  );

  // Atomic batch: create product + INITIAL_STOCK movement (verified via existsAfter)
  const createBatch = adminDb.batch();
  createBatch.set(adminDb.collection("products").doc("prod_1"), productPayload(ADMIN_UID));
  createBatch.set(
    adminDb.collection("stock_movements").doc("mov_init"),
    stockMovementPayload(ADMIN_UID, "prod_1", 30.0, "INITIAL_STOCK")
  );
  await assertSucceeds(createBatch.commit());

  // Admin updates category, location, and sellingRate
  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").update({
      category: "Cables",
      location: "Warehouse B-4",
      sellingRate: 1320.0,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Employee creates own product with Item Group (category) and adjusts stock atomically
  await assertSucceeds(
    empDb.collection("products").doc("prod_emp_1").set({
      ...productPayload(EMP_UID),
      category: "Switchgear",
    })
  );

  // Employee CANNOT adjust Admin's product stock
  await assertFails(
    empDb.collection("products").doc("prod_1").update({
      stockQty: 40.0,
      updatedAt: pastTimestamp(850),
    })
  );

  // Employee adjusts own product stock quantity & appends movement log atomically
  const adjustBatch = empDb.batch();
  adjustBatch.update(empDb.collection("products").doc("prod_emp_1"), {
    stockQty: 40.0,
    updatedAt: pastTimestamp(800),
  });
  adjustBatch.set(
    empDb.collection("stock_movements").doc("mov_restock"),
    stockMovementPayload(EMP_UID, "prod_emp_1", 10.0, "RESTOCK")
  );
  await assertSucceeds(adjustBatch.commit());

  // Stock movement audit log is immutable (even Admin cannot update an existing audit entry)
  await assertFails(
    adminDb.collection("stock_movements").doc("mov_restock").update({
      changeQty: 999.0,
    })
  );

  // Orphan stock movement referencing a missing product MUST fail
  await assertFails(
    adminDb
      .collection("stock_movements")
      .doc("mov_orphan")
      .set(stockMovementPayload(ADMIN_UID, "missing_prod", 5.0, "RESTOCK"))
  );

  // Zero-delta movement MUST fail
  await assertFails(
    adminDb
      .collection("stock_movements")
      .doc("mov_zero")
      .set(stockMovementPayload(ADMIN_UID, "prod_1", 0.0, "RESTOCK"))
  );

  // Employee cannot delete ANY product (neither Admin's nor their own) or audit movements; Admin can remove products
  await assertFails(empDb.collection("products").doc("prod_1").delete());
  await assertFails(empDb.collection("products").doc("prod_emp_1").delete());
  await assertFails(empDb.collection("stock_movements").doc("mov_restock").delete());
  await assertSucceeds(adminDb.collection("products").doc("prod_1").delete());
  await assertSucceeds(adminDb.collection("products").doc("prod_emp_1").delete());
});

test("RBAC: Admin registers Employee; Employee runs daily ops but cannot delete, edit prices, or manage staff", async () => {
  const adminDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true),
      canCreateItem: true,
    })
  );

  await assertSucceeds(empDb.collection("staff").doc(EMP_EMAIL).get());
  await assertFails(empDb.collection("staff").get());
  await assertFails(
    empDb.collection("staff").doc(EMP_EMAIL).update({ role: "ADMIN", updatedAt: pastTimestamp(1000) })
  );

  await assertSucceeds(adminDb.collection("parties").doc("party_1").set(partyPayload(ADMIN_UID)));
  await assertSucceeds(adminDb.collection("products").doc("prod_1").set(productPayload(ADMIN_UID)));

  // Employee CANNOT list all parties unfiltered or read Admin's party,
  // but ALL active employees CAN view/list the full products item catalog (cannot edit/delete Admin's products)
  await assertFails(empDb.collection("parties").get());
  await assertSucceeds(empDb.collection("products").get());
  await assertFails(empDb.collection("parties").doc("party_1").get());
  await assertSucceeds(empDb.collection("products").doc("prod_1").get());
  await assertFails(empDb.collection("products").doc("prod_1").update({ stockQty: 25.0, updatedAt: pastTimestamp(2500) }));

  // Employee creates own party & product and queries only their own records
  await assertSucceeds(empDb.collection("parties").doc("party_emp").set(partyPayload(EMP_UID)));
  await assertSucceeds(
    empDb.collection("products").doc("prod_emp_created").set({
      ...productPayload(EMP_UID),
      category: "Wires",
      location: "",
      purchaseRate: 0.0,
      stockQty: 10.0,
      minAlertLevel: 0.0,
    })
  );
  await assertSucceeds(empDb.collection("parties").where("createdByUid", "==", EMP_UID).get());
  await assertSucceeds(empDb.collection("products").where("createdByUid", "==", EMP_UID).get());
  await assertSucceeds(empDb.collection("orders").doc("order_1").set(orderPayload(EMP_UID, "party_emp")));
  await assertSucceeds(
    empDb.collection("products").doc("prod_emp_created").update({ stockQty: 8.0, updatedAt: pastTimestamp(2000) })
  );
  await assertSucceeds(empDb.collection("payments").doc("pay_1").set(paymentPayload(EMP_UID, "party_emp")));
  await assertSucceeds(empDb.collection("payments").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("payments").get());

  await assertSucceeds(
    empDb.collection("orders").doc("order_1").update({
      orderLocation: "Dewas Naka, Indore",
      updatedAt: pastTimestamp(1800),
    })
  );
  await assertFails(
    empDb.collection("orders").doc("order_1").update({
      orderLocation: "X".repeat(161),
      updatedAt: pastTimestamp(1700),
    })
  );
  // Employee CANNOT create DISPATCHED/DELIVERED orders or change status to DISPATCHED/DELIVERED
  await assertFails(
    empDb.collection("orders").doc("order_emp_dispatched").set({
      ...orderPayload(EMP_UID, "party_emp"),
      status: "DISPATCHED",
    })
  );
  await assertFails(
    empDb.collection("orders").doc("order_emp_delivered").set({
      ...orderPayload(EMP_UID, "party_emp"),
      status: "DELIVERED",
    })
  );
  await assertFails(
    empDb.collection("orders").doc("order_1").update({ status: "DISPATCHED", updatedAt: pastTimestamp(1500) })
  );
  await assertFails(
    empDb.collection("orders").doc("order_1").update({ status: "DELIVERED", updatedAt: pastTimestamp(1000) })
  );
  // Admin CAN mark employee's order DISPATCHED and DELIVERED
  await assertSucceeds(
    adminDb.collection("orders").doc("order_1").update({ status: "DISPATCHED", updatedAt: pastTimestamp(1500) })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("order_1").update({ status: "DELIVERED", updatedAt: pastTimestamp(1000) })
  );
  // Employee still cannot revert DELIVERED order back to PENDING
  await assertFails(
    empDb.collection("orders").doc("order_1").update({ status: "PENDING", updatedAt: pastTimestamp(500) })
  );

  await assertFails(
    empDb.collection("products").doc("prod_emp_created").update({ sellingRate: 1.0, updatedAt: pastTimestamp(500) })
  );
  await assertFails(empDb.collection("parties").doc("party_emp").delete());
  await assertFails(empDb.collection("products").doc("prod_emp_created").delete());
  await assertFails(empDb.collection("orders").doc("order_1").delete());
  await assertFails(empDb.collection("payments").doc("pay_1").delete());

  await assertSucceeds(
    adminDb.collection("products").doc("prod_1").update({ sellingRate: 1300.0, updatedAt: pastTimestamp(400) })
  );
  await assertSucceeds(adminDb.collection("payments").doc("pay_1").delete());
  await assertSucceeds(adminDb.collection("orders").doc("order_1").delete());
});

test("RBAC Revocation: Suspending employee immediately revokes all business reads/writes", async () => {
  const adminDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set(staffPayload(EMP_EMAIL, "EMPLOYEE", true))
  );
  await assertSucceeds(empDb.collection("products").get());

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({ active: false, updatedAt: pastTimestamp(1000) })
  );

  await assertFails(empDb.collection("parties").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("products").get());
  await assertFails(empDb.collection("products").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("stock_movements").where("performedByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("orders").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("payments").where("createdByUid", "==", EMP_UID).get());
  await assertFails(empDb.collection("products").doc("p_x").set(productPayload(EMP_UID)));
});

test("Schema Integrity: Ghost fields, embedded @DocumentId 'id', future timestamps, and orphan orders rejected", async () => {
  const adminDb = adminContext().firestore();
  await assertSucceeds(adminDb.collection("parties").doc("party_1").set(partyPayload(ADMIN_UID)));

  await assertFails(
    adminDb.collection("products").doc("prod_ghost").set({
      ...productPayload(ADMIN_UID),
      isVerified: true,
    })
  );
  await assertFails(
    adminDb.collection("products").doc("prod_id_err").set({
      ...productPayload(ADMIN_UID),
      id: "prod_id_err",
    })
  );
  await assertFails(
    adminDb.collection("products").doc("prod_future").set({
      ...productPayload(ADMIN_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    adminDb.collection("orders").doc("order_orphan").set(orderPayload(ADMIN_UID, "missing_party"))
  );
  await assertFails(
    adminDb.collection("orders").doc("order_bad_type").set(orderPayload(ADMIN_UID, "party_1", "QUOTATION"))
  );
  await assertFails(
    adminDb.collection("orders").doc("order_huge_photo").set(orderPayload(ADMIN_UID, "party_1", "ORDER", "A".repeat(400001)))
  );
});

test("Employee Creator-Only Isolation & Sale Estimates with Camera Photo", async () => {
  const adminDb = adminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true),
      canCreateItem: true,
    })
  );
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true),
      canCreateItem: true,
    })
  );
  await assertSucceeds(adminDb.collection("parties").doc("party_1").set(partyPayload(ADMIN_UID)));

  // Admin creates an order; Emp1 creates an order & estimate with photo; Emp2 creates an estimate
  await assertSucceeds(adminDb.collection("orders").doc("admin_ord").set(orderPayload(ADMIN_UID, "party_1", "ORDER", "")));
  await assertSucceeds(emp1Db.collection("orders").doc("emp1_ord").set(orderPayload(EMP_UID, "party_1", "ORDER", "base64thumb123")));
  await assertSucceeds(emp1Db.collection("orders").doc("emp1_est").set(orderPayload(EMP_UID, "party_1", "ESTIMATE", "base64estphoto")));
  await assertSucceeds(emp2Db.collection("orders").doc("emp2_est").set(orderPayload(EMP2_UID, "party_1", "ESTIMATE", "")));

  // Emp1 CAN list own orders/estimates via scoped where("createdByUid", "==", EMP_UID)
  await assertSucceeds(emp1Db.collection("orders").where("createdByUid", "==", EMP_UID).get());
  await assertSucceeds(emp1Db.collection("orders").doc("emp1_est").get());

  // Emp1 CANNOT list all orders unfiltered or query another user's orders/estimates
  await assertFails(emp1Db.collection("orders").get());
  await assertFails(emp1Db.collection("orders").where("createdByUid", "==", EMP2_UID).get());
  await assertFails(emp1Db.collection("orders").where("createdByUid", "==", ADMIN_UID).get());

  // Emp1 CANNOT read or update Admin's or Emp2's order/estimate
  await assertFails(emp1Db.collection("orders").doc("admin_ord").get());
  await assertFails(emp1Db.collection("orders").doc("emp2_est").get());
  await assertFails(
    emp1Db.collection("orders").doc("emp2_est").update({ notes: "Tampered", updatedAt: pastTimestamp(500) })
  );

  // Emp1 CAN update own photoBase64 and modify own Order/Estimate items, totals, location, and notes
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_est").update({ photoBase64: "updatedBase64Img", updatedAt: pastTimestamp(500) })
  );
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_est").update({
      orderLocation: "Local Indore — Vijay Nagar",
      items: [
        {
          productId: "prod_1",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 5.0,
          unitPrice: 1200.0,
          lineTotal: 6000.0,
        },
      ],
      subtotal: 6000.0,
      discountAmount: 100.0,
      taxPercent: 0.0,
      taxAmount: 0.0,
      grandTotal: 5900.0,
      notes: "Revised estimate quantity",
      updatedAt: pastTimestamp(400),
    })
  );

  // Emp1 CANNOT point order to a non-existent party or hijack createdByUid
  await assertFails(
    emp1Db.collection("orders").doc("emp1_est").update({
      partyId: "nonexistent_party",
      updatedAt: pastTimestamp(300),
    })
  );
  await assertFails(
    emp1Db.collection("orders").doc("emp1_est").update({
      createdByUid: ADMIN_UID,
      updatedAt: pastTimestamp(300),
    })
  );

  // Emp1 CAN add a second item to own order, but CANNOT delete/remove an existing line item; Admin CAN
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_est").update({
      items: [
        {
          productId: "prod_1",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 5.0,
          unitPrice: 1200.0,
          lineTotal: 6000.0,
        },
        {
          productId: "prod_2",
          productName: "MCB 16A",
          sku: "",
          unit: "Pcs",
          quantity: 2.0,
          unitPrice: 250.0,
          lineTotal: 500.0,
        },
      ],
      subtotal: 6500.0,
      grandTotal: 6400.0,
      updatedAt: pastTimestamp(350),
    })
  );
  await assertFails(
    emp1Db.collection("orders").doc("emp1_est").update({
      items: [
        {
          productId: "prod_1",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 5.0,
          unitPrice: 1200.0,
          lineTotal: 6000.0,
        },
      ],
      subtotal: 6000.0,
      grandTotal: 5900.0,
      updatedAt: pastTimestamp(320),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("emp1_est").update({
      items: [
        {
          productId: "prod_1",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 5.0,
          unitPrice: 1200.0,
          lineTotal: 6000.0,
        },
      ],
      subtotal: 6000.0,
      grandTotal: 5900.0,
      updatedAt: pastTimestamp(310),
    })
  );

  // Cross-employee isolation for Parties, Products, and Payments
  await assertSucceeds(emp1Db.collection("parties").doc("party_emp1").set(partyPayload(EMP_UID)));
  await assertSucceeds(emp2Db.collection("parties").doc("party_emp2").set(partyPayload(EMP2_UID)));
  await assertSucceeds(emp1Db.collection("products").doc("prod_emp1").set(productPayload(EMP_UID)));
  await assertSucceeds(emp2Db.collection("products").doc("prod_emp2").set(productPayload(EMP2_UID)));
  await assertSucceeds(emp1Db.collection("payments").doc("pay_emp1").set(paymentPayload(EMP_UID, "party_emp1")));
  await assertSucceeds(emp2Db.collection("payments").doc("pay_emp2").set(paymentPayload(EMP2_UID, "party_emp2")));

  await assertFails(emp1Db.collection("parties").doc("party_emp2").get());
  await assertFails(emp1Db.collection("parties").doc("party_1").get());
  await assertFails(emp1Db.collection("parties").doc("party_1").update({ transportName: "Hack", updatedAt: pastTimestamp(250) }));
  // All active employees CAN view all products in item catalog, but CANNOT edit or delete another user's product
  await assertSucceeds(emp1Db.collection("products").doc("prod_emp2").get());
  await assertSucceeds(emp1Db.collection("products").get());
  await assertFails(emp1Db.collection("products").doc("prod_emp2").update({ stockQty: 1.0, updatedAt: pastTimestamp(250) }));
  await assertFails(emp1Db.collection("products").doc("prod_emp2").delete());
  await assertFails(emp1Db.collection("payments").doc("pay_emp2").get());
  await assertFails(emp1Db.collection("parties").where("createdByUid", "==", EMP2_UID).get());
  await assertFails(emp1Db.collection("payments").where("createdByUid", "==", EMP2_UID).get());

  // Admin CAN list ALL parties, products, payments, and orders unfiltered
  await assertSucceeds(adminDb.collection("parties").get());
  await assertSucceeds(adminDb.collection("products").get());
  await assertSucceeds(adminDb.collection("payments").get());
  await assertSucceeds(adminDb.collection("orders").get());
  await assertSucceeds(adminDb.collection("orders").doc("emp1_est").get());
  await assertSucceeds(adminDb.collection("orders").doc("emp2_est").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("emp2_est").update({
      orderLocation: "Out of Indore — Dewas",
      transportName: "Shree Mahakal Transport",
      grandTotal: 3100.0,
      subtotal: 3100.0,
      notes: "Admin verified rate",
      updatedAt: pastTimestamp(200),
    })
  );

  // Party & Order transportName validation on own party (accept <= 120 chars, reject > 120 chars)
  await assertSucceeds(
    emp1Db.collection("parties").doc("party_emp1").update({
      transportName: "VRL Logistics Indore",
      updatedAt: pastTimestamp(150),
    })
  );
  await assertFails(
    emp1Db.collection("parties").doc("party_emp1").update({
      transportName: "T".repeat(121),
      updatedAt: pastTimestamp(120),
    })
  );
  await assertFails(
    adminDb.collection("orders").doc("emp2_est").update({
      transportName: "T".repeat(121),
      updatedAt: pastTimestamp(100),
    })
  );
});

test("Employee Granular Permissions: Admin controls Order and Sale Estimate creation independently", async () => {
  const adminDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(adminDb.collection("parties").doc("party_1").set(partyPayload(ADMIN_UID)));

  // 1. Newly added Employee with both permissions OFF cannot create Orders or Sale Estimates
  await assertSucceeds(
    adminDb
      .collection("staff")
      .doc(EMP_EMAIL)
      .set(staffPayload(EMP_EMAIL, "EMPLOYEE", true, false, false))
  );
  await assertFails(empDb.collection("orders").doc("ord_denied_1").set(orderPayload(EMP_UID, "party_1", "ORDER")));
  await assertFails(empDb.collection("orders").doc("est_denied_1").set(orderPayload(EMP_UID, "party_1", "ESTIMATE")));

  // Employee cannot self-escalate permissions
  await assertFails(
    empDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateOrder: true,
      canCreateEstimate: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // 2. Admin grants Sale Estimate permission ONLY
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateOrder: false,
      canCreateEstimate: true,
      updatedAt: pastTimestamp(900),
    })
  );
  await assertSucceeds(empDb.collection("orders").doc("est_allowed").set(orderPayload(EMP_UID, "party_1", "ESTIMATE")));
  await assertFails(empDb.collection("orders").doc("ord_denied_2").set(orderPayload(EMP_UID, "party_1", "ORDER")));
  // Employee with Estimate-only permission CANNOT switch own Estimate to ORDER
  await assertFails(
    empDb.collection("orders").doc("est_allowed").update({
      documentType: "ORDER",
      updatedAt: pastTimestamp(700),
    })
  );

  // 3. Admin switches to Order permission ONLY
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateOrder: true,
      canCreateEstimate: false,
      updatedAt: pastTimestamp(600),
    })
  );
  await assertSucceeds(empDb.collection("orders").doc("ord_allowed").set(orderPayload(EMP_UID, "party_1", "ORDER")));
  await assertFails(empDb.collection("orders").doc("est_denied_2").set(orderPayload(EMP_UID, "party_1", "ESTIMATE")));
  // Employee with Order-only permission CANNOT switch own Order to ESTIMATE
  await assertFails(
    empDb.collection("orders").doc("ord_allowed").update({
      documentType: "ESTIMATE",
      updatedAt: pastTimestamp(400),
    })
  );

  // 4. Admin enables BOTH permissions -> Employee can switch own Estimate to ORDER with GST
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateOrder: true,
      canCreateEstimate: true,
      updatedAt: pastTimestamp(300),
    })
  );
  await assertSucceeds(
    empDb.collection("orders").doc("est_allowed").update({
      documentType: "ORDER",
      taxPercent: 18.0,
      taxAmount: 450.0,
      grandTotal: 2900.0,
      updatedAt: pastTimestamp(200),
    })
  );

  // Admin can always create both Orders and Estimates with GST regardless of staff doc
  await assertSucceeds(adminDb.collection("orders").doc("admin_ord_gst").set(orderPayload(ADMIN_UID, "party_1", "ORDER")));
  await assertSucceeds(adminDb.collection("orders").doc("admin_est_gst").set(orderPayload(ADMIN_UID, "party_1", "ESTIMATE")));
});

test("Including GST & Employee Location-Wise Access Permissions", async () => {
  const adminDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(adminDb.collection("parties").doc("party_1").set(partyPayload(ADMIN_UID)));

  // Admin grants Employee access ONLY to Warehouse Local Order (other 3 groups disabled)
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, true),
      canCreatePurchaseOrder: true,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: false,
      canAccessShopOrder: false,
      canAccessCounterOutside: false,
    })
  );

  // Employee CAN create an Including-GST order in Warehouse Local Order (and legacy Local Indore)
  await assertSucceeds(
    empDb.collection("orders").doc("ord_local_incl").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Warehouse Local Order - Vijay Nagar",
      gstInclusive: true,
      taxPercent: 18.0,
      taxAmount: 381.36,
      discountAmount: 0.0,
      grandTotal: 2500.0,
    })
  );

  // Employee CANNOT create an order in Warehouse Outstation Order, Counter Local Order, or Counter Outside Order
  await assertFails(
    empDb.collection("orders").doc("ord_out_denied").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Warehouse Outstation Order - Dewas",
      gstInclusive: true,
    })
  );
  await assertFails(
    empDb.collection("orders").doc("ord_shop_denied").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Counter Local Order - Main Counter",
      gstInclusive: false,
    })
  );
  await assertFails(
    empDb.collection("orders").doc("ord_counter_outside_denied").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Counter Outside Order - Ujjain",
      gstInclusive: false,
    })
  );

  // Employee CANNOT move an existing Warehouse Local Order to a forbidden location
  await assertFails(
    empDb.collection("orders").doc("ord_local_incl").update({
      orderLocation: "Warehouse Outstation Order - Ujjain",
      updatedAt: pastTimestamp(500),
    })
  );

  // Employee CAN toggle gstInclusive on own allowed-location order
  await assertSucceeds(
    empDb.collection("orders").doc("ord_local_incl").update({
      gstInclusive: false,
      taxAmount: 450.0,
      grandTotal: 2950.0,
      updatedAt: pastTimestamp(400),
    })
  );

  // Admin enables Warehouse Outstation Order & Counter Outside Order -> Employee can now create both
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({
      canAccessOutOfIndore: true,
      canAccessCounterOutside: true,
      updatedAt: pastTimestamp(300),
    })
  );
  await assertSucceeds(
    empDb.collection("orders").doc("ord_out_allowed").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Warehouse Outstation Order - Pithampur",
      gstInclusive: true,
    })
  );
  await assertSucceeds(
    empDb.collection("orders").doc("ord_counter_outside_allowed").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Counter Outside Order - Bhopal",
      gstInclusive: false,
    })
  );

  // Counter Local Order is STILL denied while Counter Outside Order is enabled
  await assertFails(
    empDb.collection("orders").doc("ord_counter_local_still_denied").set({
      ...orderPayload(EMP_UID, "party_1", "ORDER"),
      orderLocation: "Counter Local Order - Main Counter",
      gstInclusive: false,
    })
  );

  // Invalid non-boolean gstInclusive MUST fail
  await assertFails(
    adminDb.collection("orders").doc("ord_bad_gst_flag").set({
      ...orderPayload(ADMIN_UID, "party_1", "ORDER"),
      gstInclusive: "yes",
    })
  );
});

test("Team Chat Room: Authorized staff chat in real time; outsiders/suspended denied; anti-spoofing & delete rights", async () => {
  const adminDb = adminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();
  const outsiderDb = outsiderContext().firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).set(staffPayload(EMP_EMAIL, "EMPLOYEE", true))
  );
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP2_EMAIL).set(staffPayload(EMP2_EMAIL, "EMPLOYEE", true))
  );

  const adminMsg = {
    senderUid: ADMIN_UID,
    senderEmail: ADMIN_EMAIL,
    senderName: "Siyaram Patel",
    senderRole: "ADMIN",
    text: "Good morning team! Please share today's Indore dispatch updates.",
    createdAt: pastTimestamp(5000),
  };

  const emp1Msg = {
    senderUid: EMP_UID,
    senderEmail: EMP_EMAIL,
    senderName: "Rahul Verma",
    senderRole: "EMPLOYEE",
    text: "Local Indore order #BD-2026-0001 dispatched.",
    replyToId: "msg_admin_1",
    replyToSenderName: "Siyaram Patel",
    replyToText: "Good morning team!",
    createdAt: pastTimestamp(4000),
  };

  // Unauthenticated and outsider users are denied reading or posting chat messages
  await assertFails(unauthDb.collection("chat_messages").get());
  await assertFails(outsiderDb.collection("chat_messages").get());
  await assertFails(
    outsiderDb.collection("chat_messages").doc("msg_outsider").set({
      senderUid: OUTSIDER_UID,
      senderEmail: OUTSIDER_EMAIL,
      senderName: "Random",
      senderRole: "EMPLOYEE",
      text: "Hello",
      createdAt: pastTimestamp(3000),
    })
  );

  // Admin and active Employees can post and read all team messages
  await assertSucceeds(adminDb.collection("chat_messages").doc("msg_admin_1").set(adminMsg));
  await assertSucceeds(emp1Db.collection("chat_messages").doc("msg_emp_1").set(emp1Msg));
  await assertSucceeds(emp2Db.collection("chat_messages").get());
  await assertSucceeds(emp2Db.collection("chat_messages").doc("msg_emp_1").get());

  // Photo-only chat message succeeds
  await assertSucceeds(
    emp2Db.collection("chat_messages").doc("msg_emp2_photo").set({
      senderUid: EMP2_UID,
      senderEmail: EMP2_EMAIL,
      senderName: "Amit Joshi",
      senderRole: "EMPLOYEE",
      text: "",
      photoBase64: "base64sampleimage",
      createdAt: pastTimestamp(3000),
    })
  );

  // Voice-only chat message succeeds
  await assertSucceeds(
    emp1Db.collection("chat_messages").doc("msg_emp1_voice").set({
      senderUid: EMP_UID,
      senderEmail: EMP_EMAIL,
      senderName: "Rahul Verma",
      senderRole: "EMPLOYEE",
      text: "",
      audioBase64: "base64sampleaacvoice",
      audioDurationSec: 12,
      createdAt: pastTimestamp(2800),
    })
  );

  // Oversized audioBase64 or out-of-range audioDurationSec MUST fail
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_voice_too_big").set({
      senderUid: EMP_UID,
      senderEmail: EMP_EMAIL,
      senderName: "Rahul Verma",
      senderRole: "EMPLOYEE",
      text: "",
      audioBase64: "A".repeat(450001),
      audioDurationSec: 10,
      createdAt: pastTimestamp(2700),
    })
  );
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_voice_bad_dur").set({
      senderUid: EMP_UID,
      senderEmail: EMP_EMAIL,
      senderName: "Rahul Verma",
      senderRole: "EMPLOYEE",
      text: "",
      audioBase64: "base64sampleaacvoice",
      audioDurationSec: 999,
      createdAt: pastTimestamp(2600),
    })
  );

  // Empty message with no text, no photo, and no audio MUST fail
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_empty").set({
      senderUid: EMP_UID,
      senderEmail: EMP_EMAIL,
      senderName: "Rahul Verma",
      senderRole: "EMPLOYEE",
      text: "",
      createdAt: pastTimestamp(2500),
    })
  );

  // Employee CANNOT spoof ADMIN role or another user's UID/email
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_spoof_role").set({
      ...emp1Msg,
      senderRole: "ADMIN",
    })
  );
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_spoof_uid").set({
      ...emp1Msg,
      senderUid: ADMIN_UID,
      senderEmail: ADMIN_EMAIL,
    })
  );

  // Chat messages are immutable (updates denied even for sender or Admin)
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_emp_1").update({ text: "Edited text" })
  );
  await assertFails(
    adminDb.collection("chat_messages").doc("msg_admin_1").update({ text: "Edited text" })
  );

  // Employee CANNOT delete another user's message, CAN delete own message; Admin CAN delete any message
  await assertFails(emp2Db.collection("chat_messages").doc("msg_emp_1").delete());
  await assertFails(emp1Db.collection("chat_messages").doc("msg_admin_1").delete());
  await assertSucceeds(emp1Db.collection("chat_messages").doc("msg_emp_1").delete());
  await assertSucceeds(adminDb.collection("chat_messages").doc("msg_emp2_photo").delete());

  // Suspended employee loses chat read & write access immediately
  await assertSucceeds(
    adminDb.collection("staff").doc(EMP_EMAIL).update({ active: false, updatedAt: pastTimestamp(1000) })
  );
  await assertFails(emp1Db.collection("chat_messages").get());
  await assertFails(emp1Db.collection("chat_messages").doc("msg_emp_suspended").set(emp1Msg));
});

test("Order-specific chat messages validate orderId/orderNumber/orderPartyName and allow filtered queries", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("staff").doc(EMP_EMAIL).set(staffPayload(EMP_EMAIL, "EMPLOYEE", true));
  });

  const adminDb = adminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const outsiderDb = outsiderContext().firestore();

  const validOrderChat = {
    senderUid: EMP_UID,
    senderEmail: EMP_EMAIL,
    senderName: "Rahul Verma",
    senderRole: "EMPLOYEE",
    text: "Packing ready for dispatch",
    orderId: "order_chat_1",
    orderNumber: "BD-2026-0099",
    orderPartyName: "Indore Electricals",
    createdAt: pastTimestamp(2000),
  };

  await assertSucceeds(emp1Db.collection("chat_messages").doc("msg_order_1").set(validOrderChat));
  await assertSucceeds(
    adminDb.collection("chat_messages").where("orderId", "==", "order_chat_1").get()
  );
  await assertSucceeds(
    emp1Db.collection("chat_messages").where("orderId", "==", "order_chat_1").get()
  );
  await assertFails(
    outsiderDb.collection("chat_messages").where("orderId", "==", "order_chat_1").get()
  );
  // Reject oversized orderNumber (> 40 chars) or non-string orderId
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_order_bad_num").set({
      ...validOrderChat,
      orderNumber: "X".repeat(45),
    })
  );
  await assertFails(
    emp1Db.collection("chat_messages").doc("msg_order_bad_id").set({
      ...validOrderChat,
      orderId: 12345,
    })
  );

  // Order Chat Seen / Unseen toggle: authorized staff can update ONLY seenByUids & seenByNames
  await assertSucceeds(
    adminDb.collection("chat_messages").doc("msg_order_1").update({
      seenByUids: [ADMIN_UID],
      seenByNames: ["Siyaram Patel"],
    })
  );
  // Staff can toggle back to Unseen (empty seenByUids/seenByNames)
  await assertSucceeds(
    adminDb.collection("chat_messages").doc("msg_order_1").update({
      seenByUids: [],
      seenByNames: [],
    })
  );
  // Outsider CANNOT update seen status
  await assertFails(
    outsiderDb.collection("chat_messages").doc("msg_order_1").update({
      seenByUids: [OUTSIDER_UID],
      seenByNames: ["Outsider"],
    })
  );
  // Updating message text alongside seenByUids MUST fail (message content remains immutable)
  await assertFails(
    adminDb.collection("chat_messages").doc("msg_order_1").update({
      seenByUids: [ADMIN_UID],
      seenByNames: ["Siyaram Patel"],
      text: "Tampered text",
    })
  );
  // Oversized seenByUids (> 50 entries) MUST fail
  await assertFails(
    adminDb.collection("chat_messages").doc("msg_order_1").update({
      seenByUids: Array.from({ length: 51 }, (_, i) => `u_${i}`),
      seenByNames: Array.from({ length: 51 }, (_, i) => `User ${i}`),
    })
  );
});

test("DELIVERY_NOTE orders enforce role, permission, location, and schema rules", async () => {
  const adminDb = adminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();

  // Seed party and staff records using schema-compliant fields
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("parties").doc("party_dn_1").set(partyPayload(ADMIN_UID));
    await db.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreatePurchaseOrder: false,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: false,
      canAccessShopOrder: false,
      canAccessCounterOutside: false,
    });
    await db.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true, false, true),
      name: "Amit Joshi",
      canCreatePurchaseOrder: false,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: true,
      canAccessShopOrder: true,
      canAccessCounterOutside: true,
    });
  });

  const baseDn = {
    createdByUid: ADMIN_UID,
    createdByName: "Admin",
    orderNumber: "DN-2026-0001",
    documentType: "DELIVERY_NOTE",
    partyId: "party_dn_1",
    partyName: "Shree Traders",
    partyMobile: "9826012345",
    partyGstOrAddress: "Indore MP",
    orderLocation: "Warehouse Local Order - Vijay Nagar",
    transportName: "Self Pickup",
    orderDateMillis: Date.now() - 5000,
    status: "DISPATCHED",
    items: [
      {
        productId: "prod_1",
        productName: "Cement Bag",
        sku: "CEM-50",
        unit: "Bag",
        quantity: 20,
        unitPrice: 380,
        lineTotal: 7600,
        delivered: false,
      },
    ],
    subtotal: 7600,
    taxPercent: 0,
    taxAmount: 0,
    gstInclusive: false,
    discountAmount: 0,
    grandTotal: 7600,
    advancePaid: 0,
    notes: "Received in good condition",
    photoBase64: "",
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
  };

  // Admin can create, read, update, and delete DELIVERY_NOTE
  await assertSucceeds(adminDb.collection("orders").doc("dn_admin_1").set(baseDn));
  await assertSucceeds(adminDb.collection("orders").doc("dn_admin_1").get());
  await assertSucceeds(
    adminDb.collection("orders").doc("dn_admin_1").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(2000),
    })
  );

  // Authorized employee creates DELIVERY_NOTE as PENDING (cannot create DISPATCHED or mark DELIVERED)
  await assertFails(
    emp1Db.collection("orders").doc("dn_emp1_dispatched").set({
      ...baseDn,
      createdByUid: EMP_UID,
      createdByName: "Rahul Verma",
      orderNumber: "DN-2026-0002D",
      status: "DISPATCHED",
    })
  );
  await assertSucceeds(
    emp1Db.collection("orders").doc("dn_emp1_1").set({
      ...baseDn,
      createdByUid: EMP_UID,
      createdByName: "Rahul Verma",
      orderNumber: "DN-2026-0002",
      status: "PENDING",
    })
  );
  await assertFails(
    emp1Db.collection("orders").doc("dn_emp1_1").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(1500),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("dn_emp1_1").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(1400),
    })
  );

  // Authorized employee CANNOT create DELIVERY_NOTE in disallowed location
  await assertFails(
    emp1Db.collection("orders").doc("dn_emp1_bad_loc").set({
      ...baseDn,
      createdByUid: EMP_UID,
      createdByName: "Rahul Verma",
      orderNumber: "DN-2026-0003",
      status: "PENDING",
      orderLocation: "Warehouse Outstation Order - Ujjain",
    })
  );

  // Employee with canCreateOrder=false CANNOT create DELIVERY_NOTE
  await assertFails(
    emp2Db.collection("orders").doc("dn_emp2_denied").set({
      ...baseDn,
      createdByUid: EMP2_UID,
      createdByName: "Amit Joshi",
      orderNumber: "DN-2026-0004",
      status: "PENDING",
    })
  );

  // Invalid documentType is still rejected
  await assertFails(
    adminDb.collection("orders").doc("dn_bad_type").set({
      ...baseDn,
      documentType: "INVALID_DOC",
    })
  );

  // Employee cannot delete DELIVERY_NOTE; Admin can
  await assertFails(emp1Db.collection("orders").doc("dn_emp1_1").delete());
  await assertSucceeds(adminDb.collection("orders").doc("dn_admin_1").delete());
});

test("Second Admin Granular Permissions & Pending PI Conversion to Sale Order", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();

  await assertSucceeds(ownerDb.collection("parties").doc("party_pi_1").set(partyPayload(ADMIN_UID)));

  // Owner creates Second Admin with restricted permissions:
  // Order=true, Estimate=false, PI=true; Location: Warehouse Local=true, Warehouse Outstation=false
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set({
      ...staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, false),
      name: "Second Admin",
      canCreatePurchaseOrder: true,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: false,
      canAccessShopOrder: false,
      canAccessCounterOutside: false,
    })
  );

  // Emp1 has Order=true & PI=true; Emp2 has Order=false & PI=true
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreatePurchaseOrder: true,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: true,
      canAccessShopOrder: true,
      canAccessCounterOutside: true,
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true, false, false),
      name: "Amit Joshi",
      canCreatePurchaseOrder: true,
      canAccessLocalIndore: true,
      canAccessOutOfIndore: true,
      canAccessShopOrder: true,
      canAccessCounterOutside: true,
    })
  );

  // Second Admin CANNOT create Estimate (disabled) or Order in Warehouse Outstation (disabled)
  await assertFails(
    secondAdminDb.collection("orders").doc("sa_est_denied").set({
      ...orderPayload(SECOND_ADMIN_UID, "party_pi_1", "ESTIMATE"),
      orderLocation: "Warehouse Local Order",
    })
  );
  await assertFails(
    secondAdminDb.collection("orders").doc("sa_loc_denied").set({
      ...orderPayload(SECOND_ADMIN_UID, "party_pi_1", "ORDER"),
      orderLocation: "Warehouse Outstation Order - Ujjain",
    })
  );

  // Second Admin CANNOT self-escalate own staff permissions or modify Owner
  await assertFails(
    secondAdminDb.collection("staff").doc(SECOND_ADMIN_EMAIL).update({
      canCreateEstimate: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Second Admin CAN create Pending PI in allowed Warehouse Local Order and convert it to Sale Order
  await assertSucceeds(
    secondAdminDb.collection("orders").doc("sa_pi_1").set({
      ...orderPayload(SECOND_ADMIN_UID, "party_pi_1", "PURCHASE_ORDER"),
      orderNumber: "PI-2026-0001",
      orderLocation: "Warehouse Local Order",
      status: "PENDING",
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("orders").doc("sa_pi_1").update({
      documentType: "ORDER",
      orderNumber: "BD-2026-0001",
      status: "PENDING",
      notes: "Converted from PI PI-2026-0001",
      updatedAt: pastTimestamp(1000),
    })
  );
  // Second Admin CAN deliver orders in allowed location
  await assertSucceeds(
    secondAdminDb.collection("orders").doc("sa_pi_1").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(800),
    })
  );

  // Owner toggles Estimate & Outstation ON for Second Admin -> now succeeds!
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).update({
      canCreateEstimate: true,
      canAccessOutOfIndore: true,
      updatedAt: pastTimestamp(700),
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("orders").doc("sa_est_ok").set({
      ...orderPayload(SECOND_ADMIN_UID, "party_pi_1", "ESTIMATE"),
      orderLocation: "Warehouse Outstation Order - Ujjain",
    })
  );

  // Pending PI -> Sale Order conversion by Employees:
  // Emp1 (canCreateOrder=true, canCreatePurchaseOrder=true) creates Pending PI and converts to Sale Order (stays PENDING)
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_pi_1").set({
      ...orderPayload(EMP_UID, "party_pi_1", "PURCHASE_ORDER"),
      orderNumber: "PI-2026-0002",
      status: "PENDING",
    })
  );
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_pi_1").update({
      documentType: "ORDER",
      orderNumber: "BD-2026-0002",
      status: "PENDING",
      notes: "Converted from PI PI-2026-0002",
      updatedAt: pastTimestamp(500),
    })
  );

  // Emp2 (canCreateOrder=false, canCreatePurchaseOrder=true) creates Pending PI, but CANNOT convert to Sale Order
  await assertSucceeds(
    emp2Db.collection("orders").doc("emp2_pi_1").set({
      ...orderPayload(EMP2_UID, "party_pi_1", "PURCHASE_ORDER"),
      orderNumber: "PI-2026-0003",
      status: "PENDING",
    })
  );
  await assertFails(
    emp2Db.collection("orders").doc("emp2_pi_1").update({
      documentType: "ORDER",
      orderNumber: "BD-2026-0003",
      status: "PENDING",
      notes: "Converted from PI PI-2026-0003",
      updatedAt: pastTimestamp(400),
    })
  );
});

test("Deliver Order Permission (canDeliverOrder) for Employee & Second Admin + Item-Wise GST", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();

  await assertSucceeds(ownerDb.collection("parties").doc("party_del_1").set(partyPayload(ADMIN_UID)));

  // Product with default gstPercent (18%)
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_gst_1").set({
      ...productPayload(ADMIN_UID),
      gstPercent: 18.0,
    })
  );
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_gst_1").update({
      gstPercent: 12.0,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Emp1 has canCreateOrder=true & canDeliverOrder=false (default); Emp2 has canCreateOrder=true & canDeliverOrder=true
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canDeliverOrder: false,
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true, true, false),
      name: "Delivery Staff",
      canDeliverOrder: true,
    })
  );
  // Second Admin with canDeliverOrder=false
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set({
      ...staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, true),
      name: "Second Admin No Deliver",
      canDeliverOrder: false,
    })
  );

  // Item-wise GST order (gstInclusive=false, items carry gstPercent & gstAmount)
  const itemWiseOrder = (uid) => ({
    ...orderPayload(uid, "party_del_1", "ORDER"),
    gstInclusive: false,
    items: [
      {
        productId: "prod_gst_1",
        productName: "Copper Cable",
        sku: "CC-1",
        unit: "Pcs",
        quantity: 2.0,
        unitPrice: 100.0,
        gstPercent: 18.0,
        gstAmount: 36.0,
        lineTotal: 200.0,
        delivered: false,
      },
      {
        productId: "prod_gst_2",
        productName: "PVC Pipe",
        sku: "PP-1",
        unit: "Pcs",
        quantity: 1.0,
        unitPrice: 500.0,
        gstPercent: 5.0,
        gstAmount: 25.0,
        lineTotal: 500.0,
        delivered: false,
      },
    ],
    subtotal: 700.0,
    taxPercent: 8.71,
    taxAmount: 61.0,
    grandTotal: 761.0,
  });

  // Emp1 (canDeliverOrder=false) creates PENDING order, CANNOT deliver it
  await assertSucceeds(emp1Db.collection("orders").doc("emp1_del_ord").set(itemWiseOrder(EMP_UID)));
  await assertFails(
    emp1Db.collection("orders").doc("emp1_del_ord").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(900),
    })
  );

  // Admin enables canDeliverOrder=true for Emp1 -> NOW Emp1 CAN deliver own pending order!
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canDeliverOrder: true,
      updatedAt: pastTimestamp(800),
    })
  );
  await assertSucceeds(
    emp1Db.collection("orders").doc("emp1_del_ord").update({
      status: "DELIVERED",
      items: itemWiseOrder(EMP_UID).items.map((it) => ({ ...it, delivered: true })),
      updatedAt: pastTimestamp(700),
    })
  );

  // Emp2 (canDeliverOrder=true) CAN deliver own pending order, still CANNOT delete line items
  await assertSucceeds(emp2Db.collection("orders").doc("emp2_del_ord").set(itemWiseOrder(EMP2_UID)));
  await assertSucceeds(
    emp2Db.collection("orders").doc("emp2_del_ord").update({
      status: "DISPATCHED",
      updatedAt: pastTimestamp(600),
    })
  );
  await assertFails(
    emp2Db.collection("orders").doc("emp2_del_ord").update({
      items: [itemWiseOrder(EMP2_UID).items[0]],
      updatedAt: pastTimestamp(500),
    })
  );

  // Second Admin (canDeliverOrder=false) CANNOT deliver order until Owner enables it
  await assertFails(
    secondAdminDb.collection("orders").doc("emp2_del_ord").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(400),
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).update({
      canDeliverOrder: true,
      updatedAt: pastTimestamp(300),
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("orders").doc("emp2_del_ord").update({
      status: "DELIVERED",
      updatedAt: pastTimestamp(200),
    })
  );
});

test("Multi-image order photoBase64List allows up to 5 photos and blocks >5", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const emp1Db = employeeContext().firestore();

  await assertSucceeds(ownerDb.collection("parties").doc("party_multi_1").set(partyPayload(ADMIN_UID)));
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set(staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false))
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set(staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, true))
  );

  // Second Admin cannot delete or modify Main Admin (bossgoldy1000@gmail.com)
  await assertFails(
    secondAdminDb.collection("staff").doc(ADMIN_EMAIL).delete()
  );

  const multiPhotoOrder = {
    ...orderPayload(EMP_UID, "party_multi_1", "ORDER"),
    photoBase64: "img1_b64",
    photoBase64List: ["img1_b64", "img2_b64", "img3_b64"],
  };
  await assertSucceeds(emp1Db.collection("orders").doc("multi_img_ord").set(multiPhotoOrder));

  // Employee can append up to 5 photos
  await assertSucceeds(
    emp1Db.collection("orders").doc("multi_img_ord").update({
      photoBase64: "img1_b64",
      photoBase64List: ["img1_b64", "img2_b64", "img3_b64", "img4_b64", "img5_b64"],
      updatedAt: pastTimestamp(900),
    })
  );

  // Exceeding 5 photos must be rejected
  await assertFails(
    ownerDb.collection("orders").doc("multi_img_ord").update({
      photoBase64List: ["img1", "img2", "img3", "img4", "img5", "img6"],
      updatedAt: pastTimestamp(800),
    })
  );
});

test("Built-in Full-Access Second Admin (siyramp138@gmail.com & siyaramp138@gmail.com) has full admin access without staff doc", async () => {
  const secondBuiltIn1 = testEnv.authenticatedContext("second_builtin_1", {
    email: "siyramp138@gmail.com",
    email_verified: true,
  }).firestore();
  const secondBuiltIn2 = testEnv.authenticatedContext("second_builtin_2", {
    email: "siyaramp138@gmail.com",
    email_verified: true,
  }).firestore();

  // Can create party, product, and delivered order across any location without a /staff doc
  await assertSucceeds(secondBuiltIn1.collection("parties").doc("party_sa_1").set(partyPayload("second_builtin_1")));
  await assertSucceeds(secondBuiltIn1.collection("products").doc("prod_sa_1").set(productPayload("second_builtin_1")));
  await assertSucceeds(
    secondBuiltIn1.collection("orders").doc("ord_sa_1").set({
      ...orderPayload("second_builtin_1", "party_sa_1", "ORDER"),
      status: "DELIVERED",
    })
  );

  // Can manage employees and list staff
  await assertSucceeds(
    secondBuiltIn1.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      addedByEmail: "siyramp138@gmail.com",
    })
  );
  await assertSucceeds(secondBuiltIn1.collection("staff").get());

  // Second spelling (siyaramp138@gmail.com) also has full Second Admin access
  await assertSucceeds(secondBuiltIn2.collection("orders").doc("ord_sa_1").update({
    notes: "Updated by full-access second admin",
    updatedAt: pastTimestamp(500),
  }));
  await assertSucceeds(secondBuiltIn2.collection("orders").doc("ord_sa_1").delete());

  // Built-in Second Admin cannot delete Main Admin (bossgoldy1000@gmail.com)
  await assertFails(secondBuiltIn1.collection("staff").doc(ADMIN_EMAIL).delete());
});

test("Create Item Permission, Price List Permission & Product photoBase64 Validation", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const empDb = employeeContext().firestore();
  const secondBuiltIn = testEnv.authenticatedContext("second_builtin_item", {
    email: "siyramp138@gmail.com",
    email_verified: true,
  }).firestore();

  // 1. Employee with default/false canCreateItem is DENIED creating products
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreateItem: false,
      canViewPriceList: false,
    })
  );
  await assertFails(
    empDb.collection("products").doc("prod_emp_denied").set({
      ...productPayload(EMP_UID),
      photoBase64: "small_base64_item_photo",
    })
  );

  // 2. Admin grants canCreateItem=true and canViewPriceList=true -> Employee can create product WITH photoBase64
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateItem: true,
      canViewPriceList: true,
      updatedAt: pastTimestamp(900),
    })
  );
  await assertSucceeds(
    empDb.collection("products").doc("prod_emp_allowed").set({
      ...productPayload(EMP_UID),
      photoBase64: "small_base64_item_photo",
    })
  );

  // 3. Oversized product photoBase64 (> 400000 chars) MUST be rejected
  await assertFails(
    ownerDb.collection("products").doc("prod_huge_photo").set({
      ...productPayload(ADMIN_UID),
      photoBase64: "A".repeat(400001),
    })
  );

  // 4. Admin can update product photoBase64 cleanly
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_emp_allowed").update({
      photoBase64: "updated_item_photo_b64",
      updatedAt: pastTimestamp(700),
    })
  );

  // 5. Registered Second Admin with canCreateItem=false is DENIED creating items; Built-in Second Admin & Owner always succeed
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set({
      ...staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, true),
      canCreateItem: false,
      canViewPriceList: true,
    })
  );
  await assertFails(
    secondAdminDb.collection("products").doc("prod_sa_denied").set(productPayload(SECOND_ADMIN_UID))
  );
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_owner_ok").set({
      ...productPayload(ADMIN_UID),
      photoBase64: "owner_item_photo",
    })
  );
  await assertSucceeds(
    secondBuiltIn.collection("products").doc("prod_builtin_sa_ok").set({
      ...productPayload("second_builtin_item"),
      photoBase64: "builtin_sa_item_photo",
    })
  );
});

test("Dedicated Price List Collection (price_list_items): View & Create Permissions, Admin CRUD, and Schema Validation", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const empDb = employeeContext().firestore();
  const outsiderDb = outsiderContext().firestore();
  const secondBuiltIn = testEnv.authenticatedContext("second_builtin_pl", {
    email: "siyramp138@gmail.com",
    email_verified: true,
  }).firestore();

  const priceListPayload = (uid, overrides = {}) => ({
    createdByUid: uid,
    name: "Copper Wire 1.5mm",
    nameKey: "copper wire 1.5mm",
    category: "Wires & Cables",
    unit: "Coil",
    rate: 1250.0,
    gstPercent: 18.0,
    mrp: 1500.0,
    minOrderQty: "5 Coils",
    description: "FR PVC insulated flame-retardant wire, 90m coil",
    photoBase64: "sample_price_list_photo_b64",
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
    ...overrides,
  });

  // 1. Owner and Built-in Second Admin can always create, read, update, and delete price_list_items
  await assertSucceeds(
    ownerDb.collection("price_list_items").doc("pl_owner_1").set(priceListPayload(ADMIN_UID))
  );
  await assertSucceeds(
    secondBuiltIn.collection("price_list_items").doc("pl_builtin_1").set(
      priceListPayload("second_builtin_pl", { name: "LED Bulb 9W", nameKey: "led bulb 9w" })
    )
  );
  await assertSucceeds(ownerDb.collection("price_list_items").get());
  await assertSucceeds(secondBuiltIn.collection("price_list_items").get());

  // Outsider is always denied
  await assertFails(outsiderDb.collection("price_list_items").get());
  await assertFails(outsiderDb.collection("price_list_items").doc("pl_owner_1").get());

  // 2. Employee with canViewPriceList=false & canCreateItem=false is DENIED reading & creating price_list_items
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canViewPriceList: false,
      canCreateItem: false,
    })
  );
  await assertFails(empDb.collection("price_list_items").get());
  await assertFails(empDb.collection("price_list_items").doc("pl_owner_1").get());
  await assertFails(
    empDb.collection("price_list_items").doc("pl_emp_denied").set(priceListPayload(EMP_UID))
  );

  // 3. Admin grants canViewPriceList=true (canCreateItem still false) -> Employee CAN read/list, STILL DENIED creating
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canViewPriceList: true,
      updatedAt: pastTimestamp(4000),
    })
  );
  await assertSucceeds(empDb.collection("price_list_items").get());
  await assertSucceeds(empDb.collection("price_list_items").doc("pl_owner_1").get());
  await assertFails(
    empDb.collection("price_list_items").doc("pl_emp_denied_2").set(priceListPayload(EMP_UID))
  );

  // 4. Admin grants canCreateItem=true -> Employee CAN create price_list_items, CANNOT update or delete them
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateItem: true,
      updatedAt: pastTimestamp(3000),
    })
  );
  await assertSucceeds(
    empDb.collection("price_list_items").doc("pl_emp_ok").set(
      priceListPayload(EMP_UID, { name: "Modular Switch 6A", nameKey: "modular switch 6a" })
    )
  );
  await assertFails(
    empDb.collection("price_list_items").doc("pl_emp_ok").update({
      rate: 999.0,
      updatedAt: pastTimestamp(2500),
    })
  );
  await assertFails(empDb.collection("price_list_items").doc("pl_emp_ok").delete());

  // 5. Admin & Registered Second Admin with canViewPriceList=true can update and delete
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set({
      ...staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, true),
      canViewPriceList: true,
      canCreateItem: true,
    })
  );
  await assertSucceeds(
    secondAdminDb.collection("price_list_items").doc("pl_emp_ok").update({
      rate: 1300.0,
      mrp: 1550.0,
      description: "Updated specs by admin",
      updatedAt: pastTimestamp(2000),
    })
  );
  await assertSucceeds(secondAdminDb.collection("price_list_items").doc("pl_emp_ok").delete());
  await assertSucceeds(ownerDb.collection("price_list_items").doc("pl_builtin_1").delete());

  // 6. Schema validation: missing nameKey, ghost field, or oversized photoBase64 (> 400000) MUST fail
  const { nameKey: _removed, ...missingNameKey } = priceListPayload(ADMIN_UID);
  await assertFails(
    ownerDb.collection("price_list_items").doc("pl_no_key").set(missingNameKey)
  );
  await assertFails(
    ownerDb.collection("price_list_items").doc("pl_ghost").set({
      ...priceListPayload(ADMIN_UID),
      secretField: "injected",
    })
  );
  await assertFails(
    ownerDb.collection("price_list_items").doc("pl_huge_photo").set(
      priceListPayload(ADMIN_UID, { photoBase64: "A".repeat(400001) })
    )
  );

  // 7. Sub Group (subGroup) validation on both products and price_list_items (<= 60 chars allowed, > 60 rejected)
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_with_subgroup").set({
      ...productPayload(ADMIN_UID),
      category: "Pipes",
      subGroup: "CPVC Fittings",
    })
  );
  await assertSucceeds(
    ownerDb.collection("products").doc("prod_with_subgroup").update({
      subGroup: "UPVC Fittings",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(
    ownerDb.collection("products").doc("prod_bad_subgroup").set({
      ...productPayload(ADMIN_UID),
      category: "Pipes",
      subGroup: "S".repeat(61),
    })
  );
  await assertSucceeds(
    ownerDb.collection("price_list_items").doc("pl_with_subgroup").set(
      priceListPayload(ADMIN_UID, {
        name: "CPVC Elbow 1 Inch",
        nameKey: "cpvc elbow 1 inch",
        category: "Pipes",
        subGroup: "CPVC Fittings",
      })
    )
  );
  await assertSucceeds(
    ownerDb.collection("price_list_items").doc("pl_with_subgroup").update({
      subGroup: "Heavy Duty CPVC",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(
    ownerDb.collection("price_list_items").doc("pl_bad_subgroup").set(
      priceListPayload(ADMIN_UID, {
        name: "Oversized SubGroup Item",
        nameKey: "oversized subgroup item",
        subGroup: "S".repeat(61),
      })
    )
  );
});

test("Party City: Optional city field allowed on create/update up to 60 chars and rejected above 60", async () => {
  const ownerDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set(staffPayload(EMP_EMAIL, "EMPLOYEE", true))
  );

  await assertSucceeds(
    ownerDb.collection("parties").doc("party_city_1").set({
      ...partyPayload(ADMIN_UID),
      city: "Indore",
    })
  );
  await assertSucceeds(
    ownerDb.collection("parties").doc("party_city_1").update({
      city: "Ujjain",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertSucceeds(
    empDb.collection("parties").doc("party_city_emp").set({
      ...partyPayload(EMP_UID),
      city: "Dewas",
    })
  );
  await assertSucceeds(
    empDb.collection("parties").doc("party_city_emp").update({
      city: "Pithampur",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(
    ownerDb.collection("parties").doc("party_city_bad").set({
      ...partyPayload(ADMIN_UID),
      city: "C".repeat(61),
    })
  );
  await assertFails(
    ownerDb.collection("parties").doc("party_city_1").update({
      city: "C".repeat(61),
      updatedAt: pastTimestamp(500),
    })
  );
});

test("Employee & Second Admin Delete Permission (canDelete): Employees can ONLY delete own Orders (NEVER Items, Price List, Parties, or Payments)", async () => {
  const ownerDb = adminContext().firestore();
  const secondAdminDb = secondAdminContext().firestore();
  const emp1Db = employeeContext().firestore();
  const emp2Db = employee2Context().firestore();

  const priceListPayload = (uid, overrides = {}) => ({
    createdByUid: uid,
    name: "Copper Wire 1.5mm",
    nameKey: "copper wire 1.5mm",
    category: "Wires & Cables",
    unit: "Coil",
    rate: 1250.0,
    gstPercent: 18.0,
    mrp: 1500.0,
    minOrderQty: "5 Coils",
    description: "FR PVC insulated flame-retardant wire, 90m coil",
    photoBase64: "sample_price_list_photo_b64",
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
    ...overrides,
  });

  // Seed staff: Emp1 starts with canDelete=false; Emp2 has canDelete=true; Second Admin has canDelete=false
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, true),
      canCreateItem: true,
      canViewPriceList: true,
      canDelete: false,
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true, true, true),
      name: "Amit Joshi",
      canCreateItem: true,
      canViewPriceList: true,
      canDelete: true,
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(SECOND_ADMIN_EMAIL).set({
      ...staffPayload(SECOND_ADMIN_EMAIL, "ADMIN", true, true, true),
      name: "Second Admin No Delete",
      canCreateItem: true,
      canViewPriceList: true,
      canDelete: false,
    })
  );

  // Seed records owned by Owner, Emp1, and Emp2
  await assertSucceeds(ownerDb.collection("parties").doc("p_owner").set(partyPayload(ADMIN_UID)));
  await assertSucceeds(emp1Db.collection("parties").doc("p_emp1").set(partyPayload(EMP_UID)));
  await assertSucceeds(emp2Db.collection("parties").doc("p_emp2").set(partyPayload(EMP2_UID)));

  await assertSucceeds(ownerDb.collection("products").doc("prod_owner").set(productPayload(ADMIN_UID)));
  await assertSucceeds(emp1Db.collection("products").doc("prod_emp1").set(productPayload(EMP_UID)));
  await assertSucceeds(emp2Db.collection("products").doc("prod_emp2").set(productPayload(EMP2_UID)));
  await assertSucceeds(ownerDb.collection("stock_movements").doc("mov_owner").set(stockMovementPayload(ADMIN_UID, "prod_owner", 5.0, "INITIAL_STOCK")));

  await assertSucceeds(ownerDb.collection("price_list_items").doc("pl_owner").set(priceListPayload(ADMIN_UID, { name: "PL Owner", nameKey: "pl owner" })));
  await assertSucceeds(emp1Db.collection("price_list_items").doc("pl_emp1").set(priceListPayload(EMP_UID, { name: "PL Emp1", nameKey: "pl emp1" })));
  await assertSucceeds(emp2Db.collection("price_list_items").doc("pl_emp2").set(priceListPayload(EMP2_UID, { name: "PL Emp2", nameKey: "pl emp2" })));

  await assertSucceeds(ownerDb.collection("orders").doc("ord_owner").set(orderPayload(ADMIN_UID, "p_owner")));
  await assertSucceeds(emp1Db.collection("orders").doc("ord_emp1").set(orderPayload(EMP_UID, "p_emp1")));
  await assertSucceeds(
    emp2Db.collection("orders").doc("ord_emp2").set({
      ...orderPayload(EMP2_UID, "p_emp2"),
      items: [
        {
          productId: "prod_owner",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 2.0,
          unitPrice: 1250.0,
          lineTotal: 2500.0,
        },
        {
          productId: "prod_emp1",
          productName: "MCB 16A",
          sku: "MCB-16",
          unit: "Pcs",
          quantity: 2.0,
          unitPrice: 250.0,
          lineTotal: 500.0,
        },
      ],
      subtotal: 3000.0,
      grandTotal: 3000.0,
    })
  );

  await assertSucceeds(ownerDb.collection("payments").doc("pay_owner").set(paymentPayload(ADMIN_UID, "p_owner")));
  await assertSucceeds(emp1Db.collection("payments").doc("pay_emp1").set(paymentPayload(EMP_UID, "p_emp1")));
  await assertSucceeds(emp2Db.collection("payments").doc("pay_emp2").set(paymentPayload(EMP2_UID, "p_emp2")));

  // 1. Emp1 (canDelete=false) is DENIED deleting even own orders or any catalog items
  await assertFails(emp1Db.collection("orders").doc("ord_emp1").delete());
  await assertFails(emp1Db.collection("parties").doc("p_emp1").delete());
  await assertFails(emp1Db.collection("payments").doc("pay_emp1").delete());
  await assertFails(emp1Db.collection("products").doc("prod_emp1").delete());
  await assertFails(emp1Db.collection("price_list_items").doc("pl_emp1").delete());

  // 2. Emp2 (canDelete=true) CANNOT delete another user's order, /staff, /stock_movements, OR ANY item/price-list/party/payment
  await assertFails(emp2Db.collection("orders").doc("ord_owner").delete());
  await assertFails(emp2Db.collection("orders").doc("ord_emp1").delete());
  await assertFails(emp2Db.collection("parties").doc("p_owner").delete());
  await assertFails(emp2Db.collection("parties").doc("p_emp1").delete());
  await assertFails(emp2Db.collection("parties").doc("p_emp2").delete());
  await assertFails(emp2Db.collection("payments").doc("pay_owner").delete());
  await assertFails(emp2Db.collection("payments").doc("pay_emp1").delete());
  await assertFails(emp2Db.collection("payments").doc("pay_emp2").delete());
  await assertFails(emp2Db.collection("products").doc("prod_owner").delete());
  await assertFails(emp2Db.collection("products").doc("prod_emp1").delete());
  await assertFails(emp2Db.collection("products").doc("prod_emp2").delete());
  await assertFails(emp2Db.collection("price_list_items").doc("pl_owner").delete());
  await assertFails(emp2Db.collection("price_list_items").doc("pl_emp1").delete());
  await assertFails(emp2Db.collection("price_list_items").doc("pl_emp2").delete());
  await assertFails(emp2Db.collection("staff").doc(EMP_EMAIL).delete());
  await assertFails(emp2Db.collection("stock_movements").doc("mov_owner").delete());

  // 3. Emp2 (canDelete=true) CAN remove a saved line item while editing own order
  await assertSucceeds(
    emp2Db.collection("orders").doc("ord_emp2").update({
      items: [
        {
          productId: "prod_owner",
          productName: "Copper Cable 2.5mm",
          sku: "CC-250",
          unit: "Carton",
          quantity: 2.0,
          unitPrice: 1250.0,
          lineTotal: 2500.0,
        },
      ],
      subtotal: 2500.0,
      grandTotal: 2500.0,
      updatedAt: pastTimestamp(1000),
    })
  );

  // 4. Emp2 (canDelete=true) CAN delete own order ONLY
  await assertSucceeds(emp2Db.collection("orders").doc("ord_emp2").delete());

  // 5. Second Admin with canDelete=false is DENIED deleting records until Owner enables canDelete=true
  await assertFails(secondAdminDb.collection("orders").doc("ord_emp1").delete());
  await assertFails(secondAdminDb.collection("products").doc("prod_owner").delete());
  await assertFails(secondAdminDb.collection("price_list_items").doc("pl_owner").delete());

  // 6. Owner toggles Emp1 canDelete=true -> Emp1 can delete own order ONLY (still DENIED deleting items/parties/payments)
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canDelete: true,
      updatedAt: pastTimestamp(900),
    })
  );
  await assertSucceeds(emp1Db.collection("orders").doc("ord_emp1").delete());
  await assertFails(emp1Db.collection("payments").doc("pay_emp1").delete());
  await assertFails(emp1Db.collection("parties").doc("p_emp1").delete());
  await assertFails(emp1Db.collection("products").doc("prod_emp1").delete());
  await assertFails(emp1Db.collection("price_list_items").doc("pl_emp1").delete());

  // 7. Bootstrap Owner ALWAYS retains delete capability across all collections
  await assertSucceeds(ownerDb.collection("orders").doc("ord_owner").delete());
  await assertSucceeds(ownerDb.collection("payments").doc("pay_owner").delete());
  await assertSucceeds(ownerDb.collection("parties").doc("p_owner").delete());
  await assertSucceeds(ownerDb.collection("products").doc("prod_owner").delete());
  await assertSucceeds(ownerDb.collection("products").doc("prod_emp1").delete());
  await assertSucceeds(ownerDb.collection("products").doc("prod_emp2").delete());
  await assertSucceeds(ownerDb.collection("price_list_items").doc("pl_owner").delete());
  await assertSucceeds(ownerDb.collection("price_list_items").doc("pl_emp1").delete());
  await assertSucceeds(ownerDb.collection("price_list_items").doc("pl_emp2").delete());
});

test("Delivery App bridge: delivery_boys CRUD, atomic order + delivery_assignments batch, RBAC & schema enforcement", async () => {
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const emp1Db = testEnv.authenticatedContext(EMP_UID, { email: EMP_EMAIL, email_verified: true }).firestore();
  const emp2Db = testEnv.authenticatedContext(EMP2_UID, { email: EMP2_EMAIL, email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const deliveryBoyPayload = (uid, overrides = {}) => ({
    createdByUid: uid,
    name: "Raju Delivery",
    phone: "9826012345",
    vehicleOrRoute: "MP09 Tempo - Indore",
    active: true,
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
    ...overrides,
  });

  const deliveryAssignmentPayload = (orderId, uid, overrides = {}) => ({
    orderId,
    orderNumber: "BD-2026-0101",
    partyName: "Shree Ganesh Hardware",
    partyMobile: "9826099999",
    partyAddress: "Vijay Nagar, Indore",
    orderLocation: "Warehouse Local Order - Vijay Nagar",
    transportName: "Self Delivery",
    itemsSummary: "Copper Cable 2.5mm (2 Carton)",
    itemCount: 1,
    grandTotal: 2500.0,
    balanceDue: 2500.0,
    deliveryBoyId: "boy_1",
    deliveryBoyName: "Raju Delivery",
    deliveryBoyPhone: "9826012345",
    deliveryStatus: "ASSIGNED",
    deliveryNotes: "Deliver before 6 PM",
    assignedByUid: uid,
    assignedByName: "Staff User",
    assignedAtMillis: Date.now() - 2000,
    createdAt: pastTimestamp(4000),
    updatedAt: pastTimestamp(4000),
    ...overrides,
  });

  // Seed staff & parties
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, true),
      canCreateOrder: true,
      canDeliverOrder: false,
      canDelete: false,
    })
  );
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP2_EMAIL).set({
      ...staffPayload(EMP2_EMAIL, "EMPLOYEE", true, true, true),
      name: "Emp Two",
      canCreateOrder: true,
      canDeliverOrder: false,
      canDelete: true,
    })
  );
  await assertSucceeds(ownerDb.collection("parties").doc("p_del_owner").set(partyPayload(ADMIN_UID)));
  await assertSucceeds(emp1Db.collection("parties").doc("p_del_emp1").set(partyPayload(EMP_UID)));

  // 1. Outsider & unauthenticated cannot read/write delivery_boys or delivery_assignments
  await assertFails(unauthDb.collection("delivery_boys").get());
  await assertFails(outsiderDb.collection("delivery_boys").get());
  await assertFails(outsiderDb.collection("delivery_boys").doc("boy_bad").set(deliveryBoyPayload(OUTSIDER_UID)));
  await assertFails(outsiderDb.collection("delivery_assignments").get());

  // 2. Admin & active Employee can create and list delivery_boys
  await assertSucceeds(ownerDb.collection("delivery_boys").doc("boy_1").set(deliveryBoyPayload(ADMIN_UID)));
  await assertSucceeds(emp1Db.collection("delivery_boys").doc("boy_2").set(deliveryBoyPayload(EMP_UID, { name: "Sonu Rider", phone: "9826077777" })));
  await assertSucceeds(emp1Db.collection("delivery_boys").get());
  await assertSucceeds(emp1Db.collection("delivery_boys").doc("boy_1").get());

  // Reject ghost field or spoofed createdByUid on delivery_boys
  await assertFails(
    emp1Db.collection("delivery_boys").doc("boy_spoof").set(deliveryBoyPayload(ADMIN_UID))
  );
  await assertFails(
    ownerDb.collection("delivery_boys").doc("boy_ghost").set(deliveryBoyPayload(ADMIN_UID, { extraFlag: true }))
  );

  // Employee can update own delivery boy, NOT Admin's; Admin can update any
  await assertSucceeds(
    emp1Db.collection("delivery_boys").doc("boy_2").update({
      vehicleOrRoute: "Bike - Dewas Naka",
      updatedAt: pastTimestamp(2000),
    })
  );
  await assertFails(
    emp1Db.collection("delivery_boys").doc("boy_1").update({
      vehicleOrRoute: "Hacked Route",
      updatedAt: pastTimestamp(2000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("delivery_boys").doc("boy_2").update({
      active: false,
      updatedAt: pastTimestamp(1500),
    })
  );

  // 3. Atomic batch: Employee creates Order + DeliveryAssignment together (existsAfter passes!)
  const empBatch = emp1Db.batch();
  empBatch.set(emp1Db.collection("orders").doc("ord_del_emp1"), {
    ...orderPayload(EMP_UID, "p_del_emp1"),
    deliveryBoyId: "boy_1",
    deliveryBoyName: "Raju Delivery",
    deliveryBoyPhone: "9826012345",
    deliveryAssignmentStatus: "ASSIGNED",
    deliveryAssignedAtMillis: Date.now() - 2000,
    deliveryNotes: "Deliver before 6 PM",
  });
  empBatch.set(
    emp1Db.collection("delivery_assignments").doc("ord_del_emp1"),
    deliveryAssignmentPayload("ord_del_emp1", EMP_UID)
  );
  await assertSucceeds(empBatch.commit());

  // Reject delivery_assignment if docId != orderId or order doesn't exist
  await assertFails(
    ownerDb.collection("delivery_assignments").doc("wrong_id").set(
      deliveryAssignmentPayload("ord_del_emp1", ADMIN_UID)
    )
  );
  await assertFails(
    ownerDb.collection("delivery_assignments").doc("nonexistent_order").set(
      deliveryAssignmentPayload("nonexistent_order", ADMIN_UID)
    )
  );

  // 4. Owner creates Order without boy, then assigns boy later (update order + create delivery_assignment)
  await assertSucceeds(
    ownerDb.collection("orders").doc("ord_del_owner").set(orderPayload(ADMIN_UID, "p_del_owner"))
  );
  const assignLaterBatch = ownerDb.batch();
  assignLaterBatch.update(ownerDb.collection("orders").doc("ord_del_owner"), {
    deliveryBoyId: "boy_1",
    deliveryBoyName: "Raju Delivery",
    deliveryBoyPhone: "9826012345",
    deliveryAssignmentStatus: "ASSIGNED",
    deliveryAssignedAtMillis: Date.now() - 1000,
    deliveryNotes: "Call before reaching",
    updatedAt: pastTimestamp(1000),
  });
  assignLaterBatch.set(
    ownerDb.collection("delivery_assignments").doc("ord_del_owner"),
    deliveryAssignmentPayload("ord_del_owner", ADMIN_UID, { deliveryNotes: "Call before reaching" })
  );
  await assertSucceeds(assignLaterBatch.commit());

  // 5. Re-assigning updates existing delivery_assignment cleanly (preserving createdAt & orderId)
  await assertSucceeds(
    emp1Db.collection("delivery_assignments").doc("ord_del_emp1").update({
      deliveryBoyId: "boy_2",
      deliveryBoyName: "Sonu Rider",
      deliveryBoyPhone: "9826077777",
      deliveryStatus: "OUT_FOR_DELIVERY",
      updatedAt: pastTimestamp(500),
    })
  );

  // Invalid deliveryStatus or mutating orderId/createdAt is rejected
  await assertFails(
    ownerDb.collection("delivery_assignments").doc("ord_del_owner").update({
      deliveryStatus: "INVALID_STATE",
      updatedAt: pastTimestamp(400),
    })
  );
  await assertFails(
    ownerDb.collection("delivery_assignments").doc("ord_del_owner").update({
      orderId: "ord_del_emp1",
      updatedAt: pastTimestamp(400),
    })
  );

  // 6. RBAC isolation on delivery_assignments: Emp1 can read own, CANNOT read/update Owner's; Admin reads all
  await assertSucceeds(emp1Db.collection("delivery_assignments").doc("ord_del_emp1").get());
  await assertFails(emp1Db.collection("delivery_assignments").doc("ord_del_owner").get());
  await assertFails(
    emp2Db.collection("delivery_assignments").doc("ord_del_emp1").update({
      deliveryNotes: "Cross employee tamper",
      updatedAt: pastTimestamp(300),
    })
  );
  await assertSucceeds(ownerDb.collection("delivery_assignments").get());

  // 7. Delete RBAC on delivery_boys & delivery_assignments
  await assertFails(emp1Db.collection("delivery_boys").doc("boy_2").delete()); // canDelete=false
  await assertFails(emp1Db.collection("delivery_assignments").doc("ord_del_emp1").delete()); // canDelete=false
  await assertSucceeds(ownerDb.collection("delivery_boys").doc("boy_2").delete());
  await assertSucceeds(ownerDb.collection("delivery_assignments").doc("ord_del_emp1").delete());
});

test("Companion Delivery App (1:968981325927:android:a2c2df022f5adfcc474cc2): Delivery Boy email-scoped list/get & live status updates", async () => {
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const rajuEmail = "raju.rider@gmail.com";
  const sonuEmail = "sonu.rider@gmail.com";
  const rajuDb = testEnv.authenticatedContext("uid_raju_rider", { email: rajuEmail, email_verified: true }).firestore();
  const rajuUnverifiedDb = testEnv.authenticatedContext("uid_raju_unverified", { email: rajuEmail, email_verified: false }).firestore();
  const sonuDb = testEnv.authenticatedContext("uid_sonu_rider", { email: sonuEmail, email_verified: true }).firestore();

  // Owner seeds party, delivery boys with Gmail, and two orders with assignments
  await assertSucceeds(ownerDb.collection("parties").doc("p_comp_1").set(partyPayload(ADMIN_UID)));
  await assertSucceeds(
    ownerDb.collection("delivery_boys").doc("boy_raju").set({
      createdByUid: ADMIN_UID,
      name: "Raju Rider",
      phone: "9826011111",
      email: rajuEmail,
      vehicleOrRoute: "Indore Central",
      active: true,
      createdAt: pastTimestamp(5000),
      updatedAt: pastTimestamp(5000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("delivery_boys").doc("boy_raju").update({
      email: rajuEmail,
      updatedAt: pastTimestamp(4500),
    })
  );

  const batch1 = ownerDb.batch();
  batch1.set(ownerDb.collection("orders").doc("ord_comp_raju"), orderPayload(ADMIN_UID, "p_comp_1"));
  batch1.set(ownerDb.collection("delivery_assignments").doc("ord_comp_raju"), {
    orderId: "ord_comp_raju",
    orderNumber: "BD-2026-0501",
    partyName: "Shree Ram Traders",
    partyMobile: "9826099999",
    partyAddress: "Sapna Sangeeta, Indore",
    orderLocation: "Warehouse Local Order - Sapna Sangeeta",
    transportName: "Self",
    itemsSummary: "LED Bulb 9W (5 Box)",
    itemCount: 1,
    grandTotal: 4500.0,
    balanceDue: 4500.0,
    deliveryBoyId: "boy_raju",
    deliveryBoyName: "Raju Rider",
    deliveryBoyPhone: "9826011111",
    deliveryBoyEmail: rajuEmail,
    deliveryStatus: "ASSIGNED",
    deliveryNotes: "Call before reaching",
    assignedByUid: ADMIN_UID,
    assignedByName: "Admin",
    assignedAtMillis: Date.now() - 3000,
    createdAt: pastTimestamp(4000),
    updatedAt: pastTimestamp(4000),
  });
  await assertSucceeds(batch1.commit());

  const batch2 = ownerDb.batch();
  batch2.set(ownerDb.collection("orders").doc("ord_comp_sonu"), orderPayload(ADMIN_UID, "p_comp_1"));
  batch2.set(ownerDb.collection("delivery_assignments").doc("ord_comp_sonu"), {
    orderId: "ord_comp_sonu",
    orderNumber: "BD-2026-0502",
    partyName: "Dewas Hardware",
    partyMobile: "9826088888",
    partyAddress: "AB Road, Dewas",
    orderLocation: "Warehouse Outstation Order - Dewas",
    transportName: "Tempo",
    itemsSummary: "PVC Pipe (10 Bundle)",
    itemCount: 1,
    grandTotal: 7800.0,
    balanceDue: 7800.0,
    deliveryBoyId: "boy_sonu",
    deliveryBoyName: "Sonu Rider",
    deliveryBoyPhone: "9826022222",
    deliveryBoyEmail: sonuEmail,
    deliveryStatus: "ASSIGNED",
    deliveryNotes: "",
    assignedByUid: ADMIN_UID,
    assignedByName: "Admin",
    assignedAtMillis: Date.now() - 3000,
    createdAt: pastTimestamp(4000),
    updatedAt: pastTimestamp(4000),
  });
  await assertSucceeds(batch2.commit());

  // 1. Raju (verified Gmail, NOT in /staff) CAN query his assigned orders and get his doc
  await assertSucceeds(
    rajuDb.collection("delivery_assignments").where("deliveryBoyEmail", "==", rajuEmail).get()
  );
  await assertSucceeds(rajuDb.collection("delivery_assignments").doc("ord_comp_raju").get());

  // 2. Raju CANNOT list unfiltered delivery_assignments, CANNOT read Sonu's order, CANNOT read BD Ent core collections
  await assertFails(rajuDb.collection("delivery_assignments").get());
  await assertFails(rajuDb.collection("delivery_assignments").doc("ord_comp_sonu").get());
  await assertFails(rajuDb.collection("delivery_assignments").where("deliveryBoyEmail", "==", sonuEmail).get());
  await assertFails(rajuDb.collection("orders").get());
  await assertFails(rajuDb.collection("parties").get());
  await assertFails(rajuUnverifiedDb.collection("delivery_assignments").doc("ord_comp_raju").get());

  // 3. Raju CAN update live deliveryStatus (OUT_FOR_DELIVERY -> DELIVERED / FAILED) & deliveryNotes on his assigned order
  await assertSucceeds(
    rajuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      deliveryStatus: "OUT_FOR_DELIVERY",
      deliveryNotes: "Picked up from warehouse",
      updatedAt: pastTimestamp(2000),
    })
  );
  await assertSucceeds(
    rajuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      deliveryStatus: "DELIVERED",
      deliveryNotes: "Delivered to shop owner",
      updatedAt: pastTimestamp(1500),
    })
  );

  // 4. Raju CANNOT tamper with grandTotal, partyName, deliveryBoyEmail, set UNASSIGNED, update Sonu's doc, or delete
  await assertFails(
    rajuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      grandTotal: 1.0,
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(
    rajuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      deliveryBoyEmail: sonuEmail,
      updatedAt: pastTimestamp(900),
    })
  );
  await assertFails(
    rajuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      deliveryStatus: "UNASSIGNED",
      updatedAt: pastTimestamp(800),
    })
  );
  await assertFails(
    sonuDb.collection("delivery_assignments").doc("ord_comp_raju").update({
      deliveryStatus: "FAILED",
      updatedAt: pastTimestamp(700),
    })
  );
  await assertFails(rajuDb.collection("delivery_assignments").doc("ord_comp_raju").delete());
});

test("Item Group Cover Photos (item_group_photos): RBAC, Schema Validation & Immutable createdAt", async () => {
  const ownerDb = adminContext().firestore();
  const empDb = employeeContext().firestore();
  const outsiderDb = outsiderContext().firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const secondBuiltIn = testEnv.authenticatedContext("second_builtin_gp", {
    email: "siyramp138@gmail.com",
    email_verified: true,
  }).firestore();

  const groupPhotoPayload = (uid, overrides = {}) => ({
    groupName: "Wires & Cables",
    photoBase64: "sample_group_cover_photo_b64",
    updatedByUid: uid,
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
    ...overrides,
  });

  // 1. Seed employee with canCreateItem=false initially
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreateItem: false,
      canDelete: false,
    })
  );

  // 2. Unauthenticated & outsider are denied read/write
  await assertFails(unauthDb.collection("item_group_photos").get());
  await assertFails(outsiderDb.collection("item_group_photos").get());
  await assertFails(
    outsiderDb.collection("item_group_photos").doc("grp_wires_cables").set(groupPhotoPayload(OUTSIDER_UID))
  );

  // 3. Owner and Built-in Second Admin can create & update group cover photos
  await assertSucceeds(
    ownerDb.collection("item_group_photos").doc("grp_wires_cables").set(groupPhotoPayload(ADMIN_UID))
  );
  await assertSucceeds(
    secondBuiltIn.collection("item_group_photos").doc("grp_wires_cables").update({
      photoBase64: "updated_cover_by_second_admin",
      updatedByUid: "second_builtin_gp",
      updatedAt: pastTimestamp(3000),
    })
  );

  // 4. Active employee can read/list group cover photos, but CANNOT write/delete when canCreateItem=false
  await assertSucceeds(empDb.collection("item_group_photos").get());
  await assertSucceeds(empDb.collection("item_group_photos").doc("grp_wires_cables").get());
  await assertFails(
    empDb.collection("item_group_photos").doc("grp_switches").set(groupPhotoPayload(EMP_UID, { groupName: "Switches" }))
  );
  await assertFails(
    empDb.collection("item_group_photos").doc("grp_wires_cables").update({
      photoBase64: "unauthorized_update",
      updatedByUid: EMP_UID,
      updatedAt: pastTimestamp(2500),
    })
  );
  await assertFails(empDb.collection("item_group_photos").doc("grp_wires_cables").delete());

  // 5. Grant canCreateItem=true -> Employee CAN create, update, and remove group cover photos
  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).update({
      canCreateItem: true,
      updatedAt: pastTimestamp(2200),
    })
  );
  await assertSucceeds(
    empDb.collection("item_group_photos").doc("grp_switches").set(groupPhotoPayload(EMP_UID, { groupName: "Switches" }))
  );
  await assertSucceeds(
    empDb.collection("item_group_photos").doc("grp_switches").update({
      photoBase64: "updated_switches_cover_b64",
      updatedByUid: EMP_UID,
      updatedAt: pastTimestamp(2000),
    })
  );

  // 6. Schema validation: empty/oversized photoBase64, spoofed updatedByUid, ghost field, or mutating createdAt MUST fail
  await assertFails(
    ownerDb.collection("item_group_photos").doc("grp_empty_photo").set(
      groupPhotoPayload(ADMIN_UID, { photoBase64: "" })
    )
  );
  await assertFails(
    ownerDb.collection("item_group_photos").doc("grp_huge_photo").set(
      groupPhotoPayload(ADMIN_UID, { photoBase64: "A".repeat(400001) })
    )
  );
  await assertFails(
    empDb.collection("item_group_photos").doc("grp_spoof_uid").set(
      groupPhotoPayload(ADMIN_UID, { groupName: "Spoofed" })
    )
  );
  await assertFails(
    ownerDb.collection("item_group_photos").doc("grp_ghost").set({
      ...groupPhotoPayload(ADMIN_UID),
      extraField: "not_allowed",
    })
  );
  await assertFails(
    ownerDb.collection("item_group_photos").doc("grp_wires_cables").update({
      createdAt: pastTimestamp(100),
      photoBase64: "tampered_created_at",
      updatedByUid: ADMIN_UID,
      updatedAt: pastTimestamp(100),
    })
  );

  // 7. Delete succeeds for authorized employee and Owner
  await assertSucceeds(empDb.collection("item_group_photos").doc("grp_switches").delete());
  await assertSucceeds(ownerDb.collection("item_group_photos").doc("grp_wires_cables").delete());
});

test("Products Item-Wise Description & Bulk Party Master Import Rules", async () => {
  const ownerDb = adminContext().firestore();
  const empDb = employeeContext().firestore();

  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreateItem: true,
    })
  );

  // 1. Admin creates product with valid item-wise description (<= 500 chars)
  await assertSucceeds(
    ownerDb.collection("products").doc("imp_0001").set({
      ...productPayload(ADMIN_UID),
      description: "Brand/Group: Keva • Flavour/Essence • Pack/Size: 500ml • Unit: Bottle",
    })
  );

  // 2. Admin partial-updates description only (backfill pattern, preserves createdAt)
  await assertSucceeds(
    ownerDb.collection("products").doc("imp_0001").update({
      description: "Updated item-wise notes for bakery flavouring.",
      updatedAt: pastTimestamp(2000),
    })
  );

  // 3. Employee cannot overwrite Admin product description (only stockQty on own items)
  await assertFails(
    empDb.collection("products").doc("imp_0001").update({
      description: "Unauthorized edit",
      updatedAt: pastTimestamp(1500),
    })
  );

  // 4. Oversized (> 500 chars) or non-string description MUST fail
  await assertFails(
    ownerDb.collection("products").doc("imp_oversized").set({
      ...productPayload(ADMIN_UID),
      description: "D".repeat(501),
    })
  );
  await assertFails(
    ownerDb.collection("products").doc("imp_bad_type").set({
      ...productPayload(ADMIN_UID),
      description: 12345,
    })
  );

  // 5. Bulk party master creation with deterministic ID & auto-detected city succeeds
  await assertSucceeds(
    ownerDb.collection("parties").doc("pty_0001").set({
      ...partyPayload(ADMIN_UID, ""),
      name: "24 hours bakery",
      mobile: "",
      gstOrAddress: "",
      city: "Indore",
      partyType: "CUSTOMER",
      openingBalance: 0.0,
    })
  );
});

test("Nested Catalog Folders (catalog_folders) & Deep Product Category Paths: RBAC and Schema Validation", async () => {
  const ownerDb = adminContext().firestore();
  const empDb = employeeContext().firestore();
  const outsiderDb = outsiderContext().firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    ownerDb.collection("staff").doc(EMP_EMAIL).set({
      ...staffPayload(EMP_EMAIL, "EMPLOYEE", true, true, false),
      canCreateItem: true,
    })
  );

  const folderPayload = (uid, pathStr) => ({
    path: pathStr,
    createdByUid: uid,
    createdAt: pastTimestamp(5000),
    updatedAt: pastTimestamp(5000),
  });

  // 1. Admin and authorized Employee (canCreateItem=true) can create nested folders
  await assertSucceeds(
    ownerDb.collection("catalog_folders").doc("fld_bakery_premix_eggless").set(
      folderPayload(ADMIN_UID, "Bakery / Premix / Eggless")
    )
  );
  await assertSucceeds(
    empDb.collection("catalog_folders").doc("fld_keva_flavours_liquid").set(
      folderPayload(EMP_UID, "Keva / Flavours / Liquid / 500ml")
    )
  );

  // 2. Staff can read/list catalog_folders; outsiders & unauthenticated are denied
  await assertSucceeds(empDb.collection("catalog_folders").get());
  await assertFails(outsiderDb.collection("catalog_folders").get());
  await assertFails(unauthDb.collection("catalog_folders").get());
  await assertFails(
    outsiderDb.collection("catalog_folders").doc("fld_hack").set(folderPayload("outsider_uid", "Hacked"))
  );

  // 3. Oversized (> 240 chars) or spoofed createdByUid MUST fail
  await assertFails(
    ownerDb.collection("catalog_folders").doc("fld_too_long").set(
      folderPayload(ADMIN_UID, "A".repeat(241))
    )
  );
  await assertFails(
    empDb.collection("catalog_folders").doc("fld_spoof").set(
      folderPayload(ADMIN_UID, "Spoofed")
    )
  );

  // 4. Product with deep nested category path (<= 240 chars) succeeds; > 240 chars fails
  const deepPath = "Bakery / Cake Premixes / Chocolate / Dark Truffle / Commercial 5Kg";
  await assertSucceeds(
    ownerDb.collection("products").doc("prd_nested_folder").set({
      ...productPayload(ADMIN_UID),
      category: deepPath,
    })
  );
  await assertFails(
    ownerDb.collection("products").doc("prd_nested_too_long").set({
      ...productPayload(ADMIN_UID),
      category: "F".repeat(241),
    })
  );

  // 5. Delete RBAC: Admin can delete folder; Employee with canDelete=false cannot
  await assertFails(empDb.collection("catalog_folders").doc("fld_keva_flavours_liquid").delete());
  await assertSucceeds(ownerDb.collection("catalog_folders").doc("fld_keva_flavours_liquid").delete());
});



