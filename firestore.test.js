const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const WORKSHOP_ID = "reshoes_main";

const OWNER_UID = "uid_owner_01";
const OWNER_EMAIL = "shoesre7@gmail.com";
const ADMIN_UID = "uid_admin_01";
const ADMIN_EMAIL = "admin@reshoes.id";
const TECH1_UID = "uid_tech_01";
const TECH1_EMAIL = "tech1@reshoes.id";
const TECH2_UID = "uid_tech_02";
const TECH2_EMAIL = "tech2@reshoes.id";
const OUTSIDER_UID = "uid_outsider_99";
const OUTSIDER_EMAIL = "random@outsider.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function sanitizeInviteKey(email) {
  return email
    .toLowerCase()
    .replace(/[^a-z0-9]/g, "_");
}

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function adminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function tech1Db() {
  return testEnv
    .authenticatedContext(TECH1_UID, {
      email: TECH1_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function tech2Db() {
  return testEnv
    .authenticatedContext(TECH2_UID, {
      email: TECH2_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function outsiderDb() {
  return testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: OUTSIDER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

async function seedSixAccountRoster() {
  const ts = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("workshop_members").doc(OWNER_UID).set({
      workshopId: WORKSHOP_ID,
      uid: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner ReShoes",
      role: "OWNER",
      slotCode: "OWNER",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workshop_members").doc(ADMIN_UID).set({
      workshopId: WORKSHOP_ID,
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Admin Workshop",
      role: "ADMIN",
      slotCode: "ADMIN",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workshop_members").doc(TECH1_UID).set({
      workshopId: WORKSHOP_ID,
      uid: TECH1_UID,
      email: TECH1_EMAIL,
      displayName: "Andi",
      role: "TECHNICIAN",
      slotCode: "TEK-01",
      linkedTechnicianId: "tech_01",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workshop_members").doc(TECH2_UID).set({
      workshopId: WORKSHOP_ID,
      uid: TECH2_UID,
      email: TECH2_EMAIL,
      displayName: "Budi",
      role: "TECHNICIAN",
      slotCode: "TEK-02",
      linkedTechnicianId: "tech_02",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("system_settings").doc("settings_default").set({
      workshopId: WORKSHOP_ID,
      shopName: "ReShoes Shoecare",
      maxActiveTasksPerTech: 3,
      orderSequence: 10,
      biMonthlyCycleMonths: 2,
      updatedByUid: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });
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

// =========================================================================
// 1. UNAUTHENTICATED, OUTSIDER & EMAIL SPOOFING TESTS
// =========================================================================

test("Unauthenticated user and outsider are denied all reads & writes", async () => {
  await seedSixAccountRoster();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const outsider = outsiderDb();

  await assertFails(
    unauth.collection("orders").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertFails(
    outsider.collection("orders").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertFails(
    outsider.collection("workshop_members").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertFails(
    outsider.collection("owner_operating_expenses").where("workshopId", "==", WORKSHOP_ID).get()
  );
});

test("Email spoofing (unverified owner email) is strictly rejected", async () => {
  const spoofedOwner = testEnv
    .authenticatedContext("uid_spoof", {
      email: OWNER_EMAIL,
      email_verified: false,
    })
    .firestore();

  const ts = pastDate();
  await assertFails(
    spoofedOwner.collection("workshop_members").doc("uid_spoof").set({
      workshopId: WORKSHOP_ID,
      uid: "uid_spoof",
      email: OWNER_EMAIL,
      displayName: "Fake Owner",
      role: "OWNER",
      slotCode: "OWNER",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// =========================================================================
// 2. INVITE CLAIM FLOW & ANTI-ROLE-ESCALATION
// =========================================================================

test("Owner invites Technician -> Technician claims exact role -> self-escalation blocked", async () => {
  const ts = pastDate();
  const oDb = ownerDb();

  // Bootstrapped Owner registers self
  await assertSucceeds(
    oDb.collection("workshop_members").doc(OWNER_UID).set({
      workshopId: WORKSHOP_ID,
      uid: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner ReShoes",
      role: "OWNER",
      slotCode: "OWNER",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const inviteKey = sanitizeInviteKey(TECH1_EMAIL);
  await assertSucceeds(
    oDb.collection("workshop_invites").doc(inviteKey).set({
      workshopId: WORKSHOP_ID,
      email: TECH1_EMAIL,
      displayName: "Andi",
      role: "TECHNICIAN",
      slotCode: "TEK-01",
      linkedTechnicianId: "tech_01",
      active: true,
      createdByUid: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const t1Db = tech1Db();
  // Technician can read their own invite
  await assertSucceeds(t1Db.collection("workshop_invites").doc(inviteKey).get());

  // Technician CANNOT self-escalate to OWNER or ADMIN while claiming
  await assertFails(
    t1Db.collection("workshop_members").doc(TECH1_UID).set({
      workshopId: WORKSHOP_ID,
      uid: TECH1_UID,
      email: TECH1_EMAIL,
      displayName: "Andi",
      role: "ADMIN",
      slotCode: "TEK-01",
      linkedTechnicianId: "tech_01",
      inviteKey: inviteKey,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Technician succeeds when claiming EXACT invited role & slot
  await assertSucceeds(
    t1Db.collection("workshop_members").doc(TECH1_UID).set({
      workshopId: WORKSHOP_ID,
      uid: TECH1_UID,
      email: TECH1_EMAIL,
      displayName: "Andi",
      role: "TECHNICIAN",
      slotCode: "TEK-01",
      linkedTechnicianId: "tech_01",
      inviteKey: inviteKey,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Technician cannot self-edit role afterwards
  await assertFails(
    t1Db.collection("workshop_members").doc(TECH1_UID).update({
      role: "OWNER",
      updatedAt: pastDate(1000),
    })
  );
});

// =========================================================================
// 3. DEACTIVATED ACCOUNT IMMEDIATE REVOCATION & OWNER IMMUTABILITY
// =========================================================================

test("Deactivated account immediately loses all read/write access", async () => {
  await seedSixAccountRoster();
  const oDb = ownerDb();
  const t1Db = tech1Db();

  // Active tech can read orders with scoped query
  await assertSucceeds(
    t1Db.collection("orders").where("workshopId", "==", WORKSHOP_ID).get()
  );

  // Owner deactivates Tech 1
  await assertSucceeds(
    oDb.collection("workshop_members").doc(TECH1_UID).update({
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Tech 1 can still read own member doc (so UI shows deactivated screen),
  // but immediately loses access to ALL workshop collections!
  await assertSucceeds(t1Db.collection("workshop_members").doc(TECH1_UID).get());
  await assertFails(
    t1Db.collection("orders").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertFails(
    t1Db.collection("work_assignments").where("workshopId", "==", WORKSHOP_ID).get()
  );
});

test("Admin cannot delete or demote Owner or alter Owner-only financial center", async () => {
  await seedSixAccountRoster();
  const aDb = adminDb();
  const oDb = ownerDb();
  const ts = pastDate();

  // Admin cannot delete/update Owner member doc
  await assertFails(aDb.collection("workshop_members").doc(OWNER_UID).delete());
  await assertFails(
    aDb.collection("workshop_members").doc(OWNER_UID).update({
      role: "TECHNICIAN",
      active: false,
      updatedAt: pastDate(1000),
    })
  );

  // Admin cannot create invites
  await assertFails(
    aDb.collection("workshop_invites").doc("new_invite").set({
      workshopId: WORKSHOP_ID,
      email: "x@y.com",
      displayName: "Rogue",
      role: "ADMIN",
      slotCode: "ADMIN",
      active: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can write OPEX; Admin & Technician CANNOT read or write OPEX
  await assertSucceeds(
    oDb.collection("owner_operating_expenses").doc("opex_1").set({
      workshopId: WORKSHOP_ID,
      expenseDateMillis: Date.now() - 5000,
      categoryCode: "RENT_UTILITIES",
      categoryName: "Sewa & Utilitas",
      title: "Listrik Workshop",
      amountRp: 450000,
      paymentMethod: "Transfer Bank",
      status: "APPROVED",
      createdByUid: OWNER_UID,
      createdByName: "Owner ReShoes",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aDb.collection("owner_operating_expenses").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertFails(
    tech1Db().collection("owner_operating_expenses").where("workshopId", "==", WORKSHOP_ID).get()
  );
  await assertSucceeds(
    oDb.collection("owner_operating_expenses").where("workshopId", "==", WORKSHOP_ID).get()
  );
});

// =========================================================================
// 4. POS ORDER CREATION, QUERY ALIGNMENT & TECHNICIAN WORKFLOW ISOLATION
// =========================================================================

test("Admin creates order & increments orderSequence; Technician claims own task & cannot touch other tech's task", async () => {
  await seedSixAccountRoster();
  const aDb = adminDb();
  const t1Db = tech1Db();
  const t2Db = tech2Db();
  const ts = pastDate();

  // Admin increments orderSequence +1 (allowed), cannot alter shopName (denied)
  await assertSucceeds(
    aDb.collection("system_settings").doc("settings_default").update({
      orderSequence: 11,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aDb.collection("system_settings").doc("settings_default").update({
      shopName: "Hacked Shop",
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );

  // Admin creates order & waiting assignment
  await assertSucceeds(
    aDb.collection("orders").doc("ord_001").set({
      workshopId: WORKSHOP_ID,
      orderNumber: "RS-0011",
      customerName: "Raka",
      customerPhone: "08123456789",
      status: "OPEN",
      totalShoes: 1,
      archived: false,
      deadlineMillis: Date.now() + 86400000,
      totalBillRp: 75000,
      amountPaidRp: 75000,
      paymentStatus: "PAID",
      createdByUid: ADMIN_UID,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aDb.collection("work_assignments").doc("asg_001").set({
      workshopId: WORKSHOP_ID,
      orderId: "ord_001",
      orderNumber: "RS-0011",
      shoeId: "shoe_001",
      shoeCode: "RS-0011-A",
      serviceCode: "DEEP_CLEAN",
      serviceName: "Deep Clean",
      stageCode: "WET_CLEANING",
      stageName: "Wet Cleaning",
      stageOrder: 0,
      requiredSkill: "DEEP_CLEAN",
      estimatedMinutes: 25,
      wageSnapshotRp: 5000,
      requireQc: true,
      requirePhotoBefore: true,
      requirePhotoProcess: false,
      requirePhotoAfter: true,
      status: "WAITING",
      reworkCount: 0,
      photoCount: 0,
      archived: false,
      deadlineMillis: Date.now() + 86400000,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Technician CANNOT edit order billing or create orders
  await assertFails(
    t1Db.collection("orders").doc("ord_001").update({
      totalBillRp: 1000,
      updatedByUid: TECH1_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Tech 1 claims WAITING task
  await assertSucceeds(
    t1Db.collection("work_assignments").doc("asg_001").update({
      status: "CLAIMED",
      technicianId: "tech_01",
      technicianName: "Andi",
      assignedToUid: TECH1_UID,
      updatedByUid: TECH1_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Tech 2 CANNOT hijack or update Tech 1's claimed task
  await assertFails(
    t2Db.collection("work_assignments").doc("asg_001").update({
      status: "IN_PROGRESS",
      updatedByUid: TECH2_UID,
      updatedAt: pastDate(500),
    })
  );

  // Tech 1 CANNOT self-approve task to APPROVED (only Owner/Admin QC can)
  await assertFails(
    t1Db.collection("work_assignments").doc("asg_001").update({
      status: "APPROVED",
      updatedByUid: TECH1_UID,
      updatedAt: pastDate(500),
    })
  );

  // Tech 1 starts and submits to PENDING_QC
  await assertSucceeds(
    t1Db.collection("work_assignments").doc("asg_001").update({
      status: "IN_PROGRESS",
      startedAtMillis: Date.now() - 2000,
      updatedByUid: TECH1_UID,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    t1Db.collection("work_assignments").doc("asg_001").update({
      status: "PENDING_QC",
      workNotes: "Sudah bersih dan rapi",
      completedAtMillis: Date.now() - 1000,
      updatedByUid: TECH1_UID,
      updatedAt: pastDate(200),
    })
  );

  // Unfiltered query on top-level orders must FAIL; workshopId-filtered query SUCCEEDS
  await assertFails(aDb.collection("orders").get());
  await assertSucceeds(
    aDb.collection("orders").where("workshopId", "==", WORKSHOP_ID).get()
  );
});

// =========================================================================
// 5. EARNINGS ISOLATION, IMMUTABLE AUDIT LOGS & SHADOW/TIMESTAMP GUARDS
// =========================================================================

test("Technician reads ONLY own earnings; Audit logs are strictly immutable; future timestamp rejected", async () => {
  await seedSixAccountRoster();
  const aDb = adminDb();
  const oDb = ownerDb();
  const t1Db = tech1Db();
  const t2Db = tech2Db();
  const ts = pastDate();

  await assertSucceeds(
    aDb.collection("technician_earnings").doc("earn_001").set({
      workshopId: WORKSHOP_ID,
      technicianId: "tech_01",
      technicianName: "Andi",
      assignmentId: "asg_001",
      shoeId: "shoe_001",
      shoeCode: "RS-0011-A",
      serviceName: "Deep Clean",
      stageName: "Wet Cleaning",
      amountRp: 5000,
      periodMonth: "2026-11",
      paidStatus: "UNPAID",
      earnedAtMillis: Date.now() - 3000,
      createdAt: ts,
    })
  );

  // Tech 1 can list OWN earnings; Tech 2 cannot read Tech 1's earnings
  await assertSucceeds(
    t1Db
      .collection("technician_earnings")
      .where("workshopId", "==", WORKSHOP_ID)
      .where("technicianId", "==", "tech_01")
      .get()
  );
  await assertFails(
    t2Db.collection("technician_earnings").doc("earn_001").get()
  );
  await assertFails(
    t2Db
      .collection("technician_earnings")
      .where("workshopId", "==", WORKSHOP_ID)
      .get()
  );

  // Audit log create succeeds; update & delete strictly fail even for Owner
  await assertSucceeds(
    t1Db.collection("audit_logs").doc("aud_001").set({
      workshopId: WORKSHOP_ID,
      actorUid: TECH1_UID,
      actorName: "Andi",
      actorRole: "TECHNICIAN",
      action: "STAGE_STARTED",
      entityType: "work_assignments",
      entityId: "asg_001",
      details: "Memulai tahap Wet Cleaning",
      createdAt: ts,
    })
  );
  await assertFails(
    oDb.collection("audit_logs").doc("aud_001").update({ details: "Tampered" })
  );
  await assertFails(oDb.collection("audit_logs").doc("aud_001").delete());

  // Future timestamp & shadow ghost field rejected
  await assertFails(
    oDb.collection("audit_logs").doc("aud_future").set({
      workshopId: WORKSHOP_ID,
      actorUid: OWNER_UID,
      actorName: "Owner",
      actorRole: "OWNER",
      action: "TEST",
      entityType: "orders",
      entityId: "ord_1",
      details: "Future ts",
      createdAt: futureDate(),
    })
  );
  await assertFails(
    oDb.collection("audit_logs").doc("aud_ghost").set({
      workshopId: WORKSHOP_ID,
      actorUid: OWNER_UID,
      actorName: "Owner",
      actorRole: "OWNER",
      action: "TEST",
      entityType: "orders",
      entityId: "ord_1",
      details: "Ghost field",
      ghostAdminOverride: true,
      createdAt: ts,
    })
  );
});

// =========================================================================
// 8. COLD-START OWNER EMPTY DB BOOTSTRAP & MULTI-SHOE PER-SHOE PHOTO ORDER
// =========================================================================

test("Cold-start Owner reads non-existent settings and creates multi-shoe order with per-shoe photos", async () => {
  const ts = pastDate(3000);
  const oDb = ownerDb();
  const outDb = outsiderDb();

  // Outsider still cannot get non-existent settings
  await assertFails(
    outDb.collection("system_settings").doc("settings_default").get()
  );

  // Bootstrapped Owner can get non-existent docs before seeding
  const emptySettings = await assertSucceeds(
    oDb.collection("system_settings").doc("settings_default").get()
  );
  if (emptySettings.exists) {
    throw new Error("Expected empty database on cold start");
  }
  await assertSucceeds(
    oDb.collection("printer_receipt_settings").doc("default_printer_receipt").get()
  );
  await assertSucceeds(
    oDb.collection("owner_financial_targets").doc("target_default").get()
  );

  // Owner self-registers membership
  await assertSucceeds(
    oDb.collection("workshop_members").doc(OWNER_UID).set({
      workshopId: WORKSHOP_ID,
      uid: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner ReShoes",
      role: "OWNER",
      slotCode: "OWNER",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Real Firestore transaction: creates settings_default + order + 2 shoes + 2 assignments + 2 per-shoe photos + audit log
  await assertSucceeds(
    oDb.runTransaction(async (tx) => {
      const settingsRef = oDb.collection("system_settings").doc("settings_default");
      const snap = await tx.get(settingsRef);
      const nextSeq = snap.exists ? (snap.data().orderSequence || 0) + 1 : 1;

      tx.set(settingsRef, {
        workshopId: WORKSHOP_ID,
        shopName: "ReShoes Shoecare",
        maxActiveTasksPerTech: 3,
        orderSequence: nextSeq,
        biMonthlyCycleMonths: 2,
        nextArchiveSchedule: "Jan-Feb 2027",
        updatedByUid: OWNER_UID,
        createdAt: ts,
        updatedAt: ts,
      });

      tx.set(oDb.collection("orders").doc("ord_cold_01"), {
        workshopId: WORKSHOP_ID,
        orderNumber: "ORD-0001",
        customerName: "Budi Santoso",
        status: "OPEN",
        totalShoes: 2,
        archived: false,
        deadlineMillis: Date.now() + 86400000,
        posSubtotalRp: 120000,
        expressFeeRp: 0,
        deliveryFeeRp: 0,
        discountRp: 0,
        totalBillRp: 120000,
        downPaymentRp: 60000,
        amountPaidRp: 60000,
        paymentStatus: "DP",
        paymentMethod: "QRIS",
        orderSource: "POS_COUNTER",
        createdByUid: OWNER_UID,
        updatedByUid: OWNER_UID,
        createdAt: ts,
        updatedAt: ts,
      });

      ["sh_cold_01", "sh_cold_02"].forEach((shoeId, idx) => {
        tx.set(oDb.collection("shoes").doc(shoeId), {
          workshopId: WORKSHOP_ID,
          orderId: "ord_cold_01",
          orderNumber: "ORD-0001",
          shoeCode: `RS-0001-0${idx + 1}`,
          customerName: "Budi Santoso",
          brand: idx === 0 ? "Nike" : "Adidas",
          serviceCode: "DEEP_CLEAN",
          serviceName: "Deep Clean",
          templateId: "tpl_deep_clean",
          templateVersion: 1,
          qrPayload: `RESHOES|ORD-0001|RS-0001-0${idx + 1}|DEEP_CLEAN`,
          status: "WAITING",
          currentStageIndex: 0,
          totalStages: 1,
          archived: false,
          deadlineMillis: Date.now() + 86400000,
          posPriceRp: 60000,
          directMaterialCostRp: 8000,
          updatedByUid: OWNER_UID,
          createdAt: ts,
          updatedAt: ts,
        });

        tx.set(oDb.collection("work_assignments").doc(`asg_cold_0${idx + 1}`), {
          workshopId: WORKSHOP_ID,
          orderId: "ord_cold_01",
          orderNumber: "ORD-0001",
          shoeId,
          shoeCode: `RS-0001-0${idx + 1}`,
          serviceCode: "DEEP_CLEAN",
          serviceName: "Deep Clean",
          stageCode: "INSPECTION",
          stageName: "Inspection",
          stageOrder: 0,
          requiredSkill: "DEEP_CLEAN",
          estimatedMinutes: 10,
          wageSnapshotRp: 2000,
          requireQc: false,
          requirePhotoBefore: true,
          requirePhotoProcess: false,
          requirePhotoAfter: false,
          status: "WAITING",
          reworkCount: 0,
          photoCount: 0,
          archived: false,
          deadlineMillis: Date.now() + 86400000,
          updatedByUid: OWNER_UID,
          createdAt: ts,
          updatedAt: ts,
        });

        tx.set(oDb.collection("order_photos").doc(`oph_cold_0${idx + 1}`), {
          workshopId: WORKSHOP_ID,
          orderId: "ord_cold_01",
          shoeId,
          filePath: `/data/user/0/com.aistudio.reshoestech.krmvqz/files/order_photos/ord_cold_01_oph_cold_0${idx + 1}.jpg`,
          thumbnailBase64: "dGVzdF90aHVtYm5haWxfYmFzZTY0X2RhdGE=",
          mimeType: "image/jpeg",
          fileSizeBytes: 12345,
          docType: "INITIAL_CONDITION",
          isPrimary: true,
          caption: `Sepatu #${idx + 1} Kondisi Awal`,
          uploadedByUid: OWNER_UID,
          uploadedByName: "Owner ReShoes",
          createdAt: ts,
        });
      });

      tx.set(oDb.collection("audit_logs").doc("log_cold_01"), {
        workshopId: WORKSHOP_ID,
        actorUid: OWNER_UID,
        actorName: "Owner ReShoes",
        actorRole: "OWNER",
        action: "ORDER_CREATED",
        entityType: "orders",
        entityId: "ord_cold_01",
        details: "Order POS ORD-0001 untuk Budi Santoso (2 sepatu, 2 foto per sepatu)",
        createdAt: ts,
      });
    })
  );
});

