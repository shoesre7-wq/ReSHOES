const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_shoesre7";
const TECH_A_UID = "tech_budi_101";
const TECH_B_UID = "tech_andi_202";
const OUTSIDER_UID = "outsider_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(unauthDb.collection("work_assignments").get());
  await assertFails(unauthDb.collection("technician_earnings").get());
  await assertFails(unauthDb.collection("payrolls").get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
});

test("User profile: prevents role self-escalation and email spoofing without email_verified", async () => {
  const now = pastDate();

  // Regular user cannot self-assign OWNER
  const techDb = testEnv.authenticatedContext(TECH_A_UID, {
    email: "budi@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    techDb.collection("users").doc(TECH_A_UID).set({
      uid: TECH_A_UID,
      displayName: "Budi",
      email: "budi@example.com",
      role: "OWNER",
      activeWorkshopOwnerUid: TECH_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed owner email with email_verified=false must be rejected
  const spoofDb = testEnv.authenticatedContext(OUTSIDER_UID, {
    email: "shoesre7@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("users").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      displayName: "Spoofer",
      email: "shoesre7@gmail.com",
      role: "OWNER",
      activeWorkshopOwnerUid: OUTSIDER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user registering as TECHNICIAN succeeds, but cannot later escalate role
  await assertSucceeds(
    techDb.collection("users").doc(TECH_A_UID).set({
      uid: TECH_A_UID,
      displayName: "Budi Santoso",
      email: "budi@example.com",
      role: "TECHNICIAN",
      activeWorkshopOwnerUid: TECH_A_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    techDb.collection("users").doc(TECH_A_UID).update({
      role: "OWNER",
      updatedAt: pastDate(500),
    })
  );

  // Verified bootstrapped owner succeeds with role OWNER
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "shoesre7@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      uid: OWNER_UID,
      displayName: "Owner ReShoes",
      email: "shoesre7@gmail.com",
      role: "OWNER",
      activeWorkshopOwnerUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Work assignments: atomic claim, technician progress, wage immutability, and query alignment", async () => {
  const created = pastDate(10000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const techADb = testEnv.authenticatedContext(TECH_A_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const assignmentPayload = {
    ownerUid: OWNER_UID,
    memberUids: [OWNER_UID, TECH_A_UID],
    orderId: "ord_1",
    orderNumber: "RS-0001",
    shoeId: "shoe_1",
    shoeCode: "RS-0001-A",
    shoeSummary: "Nike Air Force 1 - Putih",
    serviceCode: "REGLUE",
    serviceName: "Reglue",
    stageCode: "BUFFING",
    stageName: "Buffing",
    stageOrder: 0,
    requiredSkill: "REGLUE",
    estimatedMinutes: 30,
    wageSnapshotRp: 10000,
    requireQc: true,
    requirePhotoBefore: true,
    requirePhotoProcess: false,
    requirePhotoAfter: true,
    status: "WAITING",
    reworkCount: 0,
    photoCount: 0,
    archived: false,
    deadlineMillis: Date.now() + 86400000,
    createdAt: created,
    updatedAt: created,
  };

  // Owner creates assignment
  await assertSucceeds(ownerDb.collection("work_assignments").doc("asg_1").set(assignmentPayload));

  // Ghost field rejected (Shadow Update Test)
  await assertFails(
    ownerDb.collection("work_assignments").doc("asg_ghost").set({
      ...assignmentPayload,
      ghostField: true,
    })
  );

  // Future timestamp rejected
  await assertFails(
    ownerDb.collection("work_assignments").doc("asg_future").set({
      ...assignmentPayload,
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Filtered Kotlin query succeeds for member; unfiltered fails for outsider
  await assertSucceeds(
    techADb.collection("work_assignments").where("memberUids", "array-contains", TECH_A_UID).get()
  );
  await assertFails(outsiderDb.collection("work_assignments").get());

  // Technician self-assigns WAITING -> CLAIMED
  await assertSucceeds(
    techADb.collection("work_assignments").doc("asg_1").update({
      status: "CLAIMED",
      technicianId: "tech_rec_1",
      technicianName: "Budi Santoso",
      assignedToUid: TECH_A_UID,
      updatedAt: pastDate(5000),
    })
  );

  // Technician CANNOT tamper with wageSnapshotRp
  await assertFails(
    techADb.collection("work_assignments").doc("asg_1").update({
      wageSnapshotRp: 999999,
      updatedAt: pastDate(4000),
    })
  );

  // Assigned technician starts & submits to QC
  await assertSucceeds(
    techADb.collection("work_assignments").doc("asg_1").update({
      status: "IN_PROGRESS",
      startedAtMillis: Date.now() - 3000,
      updatedAt: pastDate(3000),
    })
  );

  await assertSucceeds(
    techADb.collection("work_assignments").doc("asg_1").update({
      status: "PENDING_QC",
      workNotes: "Buffing selesai bersih",
      photoCount: 2,
      updatedAt: pastDate(2000),
    })
  );

  // Technician CANNOT self-approve directly to APPROVED
  await assertFails(
    techADb.collection("work_assignments").doc("asg_1").update({
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );
});

test("QC Inspection: enforces anti-self-approval and immutability", async () => {
  const now = pastDate();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  // Self-approval (inspectorId == technicianId) MUST FAIL
  await assertFails(
    ownerDb.collection("qc_inspections").doc("qc_self").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      assignmentId: "asg_1",
      shoeId: "shoe_1",
      shoeCode: "RS-0001-A",
      serviceName: "Reglue",
      stageName: "Buffing",
      technicianId: "tech_1",
      technicianName: "Budi",
      inspectorId: "tech_1",
      inspectorUid: OWNER_UID,
      inspectorName: "Budi",
      result: "APPROVED",
      notes: "Self approve attempt",
      createdAt: now,
    })
  );

  // Distinct inspectorId != technicianId SUCCEEDS
  await assertSucceeds(
    ownerDb.collection("qc_inspections").doc("qc_valid").set({
      ownerUid: OWNER_UID,
      memberUids: [OWNER_UID],
      assignmentId: "asg_1",
      shoeId: "shoe_1",
      shoeCode: "RS-0001-A",
      serviceName: "Reglue",
      stageName: "Buffing",
      technicianId: "tech_1",
      technicianName: "Budi",
      inspectorId: "inspector_owner",
      inspectorUid: OWNER_UID,
      inspectorName: "Owner QC",
      result: "APPROVED",
      notes: "Permukaan halus dan rata",
      createdAt: now,
    })
  );

  // QC inspection is immutable
  await assertFails(
    ownerDb.collection("qc_inspections").doc("qc_valid").update({ notes: "Tampered" })
  );
  await assertFails(ownerDb.collection("qc_inspections").doc("qc_valid").delete());
});

test("Earnings & Payroll: technician isolation and immutability against deletion", async () => {
  const now = pastDate();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const techADb = testEnv.authenticatedContext(TECH_A_UID).firestore();
  const techBDb = testEnv.authenticatedContext(TECH_B_UID).firestore();

  // Owner creates earning for Tech A
  await assertSucceeds(
    ownerDb.collection("technician_earnings").doc("earn_1").set({
      ownerUid: OWNER_UID,
      technicianId: "tech_a",
      technicianUid: TECH_A_UID,
      technicianName: "Budi",
      assignmentId: "asg_1",
      shoeId: "shoe_1",
      shoeCode: "RS-0001-A",
      serviceName: "Reglue",
      stageName: "Buffing",
      amountRp: 10000,
      periodMonth: "2026-11",
      paidStatus: "UNPAID",
      earnedAtMillis: Date.now() - 1000,
      createdAt: now,
    })
  );

  // Tech A can query own earnings; Tech B CANNOT read Tech A's earnings
  await assertSucceeds(
    techADb.collection("technician_earnings").where("technicianUid", "==", TECH_A_UID).get()
  );
  await assertFails(techBDb.collection("technician_earnings").doc("earn_1").get());
  await assertFails(
    techBDb.collection("technician_earnings").where("technicianUid", "==", TECH_A_UID).get()
  );

  // Earnings cannot be deleted even by owner; amountRp cannot be mutated
  await assertFails(ownerDb.collection("technician_earnings").doc("earn_1").delete());
  await assertFails(
    ownerDb.collection("technician_earnings").doc("earn_1").update({ amountRp: 50000 })
  );

  // Owner creates payroll; Tech A reads own payroll; Tech B blocked
  await assertSucceeds(
    ownerDb.collection("payrolls").doc("pay_2026_11_tech_a").set({
      ownerUid: OWNER_UID,
      technicianId: "tech_a",
      technicianUid: TECH_A_UID,
      technicianName: "Budi",
      periodMonth: "2026-11",
      stageCount: 1,
      grossEarningsRp: 10000,
      adjustmentTotalRp: 0,
      totalPaidRp: 0,
      outstandingRp: 10000,
      status: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    techADb.collection("payrolls").where("technicianUid", "==", TECH_A_UID).get()
  );
  await assertFails(techBDb.collection("payrolls").doc("pay_2026_11_tech_a").get());
  await assertFails(ownerDb.collection("payrolls").doc("pay_2026_11_tech_a").delete());
});

test("Service templates and archive batches restricted to workshop owner", async () => {
  const now = pastDate();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const techADb = testEnv.authenticatedContext(TECH_A_UID).firestore();

  const templatePayload = {
    ownerUid: OWNER_UID,
    memberUids: [OWNER_UID, TECH_A_UID],
    code: "REGLUE",
    name: "Reglue",
    description: "Perekatan ulang sol sepatu",
    version: 1,
    active: true,
    stages: [
      {
        stageCode: "BUFFING",
        name: "Buffing",
        description: "Menghilangkan lem lama",
        orderIndex: 0,
        tariffRp: 10000,
        estimatedMinutes: 30,
        requiredSkill: "REGLUE",
        requirePhotoBefore: true,
        requirePhotoProcess: false,
        requirePhotoAfter: true,
        requireQc: true,
        active: true,
      },
    ],
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    ownerDb.collection("service_templates").doc("tpl_reglue").set(templatePayload)
  );
  // Tech A can read service templates via memberUids query, cannot edit tariffs
  await assertSucceeds(
    techADb.collection("service_templates").where("memberUids", "array-contains", TECH_A_UID).get()
  );
  await assertFails(
    techADb.collection("service_templates").doc("tpl_reglue").update({
      name: "Hacked Reglue",
      updatedAt: pastDate(500),
    })
  );

  // Archive batch: owner only, never deletable
  await assertSucceeds(
    ownerDb.collection("archive_batches").doc("arc_2026_11_12").set({
      ownerUid: OWNER_UID,
      periodLabel: "Nov–Des 2026",
      startMonth: "2026-11",
      endMonth: "2026-12",
      orderCount: 2,
      shoeCount: 3,
      assignmentCount: 9,
      photoCount: 6,
      totalEarningsRp: 90000,
      totalPaidRp: 90000,
      payrollClear: true,
      qcClear: true,
      integrityHash: "sha256_abc12345",
      status: "GENERATED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(techADb.collection("archive_batches").doc("arc_2026_11_12").get());
  await assertFails(ownerDb.collection("archive_batches").doc("arc_2026_11_12").delete());
});
