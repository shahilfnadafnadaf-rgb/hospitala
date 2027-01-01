package medcore;

import medcore.Models.ApiException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Standalone Java verification tests for MedCore HMS (no JUnit dependency needed).
 */
public class HospitalAppTest {

    private static int passed = 0;

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAILED: " + msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("FAILED: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void expectStatus(int expectedStatus, Runnable action, String msg) {
        try {
            action.run();
            throw new AssertionError("FAILED: Expected ApiException(" + expectedStatus + ") for " + msg);
        } catch (ApiException ex) {
            assertEquals(expectedStatus, ex.statusCode, msg + " status code");
        }
    }

    @SuppressWarnings("unchecked")
    private static void runTest(String name, Runnable test) {
        test.run();
        passed++;
        System.out.println("[PASS] " + name);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path tempData = Files.createTempFile("medcore_test_", ".json");
        Files.deleteIfExists(tempData);
        try {
            runTest("Dashboard seeding & summary", () -> {
                HospitalStore store = new HospitalStore(tempData, true);
                Map<String, Object> dash = store.getDashboard();
                Map<String, Object> summary = (Map<String, Object>) dash.get("summary");
                assertTrue(((Number) summary.get("total_patients")).intValue() >= 6, "patients seeded");
                assertTrue(((Number) summary.get("total_beds")).intValue() >= 11, "beds seeded");
                assertEquals(3L, ((Number) summary.get("today_appointments")).longValue(), "today appointments seeded");
            });

            runTest("JSON persistence reload", () -> {
                HospitalStore reloaded = new HospitalStore(tempData, false);
                assertTrue(reloaded.listPatients("", "All").size() >= 6, "patients persisted");
                assertTrue(reloaded.listAppointments("All", "", "", "All", "All").size() >= 5, "appointments persisted");
            });

            runTest("Patient CRUD & medical record", () -> {
                HospitalStore store = new HospitalStore(tempData, false);
                Map<String, Object> p = store.createPatient(Map.of(
                        "full_name", "Nadia Patel",
                        "dob", "1990-05-14",
                        "gender", "Female",
                        "blood_group", "B+",
                        "phone", "555-7788"
                ));
                int pid = ((Number) p.get("id")).intValue();
                assertTrue(String.valueOf(p.get("mrn")).startsWith("MRN-"), "MRN generated");

                Map<String, Object> rec = store.addMedicalRecord(pid, Map.of(
                        "diagnosis", "Seasonal Rhinitis",
                        "prescription", "Cetirizine 10mg daily",
                        "blood_pressure", "116/76"
                ));
                assertEquals("Seasonal Rhinitis", rec.get("diagnosis"), "record saved");

                Map<String, Object> detail = store.getPatientDetail(pid);
                assertEquals(1, ((List<?>) detail.get("medical_records")).size(), "1 record in EHR");

                Map<String, Object> upd = store.updatePatient(pid, Map.of("phone", "555-9999"));
                assertEquals("555-9999", upd.get("phone"), "phone updated");

                store.deletePatient(pid);
                expectStatus(404, () -> store.getPatientDetail(pid), "deleted patient returns 404");
            });

            runTest("Appointment slots, conflict check, reschedule & invoice", () -> {
                HospitalStore store = new HospitalStore(tempData, false);
                Map<String, Object> apt = store.createAppointment(Map.of(
                        "patient_id", 2,
                        "doctor_id", 1,
                        "appointment_date", "2027-02-10",
                        "appointment_time", "11:00",
                        "visit_type", "Follow-up",
                        "priority", "Urgent",
                        "reason", "ECG review"
                ));
                int aid = ((Number) apt.get("id")).intValue();
                assertEquals("T-01", apt.get("token_no"), "token generated");
                assertEquals("Urgent", apt.get("priority"), "priority set");

                // Double booking rejected with 409
                expectStatus(409, () -> store.createAppointment(Map.of(
                        "patient_id", 4,
                        "doctor_id", 1,
                        "appointment_date", "2027-02-10",
                        "appointment_time", "11:00"
                )), "double booking rejected");

                // Reschedule frees 11:00 and occupies 11:30
                Map<String, Object> upd = store.updateAppointment(aid, Map.of(
                        "appointment_time", "11:30",
                        "status", "Checked In"
                ));
                assertEquals("Checked In", upd.get("status"), "status updated");

                List<Map<String, Object>> slots = (List<Map<String, Object>>)
                        store.getAppointmentSlots(1, "2027-02-10", null).get("slots");
                boolean slot11Open = slots.stream().filter(s -> "11:00".equals(s.get("time")))
                        .findFirst().map(s -> (Boolean) s.get("available")).orElse(false);
                boolean slot1130Open = slots.stream().filter(s -> "11:30".equals(s.get("time")))
                        .findFirst().map(s -> (Boolean) s.get("available")).orElse(true);
                assertTrue(slot11Open, "11:00 freed after reschedule");
                assertTrue(!slot1130Open, "11:30 booked after reschedule");

                // One-click invoice generation and duplicate protection
                Map<String, Object> inv = store.createAppointmentInvoice(aid, Map.of());
                assertTrue(String.valueOf(inv.get("description")).contains(String.valueOf(apt.get("appointment_code"))),
                        "invoice references appointment code");
                expectStatus(409, () -> store.createAppointmentInvoice(aid, Map.of()), "duplicate invoice rejected");

                Map<String, Object> summary = store.getAppointmentSummary("2027-02-10");
                assertEquals(1, summary.get("total_active"), "summary active count");
                assertEquals(1, summary.get("checked_in"), "summary checked in count");
            });

            runTest("Bed admission/discharge & pharmacy/billing checks", () -> {
                HospitalStore store = new HospitalStore(tempData, false);
                Map<String, Object> p = store.createPatient(Map.of(
                        "full_name", "Test Admit",
                        "dob", "1980-01-01",
                        "gender", "Male",
                        "phone", "555-3333"
                ));
                int pid = ((Number) p.get("id")).intValue();
                List<Map<String, Object>> beds = store.listBeds();
                Map<String, Object> icuAvail = beds.stream()
                        .filter(b -> "Available".equals(b.get("status")) && "ICU".equals(b.get("bed_type")))
                        .findFirst().orElseThrow();
                Map<String, Object> otherAvail = beds.stream()
                        .filter(b -> "Available".equals(b.get("status")) && !b.get("id").equals(icuAvail.get("id")))
                        .findFirst().orElseThrow();

                int icuId = ((Number) icuAvail.get("id")).intValue();
                int otherId = ((Number) otherAvail.get("id")).intValue();

                Map<String, Object> admitted = store.admitToBed(icuId, Map.of("patient_id", pid));
                assertEquals("Occupied", admitted.get("status"), "bed occupied");
                assertEquals("Critical", admitted.get("patient_status"), "ICU sets Critical");
                expectStatus(409, () -> store.admitToBed(otherId, Map.of("patient_id", pid)), "double admit rejected");

                Map<String, Object> discharged = store.dischargeFromBed(icuId);
                assertEquals("Available", discharged.get("status"), "bed freed");

                Map<String, Object> med = store.createPharmacyItem(Map.of(
                        "name", "Azithromycin 250mg",
                        "category", "Antibiotic",
                        "stock_qty", 10,
                        "reorder_level", 5
                ));
                int mid = ((Number) med.get("id")).intValue();
                assertEquals(6, store.adjustPharmacyStock(mid, Map.of("delta", -4)).get("stock_qty"), "stock adjusted");
                expectStatus(409, () -> store.adjustPharmacyStock(mid, Map.of("delta", -10)), "over-dispense rejected");

                Map<String, Object> inv = store.createInvoice(Map.of(
                        "patient_id", 2,
                        "description", "Lab Work",
                        "amount", 200.0
                ));
                int iid = ((Number) inv.get("id")).intValue();
                assertEquals("Partial", store.payInvoice(iid, Map.of("amount", 50.0)).get("status"), "partial pay");
                assertEquals("Paid", store.payInvoice(iid, Map.of("amount", 150.0)).get("status"), "full pay");
            });

            System.out.println("\nAll " + passed + " Java tests passed!");
        } finally {
            Files.deleteIfExists(tempData);
        }
    }
}
