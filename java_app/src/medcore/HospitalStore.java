package medcore;

import medcore.Models.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

/**
 * Thread-safe repository and business-logic layer with JSON file persistence.
 * Zero external dependencies — runs purely on JDK 21.
 */
public class HospitalStore {

    public static final List<String> CLINIC_SLOTS = List.of(
            "09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00", "12:30",
            "13:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30", "17:00"
    );

    public static final Set<String> APPOINTMENT_STATUSES = Set.of(
            "Scheduled", "Checked In", "In Consultation", "Completed", "Cancelled", "No Show"
    );

    private final Path dataFile;
    private final List<Department> departments = new ArrayList<>();
    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Patient> patients = new ArrayList<>();
    private final List<Appointment> appointments = new ArrayList<>();
    private final List<Bed> beds = new ArrayList<>();
    private final List<MedicalRecord> medicalRecords = new ArrayList<>();
    private final List<PharmacyItem> pharmacy = new ArrayList<>();
    private final List<Invoice> invoices = new ArrayList<>();

    private int nextDeptId = 1;
    private int nextDoctorId = 1;
    private int nextPatientId = 1;
    private int nextAptId = 1;
    private int nextBedId = 1;
    private int nextRecordId = 1;
    private int nextMedId = 1;
    private int nextInvoiceId = 1;

    public HospitalStore(Path dataFile, boolean seedIfEmpty) {
        this.dataFile = dataFile;
        if (dataFile != null && Files.exists(dataFile)) {
            loadFromDisk();
        }
        if (seedIfEmpty && patients.isEmpty()) {
            seedSampleData();
            saveToDisk();
        }
    }

    // ---------------- PERSISTENCE ----------------
    @SuppressWarnings("unchecked")
    private synchronized void loadFromDisk() {
        try {
            String raw = Files.readString(dataFile, StandardCharsets.UTF_8);
            Map<String, Object> root = JsonUtil.parseObject(raw);

            departments.clear();
            for (Object o : listOf(root, "departments")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Department d = new Department();
                d.id = JsonUtil.getInt(m, "id", nextDeptId++);
                d.name = JsonUtil.getString(m, "name", "");
                d.headDoctor = JsonUtil.getStringAllowEmpty(m, "head_doctor", "");
                d.floor = JsonUtil.getStringAllowEmpty(m, "floor", "");
                d.phoneExt = JsonUtil.getStringAllowEmpty(m, "phone_ext", "");
                d.description = JsonUtil.getStringAllowEmpty(m, "description", "");
                departments.add(d);
                nextDeptId = Math.max(nextDeptId, d.id + 1);
            }

            doctors.clear();
            for (Object o : listOf(root, "doctors")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Doctor d = new Doctor();
                d.id = JsonUtil.getInt(m, "id", nextDoctorId++);
                d.employeeId = JsonUtil.getString(m, "employee_id", "");
                d.fullName = JsonUtil.getString(m, "full_name", "");
                d.specialty = JsonUtil.getString(m, "specialty", "");
                d.department = JsonUtil.getString(m, "department", "");
                d.phone = JsonUtil.getStringAllowEmpty(m, "phone", "");
                d.email = JsonUtil.getStringAllowEmpty(m, "email", "");
                d.scheduleDays = JsonUtil.getString(m, "schedule_days", "Mon - Fri");
                d.consultationFee = JsonUtil.getDouble(m, "consultation_fee", 150.0);
                d.availability = JsonUtil.getString(m, "availability", "Available");
                doctors.add(d);
                nextDoctorId = Math.max(nextDoctorId, d.id + 1);
            }

            patients.clear();
            for (Object o : listOf(root, "patients")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Patient p = new Patient();
                p.id = JsonUtil.getInt(m, "id", nextPatientId++);
                p.mrn = JsonUtil.getString(m, "mrn", "");
                p.fullName = JsonUtil.getString(m, "full_name", "");
                p.dob = JsonUtil.getStringAllowEmpty(m, "dob", "");
                p.gender = JsonUtil.getString(m, "gender", "Female");
                p.bloodGroup = JsonUtil.getString(m, "blood_group", "O+");
                p.phone = JsonUtil.getStringAllowEmpty(m, "phone", "");
                p.email = JsonUtil.getStringAllowEmpty(m, "email", "");
                p.address = JsonUtil.getStringAllowEmpty(m, "address", "");
                p.emergencyContact = JsonUtil.getStringAllowEmpty(m, "emergency_contact", "");
                p.status = JsonUtil.getString(m, "status", "Outpatient");
                patients.add(p);
                nextPatientId = Math.max(nextPatientId, p.id + 1);
            }

            appointments.clear();
            for (Object o : listOf(root, "appointments")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Appointment a = new Appointment();
                a.id = JsonUtil.getInt(m, "id", nextAptId++);
                a.appointmentCode = JsonUtil.getString(m, "appointment_code", "");
                a.patientId = JsonUtil.getInt(m, "patient_id", 0);
                a.doctorId = JsonUtil.getInt(m, "doctor_id", 0);
                a.department = JsonUtil.getStringAllowEmpty(m, "department", "");
                a.appointmentDate = JsonUtil.getString(m, "appointment_date", LocalDate.now().toString());
                a.appointmentTime = JsonUtil.getString(m, "appointment_time", "10:00");
                a.visitType = JsonUtil.getString(m, "visit_type", "Consultation");
                a.priority = JsonUtil.getString(m, "priority", "Normal");
                a.tokenNo = JsonUtil.getStringAllowEmpty(m, "token_no", "T-01");
                a.reason = JsonUtil.getStringAllowEmpty(m, "reason", "");
                a.status = JsonUtil.getString(m, "status", "Scheduled");
                a.notes = JsonUtil.getStringAllowEmpty(m, "notes", "");
                appointments.add(a);
                nextAptId = Math.max(nextAptId, a.id + 1);
            }

            beds.clear();
            for (Object o : listOf(root, "beds")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Bed b = new Bed();
                b.id = JsonUtil.getInt(m, "id", nextBedId++);
                b.wardName = JsonUtil.getString(m, "ward_name", "");
                b.bedNumber = JsonUtil.getString(m, "bed_number", "");
                b.bedType = JsonUtil.getString(m, "bed_type", "General");
                b.status = JsonUtil.getString(m, "status", "Available");
                b.patientId = JsonUtil.getNullableInt(m, "patient_id");
                b.admittedAt = m.get("admitted_at") == null ? null : String.valueOf(m.get("admitted_at"));
                b.notes = JsonUtil.getStringAllowEmpty(m, "notes", "");
                beds.add(b);
                nextBedId = Math.max(nextBedId, b.id + 1);
            }

            medicalRecords.clear();
            for (Object o : listOf(root, "medical_records")) {
                Map<String, Object> m = (Map<String, Object>) o;
                MedicalRecord r = new MedicalRecord();
                r.id = JsonUtil.getInt(m, "id", nextRecordId++);
                r.patientId = JsonUtil.getInt(m, "patient_id", 0);
                r.doctorId = JsonUtil.getNullableInt(m, "doctor_id");
                r.visitDate = JsonUtil.getString(m, "visit_date", LocalDate.now().toString());
                r.diagnosis = JsonUtil.getString(m, "diagnosis", "");
                r.prescription = JsonUtil.getStringAllowEmpty(m, "prescription", "");
                r.bloodPressure = JsonUtil.getStringAllowEmpty(m, "blood_pressure", "");
                r.heartRate = JsonUtil.getStringAllowEmpty(m, "heart_rate", "");
                r.temperature = JsonUtil.getStringAllowEmpty(m, "temperature", "");
                r.notes = JsonUtil.getStringAllowEmpty(m, "notes", "");
                medicalRecords.add(r);
                nextRecordId = Math.max(nextRecordId, r.id + 1);
            }

            pharmacy.clear();
            for (Object o : listOf(root, "pharmacy")) {
                Map<String, Object> m = (Map<String, Object>) o;
                PharmacyItem item = new PharmacyItem();
                item.id = JsonUtil.getInt(m, "id", nextMedId++);
                item.itemCode = JsonUtil.getString(m, "item_code", "");
                item.name = JsonUtil.getString(m, "name", "");
                item.category = JsonUtil.getString(m, "category", "");
                item.stockQty = JsonUtil.getInt(m, "stock_qty", 0);
                item.unit = JsonUtil.getString(m, "unit", "tablets");
                item.reorderLevel = JsonUtil.getInt(m, "reorder_level", 20);
                item.unitPrice = JsonUtil.getDouble(m, "unit_price", 0.0);
                item.expiryDate = JsonUtil.getStringAllowEmpty(m, "expiry_date", "");
                pharmacy.add(item);
                nextMedId = Math.max(nextMedId, item.id + 1);
            }

            invoices.clear();
            for (Object o : listOf(root, "invoices")) {
                Map<String, Object> m = (Map<String, Object>) o;
                Invoice inv = new Invoice();
                inv.id = JsonUtil.getInt(m, "id", nextInvoiceId++);
                inv.invoiceNo = JsonUtil.getString(m, "invoice_no", "");
                inv.patientId = JsonUtil.getInt(m, "patient_id", 0);
                inv.description = JsonUtil.getString(m, "description", "");
                inv.amount = JsonUtil.getDouble(m, "amount", 0.0);
                inv.paidAmount = JsonUtil.getDouble(m, "paid_amount", 0.0);
                inv.status = JsonUtil.getString(m, "status", "Pending");
                inv.issuedDate = JsonUtil.getString(m, "issued_date", LocalDate.now().toString());
                inv.paymentMethod = JsonUtil.getStringAllowEmpty(m, "payment_method", "");
                invoices.add(inv);
                nextInvoiceId = Math.max(nextInvoiceId, inv.id + 1);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load hospital data file: " + dataFile, e);
        }
    }

    private synchronized void saveToDisk() {
        if (dataFile == null) return;
        try {
            if (dataFile.getParent() != null) {
                Files.createDirectories(dataFile.getParent());
            }
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("departments", departments.stream().map(Department::toMap).toList());
            root.put("doctors", doctors.stream().map(Doctor::toMap).toList());
            root.put("patients", patients.stream().map(Patient::toMap).toList());
            root.put("appointments", appointments.stream().map(Appointment::toMap).toList());
            root.put("beds", beds.stream().map(Bed::toMap).toList());
            root.put("medical_records", medicalRecords.stream().map(MedicalRecord::toMap).toList());
            root.put("pharmacy", pharmacy.stream().map(PharmacyItem::toMap).toList());
            root.put("invoices", invoices.stream().map(Invoice::toMap).toList());
            Files.writeString(dataFile, JsonUtil.stringify(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save hospital data file: " + dataFile, e);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Object> listOf(Map<String, Object> root, String key) {
        Object val = root.get(key);
        if (val instanceof List<?> list) {
            return (List<Object>) list;
        }
        return List.of();
    }

    // ---------------- SEED DATA ----------------
    private void seedSampleData() {
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();
        String yesterday = LocalDate.now().minusDays(1).toString();

        addSeedDept("Cardiology", "Dr. Elena Vance", "2nd Floor - Wing A", "2101", "Cardiac diagnostics and heart care.");
        addSeedDept("Neurology", "Dr. Marcus Chen", "3rd Floor - Wing B", "3104", "Stroke unit and neurological disorders.");
        addSeedDept("Orthopedics", "Dr. Priya Nair", "1st Floor - Wing C", "1108", "Trauma surgery and rehabilitation.");
        addSeedDept("Pediatrics", "Dr. David Morales", "2nd Floor - Wing B", "2205", "Pediatric outpatient and immunizations.");
        addSeedDept("Emergency", "Dr. Sarah Jenkins", "Ground Floor", "1001", "24/7 acute trauma and triage.");

        addSeedDoc("DOC-101", "Dr. Elena Vance", "Interventional Cardiologist", "Cardiology", "555-0101", "e.vance@medcore.org", "Mon - Fri", 180.0, "Available");
        addSeedDoc("DOC-102", "Dr. Marcus Chen", "Neurologist", "Neurology", "555-0102", "m.chen@medcore.org", "Mon - Thu", 165.0, "Available");
        addSeedDoc("DOC-103", "Dr. Priya Nair", "Orthopedic Surgeon", "Orthopedics", "555-0103", "p.nair@medcore.org", "Tue - Sat", 175.0, "In Surgery");
        addSeedDoc("DOC-104", "Dr. David Morales", "Pediatrician", "Pediatrics", "555-0104", "d.morales@medcore.org", "Mon - Fri", 120.0, "Available");
        addSeedDoc("DOC-105", "Dr. Sarah Jenkins", "Emergency Medicine", "Emergency", "555-0105", "s.jenkins@medcore.org", "Shift Rotation", 150.0, "Available");

        addSeedPatient("MRN-1001", "Aarav Sharma", "1985-04-12", "Male", "O+", "555-2001", "aarav.sharma@email.com", "42 Maple Ave", "Meera Sharma (555-9001)", "Admitted");
        addSeedPatient("MRN-1002", "Claire Bennett", "1992-09-23", "Female", "A+", "555-2002", "claire.b@email.com", "118 Oak Street", "Tom Bennett (555-9002)", "Outpatient");
        addSeedPatient("MRN-1003", "Robert Miller", "1958-11-04", "Male", "B-", "555-2003", "r.miller@email.com", "77 Pine Blvd", "Linda Miller (555-9003)", "Critical");
        addSeedPatient("MRN-1004", "Sofia Rodriguez", "2016-06-15", "Female", "AB+", "555-2004", "sofia.parent@email.com", "19 Cedar Ct", "Carlos Rodriguez (555-9004)", "Outpatient");
        addSeedPatient("MRN-1005", "Liam O'Connor", "1974-02-28", "Male", "O-", "555-2005", "liam.oc@email.com", "505 Birch Rd", "Nora O'Connor (555-9005)", "Admitted");
        addSeedPatient("MRN-1006", "Hannah Kim", "1999-12-09", "Female", "A-", "555-2006", "hannah.kim@email.com", "88 Elm Way", "Grace Kim (555-9006)", "Discharged");

        addSeedApt("APT-3001", 2, 1, "Cardiology", today, "09:30", "Follow-up", "Normal", "T-01", "Routine ECG & blood pressure follow-up", "Checked In", "Patient fasting since 8 PM");
        addSeedApt("APT-3002", 4, 4, "Pediatrics", today, "10:30", "Consultation", "Normal", "T-02", "Annual immunization and growth check", "Scheduled", "");
        addSeedApt("APT-3003", 1, 2, "Neurology", today, "14:00", "Follow-up", "Urgent", "T-03", "Post-admission migraine assessment", "Scheduled", "");
        addSeedApt("APT-3004", 6, 3, "Orthopedics", yesterday, "11:00", "Follow-up", "Normal", "T-01", "Knee brace removal review", "Completed", "Cleared for light physiotherapy");
        addSeedApt("APT-3005", 2, 4, "Pediatrics", tomorrow, "16:00", "Consultation", "Normal", "T-01", "Family consultation", "Scheduled", "");

        addSeedBed("ICU Wing", "ICU-01", "ICU", "Occupied", 3, yesterday, "Continuous cardiac telemetry");
        addSeedBed("ICU Wing", "ICU-02", "ICU", "Available", null, null, "Ventilator ready");
        addSeedBed("ICU Wing", "ICU-03", "ICU", "Available", null, null, "");
        addSeedBed("General Ward A", "GEN-101", "General", "Occupied", 1, yesterday, "Post-op observation");
        addSeedBed("General Ward A", "GEN-102", "General", "Available", null, null, "");
        addSeedBed("General Ward A", "GEN-103", "General", "Available", null, null, "");
        addSeedBed("General Ward A", "GEN-104", "General", "Maintenance", null, null, "Sanitization scheduled");
        addSeedBed("Private Suite", "PVT-201", "Private", "Occupied", 5, today, "Orthopedic recovery");
        addSeedBed("Private Suite", "PVT-202", "Private", "Available", null, null, "");
        addSeedBed("Emergency Bay", "ER-01", "Emergency", "Available", null, null, "Trauma bay 1");
        addSeedBed("Emergency Bay", "ER-02", "Emergency", "Available", null, null, "Trauma bay 2");

        addSeedRecord(3, 1, yesterday, "Acute Atrial Fibrillation", "Amiodarone 200mg PO BID, Apixaban 5mg PO BID", "148/92", "112 bpm", "98.6 F", "Admitted to ICU-01 for continuous rhythm monitoring.");
        addSeedRecord(1, 2, yesterday, "Vestibular Migraine", "Sumatriptan 50mg PRN, Propranolol 40mg daily", "126/80", "76 bpm", "98.4 F", "MRI scheduled; responds well to IV hydration.");
        addSeedRecord(6, 3, yesterday, "Right Meniscal Sprain - Resolved", "Ibuprofen 400mg PRN for 5 days", "118/74", "70 bpm", "98.2 F", "Full range of motion restored. Discharged.");

        addSeedMed("MED-501", "Amoxicillin 500mg", "Antibiotic", 240, "capsules", 50, 0.45, "2027-08-15");
        addSeedMed("MED-502", "Paracetamol 650mg", "Analgesic", 520, "tablets", 100, 0.15, "2028-01-30");
        addSeedMed("MED-503", "Epinephrine 1mg/mL", "Emergency", 14, "vials", 20, 12.50, "2027-05-10");
        addSeedMed("MED-504", "Insulin Glargine 100U/mL", "Endocrine", 18, "pens", 25, 34.00, "2027-04-22");
        addSeedMed("MED-505", "Atorvastatin 20mg", "Cardiology", 180, "tablets", 40, 0.60, "2027-11-18");
        addSeedMed("MED-506", "Normal Saline 0.9% 500mL", "IV Fluid", 65, "bags", 30, 3.25, "2028-03-01");

        addSeedInvoice("INV-8001", 3, "ICU Admission & Cardiac Telemetry Panel", 2450.00, 1000.00, "Partial", yesterday, "Card");
        addSeedInvoice("INV-8002", 1, "Neurology Consult + IV Hydration", 420.00, 0.00, "Pending", yesterday, "");
        addSeedInvoice("INV-8003", 6, "Orthopedic Follow-up & Physiotherapy Clearance", 215.00, 215.00, "Paid", yesterday, "Insurance");
        addSeedInvoice("INV-8004", 5, "Private Suite Deposit & Orthopedic Workup", 1200.00, 1200.00, "Paid", today, "Card");
    }

    private void addSeedDept(String name, String head, String floor, String ext, String desc) {
        Department d = new Department();
        d.id = nextDeptId++;
        d.name = name;
        d.headDoctor = head;
        d.floor = floor;
        d.phoneExt = ext;
        d.description = desc;
        departments.add(d);
    }

    private void addSeedDoc(String empId, String name, String spec, String dept, String phone, String email, String days, double fee, String avail) {
        Doctor d = new Doctor();
        d.id = nextDoctorId++;
        d.employeeId = empId;
        d.fullName = name;
        d.specialty = spec;
        d.department = dept;
        d.phone = phone;
        d.email = email;
        d.scheduleDays = days;
        d.consultationFee = fee;
        d.availability = avail;
        doctors.add(d);
    }

    private void addSeedPatient(String mrn, String name, String dob, String gender, String blood, String phone, String email, String addr, String ec, String status) {
        Patient p = new Patient();
        p.id = nextPatientId++;
        p.mrn = mrn;
        p.fullName = name;
        p.dob = dob;
        p.gender = gender;
        p.bloodGroup = blood;
        p.phone = phone;
        p.email = email;
        p.address = addr;
        p.emergencyContact = ec;
        p.status = status;
        patients.add(p);
    }

    private void addSeedApt(String code, int pid, int did, String dept, String date, String time, String visitType, String priority, String token, String reason, String status, String notes) {
        Appointment a = new Appointment();
        a.id = nextAptId++;
        a.appointmentCode = code;
        a.patientId = pid;
        a.doctorId = did;
        a.department = dept;
        a.appointmentDate = date;
        a.appointmentTime = time;
        a.visitType = visitType;
        a.priority = priority;
        a.tokenNo = token;
        a.reason = reason;
        a.status = status;
        a.notes = notes;
        appointments.add(a);
    }

    private void addSeedBed(String ward, String number, String type, String status, Integer pid, String admittedAt, String notes) {
        Bed b = new Bed();
        b.id = nextBedId++;
        b.wardName = ward;
        b.bedNumber = number;
        b.bedType = type;
        b.status = status;
        b.patientId = pid;
        b.admittedAt = admittedAt;
        b.notes = notes;
        beds.add(b);
    }

    private void addSeedRecord(int pid, Integer did, String date, String diag, String rx, String bp, String hr, String temp, String notes) {
        MedicalRecord r = new MedicalRecord();
        r.id = nextRecordId++;
        r.patientId = pid;
        r.doctorId = did;
        r.visitDate = date;
        r.diagnosis = diag;
        r.prescription = rx;
        r.bloodPressure = bp;
        r.heartRate = hr;
        r.temperature = temp;
        r.notes = notes;
        medicalRecords.add(r);
    }

    private void addSeedMed(String code, String name, String cat, int qty, String unit, int reorder, double price, String exp) {
        PharmacyItem m = new PharmacyItem();
        m.id = nextMedId++;
        m.itemCode = code;
        m.name = name;
        m.category = cat;
        m.stockQty = qty;
        m.unit = unit;
        m.reorderLevel = reorder;
        m.unitPrice = price;
        m.expiryDate = exp;
        pharmacy.add(m);
    }

    private void addSeedInvoice(String no, int pid, String desc, double amount, double paid, String status, String issued, String method) {
        Invoice inv = new Invoice();
        inv.id = nextInvoiceId++;
        inv.invoiceNo = no;
        inv.patientId = pid;
        inv.description = desc;
        inv.amount = amount;
        inv.paidAmount = paid;
        inv.status = status;
        inv.issuedDate = issued;
        inv.paymentMethod = method;
        invoices.add(inv);
    }

    // ---------------- HELPERS ----------------
    private void requireFields(Map<String, Object> data, String... fields) {
        List<String> missing = new ArrayList<>();
        for (String f : fields) {
            if (JsonUtil.getString(data, f, "").isEmpty()) {
                missing.add(f);
            }
        }
        if (!missing.isEmpty()) {
            throw new ApiException(400, "Missing required fields: " + String.join(", ", missing));
        }
    }

    private boolean matches(String text, String q) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(q);
    }

    private String nextCode(List<String> existing, String prefix, int start) {
        int maxNum = start - 1;
        for (String val : existing) {
            if (val != null && val.startsWith(prefix)) {
                String suffix = val.substring(prefix.length());
                if (suffix.matches("\\d+")) {
                    maxNum = Math.max(maxNum, Integer.parseInt(suffix));
                }
            }
        }
        return prefix + (maxNum + 1);
    }

    private String nextTokenNo(String appointmentDate) {
        int maxNum = 0;
        for (Appointment a : appointments) {
            if (appointmentDate.equals(a.appointmentDate) && a.tokenNo != null && a.tokenNo.startsWith("T-")) {
                String suffix = a.tokenNo.substring(2);
                if (suffix.matches("\\d+")) {
                    maxNum = Math.max(maxNum, Integer.parseInt(suffix));
                }
            }
        }
        return String.format("T-%02d", maxNum + 1);
    }

    private Patient findPatient(int id) {
        return patients.stream().filter(p -> p.id == id).findFirst().orElse(null);
    }

    private Doctor findDoctor(int id) {
        return doctors.stream().filter(d -> d.id == id).findFirst().orElse(null);
    }

    private Appointment findAppointment(int id) {
        return appointments.stream().filter(a -> a.id == id).findFirst().orElse(null);
    }

    private Appointment findConflict(int doctorId, String date, String time, Integer excludeId) {
        for (Appointment a : appointments) {
            if (excludeId != null && a.id == excludeId) continue;
            if (a.doctorId == doctorId
                    && date.equals(a.appointmentDate)
                    && time.equals(a.appointmentTime)
                    && !"Cancelled".equals(a.status)
                    && !"No Show".equals(a.status)) {
                return a;
            }
        }
        return null;
    }

    private boolean hasInvoiceForCode(String aptCode) {
        return invoices.stream().anyMatch(inv -> inv.description != null && inv.description.contains(aptCode));
    }

    private Map<String, Object> enrichAppointment(Appointment a) {
        Map<String, Object> m = a.toMap();
        Patient p = findPatient(a.patientId);
        Doctor d = findDoctor(a.doctorId);
        m.put("patient_name", p != null ? p.fullName : "Unknown");
        m.put("mrn", p != null ? p.mrn : "");
        m.put("patient_phone", p != null ? p.phone : "");
        m.put("doctor_name", d != null ? d.fullName : "Unknown");
        m.put("specialty", d != null ? d.specialty : "");
        m.put("consultation_fee", d != null ? JsonUtil.round2(d.consultationFee) : 0.0);
        m.put("has_invoice", hasInvoiceForCode(a.appointmentCode));
        return m;
    }

    private Map<String, Object> enrichBed(Bed b) {
        Map<String, Object> m = b.toMap();
        Patient p = b.patientId != null ? findPatient(b.patientId) : null;
        m.put("patient_name", p != null ? p.fullName : null);
        m.put("mrn", p != null ? p.mrn : null);
        m.put("patient_status", p != null ? p.status : null);
        return m;
    }

    private Map<String, Object> enrichInvoice(Invoice inv) {
        Map<String, Object> m = inv.toMap();
        Patient p = findPatient(inv.patientId);
        m.put("patient_name", p != null ? p.fullName : "Unknown");
        m.put("mrn", p != null ? p.mrn : "");
        return m;
    }

    private Map<String, Object> enrichRecord(MedicalRecord r) {
        Map<String, Object> m = r.toMap();
        Doctor d = r.doctorId != null ? findDoctor(r.doctorId) : null;
        m.put("doctor_name", d != null ? d.fullName : null);
        return m;
    }

    // ---------------- DASHBOARD ----------------
    public synchronized Map<String, Object> getDashboard() {
        String today = LocalDate.now().toString();
        long admittedPatients = patients.stream().filter(p -> "Admitted".equals(p.status) || "Critical".equals(p.status)).count();
        long availableDoctors = doctors.stream().filter(d -> "Available".equals(d.availability)).count();
        long todayApts = appointments.stream()
                .filter(a -> today.equals(a.appointmentDate) && !"Cancelled".equals(a.status) && !"No Show".equals(a.status))
                .count();
        long activeQueue = appointments.stream()
                .filter(a -> today.equals(a.appointmentDate)
                        && Set.of("Scheduled", "Checked In", "In Consultation").contains(a.status))
                .count();
        long checkedIn = appointments.stream()
                .filter(a -> today.equals(a.appointmentDate) && "Checked In".equals(a.status))
                .count();
        long occupiedBeds = beds.stream().filter(b -> "Occupied".equals(b.status)).count();
        long availableBeds = beds.stream().filter(b -> "Available".equals(b.status)).count();

        Map<String, List<Bed>> byWard = new TreeMap<>();
        for (Bed b : beds) {
            byWard.computeIfAbsent(b.wardName, k -> new ArrayList<>()).add(b);
        }
        List<Map<String, Object>> wardStats = new ArrayList<>();
        for (var e : byWard.entrySet()) {
            Map<String, Object> ws = new LinkedHashMap<>();
            ws.put("ward_name", e.getKey());
            ws.put("total", e.getValue().size());
            ws.put("occupied", e.getValue().stream().filter(b -> "Occupied".equals(b.status)).count());
            ws.put("available", e.getValue().stream().filter(b -> "Available".equals(b.status)).count());
            wardStats.add(ws);
        }

        double totalBilled = invoices.stream().mapToDouble(i -> i.amount).sum();
        double totalCollected = invoices.stream().mapToDouble(i -> i.paidAmount).sum();
        double pendingBalance = totalBilled - totalCollected;

        List<Map<String, Object>> lowStock = pharmacy.stream()
                .filter(m -> m.stockQty <= m.reorderLevel)
                .sorted(Comparator.comparingInt(m -> m.stockQty))
                .map(PharmacyItem::toMap)
                .toList();

        List<Map<String, Object>> upcoming = appointments.stream()
                .filter(a -> Set.of("Scheduled", "Checked In", "In Consultation").contains(a.status))
                .sorted(Comparator.comparing((Appointment a) -> a.appointmentDate)
                        .thenComparing(a -> a.appointmentTime))
                .limit(6)
                .map(this::enrichAppointment)
                .toList();

        List<Map<String, Object>> recentAdmissions = beds.stream()
                .filter(b -> "Occupied".equals(b.status) && b.patientId != null)
                .sorted(Comparator.comparing((Bed b) -> b.admittedAt == null ? "" : b.admittedAt).reversed())
                .limit(5)
                .map(this::enrichBed)
                .toList();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total_patients", patients.size());
        summary.put("admitted_patients", admittedPatients);
        summary.put("total_doctors", doctors.size());
        summary.put("available_doctors", availableDoctors);
        summary.put("today_appointments", todayApts);
        summary.put("active_queue_count", activeQueue);
        summary.put("checked_in_count", checkedIn);
        summary.put("total_beds", beds.size());
        summary.put("occupied_beds", occupiedBeds);
        summary.put("available_beds", availableBeds);
        summary.put("total_billed", JsonUtil.round2(totalBilled));
        summary.put("total_collected", JsonUtil.round2(totalCollected));
        summary.put("pending_balance", JsonUtil.round2(pendingBalance));
        summary.put("low_stock_count", lowStock.size());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("summary", summary);
        res.put("ward_stats", wardStats);
        res.put("low_stock_items", lowStock);
        res.put("upcoming_appointments", upcoming);
        res.put("recent_admissions", recentAdmissions);
        return res;
    }

    // ---------------- DEPARTMENTS ----------------
    public synchronized List<Map<String, Object>> listDepartments() {
        return departments.stream()
                .sorted(Comparator.comparing(d -> d.name))
                .map(Department::toMap)
                .toList();
    }

    // ---------------- PATIENTS ----------------
    public synchronized List<Map<String, Object>> listPatients(String q, String status) {
        String ql = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return patients.stream()
                .filter(p -> {
                    if (status != null && !status.isEmpty() && !"All".equals(status) && !status.equals(p.status)) {
                        return false;
                    }
                    if (!ql.isEmpty()) {
                        return matches(p.fullName, ql) || matches(p.mrn, ql) || matches(p.phone, ql) || matches(p.email, ql);
                    }
                    return true;
                })
                .sorted(Comparator.comparingInt((Patient p) -> p.id).reversed())
                .map(Patient::toMap)
                .toList();
    }

    public synchronized Map<String, Object> createPatient(Map<String, Object> data) {
        requireFields(data, "full_name", "dob", "gender", "phone");
        String mrn = JsonUtil.getString(data, "mrn", "");
        if (mrn.isEmpty()) {
            mrn = nextCode(patients.stream().map(p -> p.mrn).toList(), "MRN-", 1001);
        }
        String finalMrn = mrn;
        if (patients.stream().anyMatch(p -> finalMrn.equals(p.mrn))) {
            throw new ApiException(409, "MRN already exists: " + mrn);
        }
        Patient p = new Patient();
        p.id = nextPatientId++;
        p.mrn = mrn;
        p.fullName = JsonUtil.getString(data, "full_name", "");
        p.dob = JsonUtil.getString(data, "dob", "");
        p.gender = JsonUtil.getString(data, "gender", "Female");
        p.bloodGroup = JsonUtil.getString(data, "blood_group", "O+");
        p.phone = JsonUtil.getString(data, "phone", "");
        p.email = JsonUtil.getStringAllowEmpty(data, "email", "");
        p.address = JsonUtil.getStringAllowEmpty(data, "address", "");
        p.emergencyContact = JsonUtil.getStringAllowEmpty(data, "emergency_contact", "");
        p.status = JsonUtil.getString(data, "status", "Outpatient");
        patients.add(p);
        saveToDisk();
        return p.toMap();
    }

    public synchronized Map<String, Object> getPatientDetail(int id) {
        Patient p = findPatient(id);
        if (p == null) throw new ApiException(404, "Patient not found");
        Map<String, Object> m = p.toMap();
        m.put("medical_records", medicalRecords.stream()
                .filter(r -> r.patientId == id)
                .sorted(Comparator.comparing((MedicalRecord r) -> r.visitDate).reversed()
                        .thenComparing(Comparator.comparingInt((MedicalRecord r) -> r.id).reversed()))
                .map(this::enrichRecord)
                .toList());
        m.put("appointments", appointments.stream()
                .filter(a -> a.patientId == id)
                .sorted(Comparator.comparing((Appointment a) -> a.appointmentDate).reversed()
                        .thenComparing(Comparator.comparing((Appointment a) -> a.appointmentTime).reversed()))
                .map(this::enrichAppointment)
                .toList());
        m.put("invoices", invoices.stream()
                .filter(i -> i.patientId == id)
                .sorted(Comparator.comparingInt((Invoice i) -> i.id).reversed())
                .map(Invoice::toMap)
                .toList());
        Bed currentBed = beds.stream()
                .filter(b -> "Occupied".equals(b.status) && Objects.equals(b.patientId, id))
                .findFirst().orElse(null);
        m.put("current_bed", currentBed != null ? currentBed.toMap() : null);
        return m;
    }

    public synchronized Map<String, Object> updatePatient(int id, Map<String, Object> data) {
        Patient p = findPatient(id);
        if (p == null) throw new ApiException(404, "Patient not found");
        p.fullName = JsonUtil.getString(data, "full_name", p.fullName);
        p.dob = JsonUtil.getString(data, "dob", p.dob);
        p.gender = JsonUtil.getString(data, "gender", p.gender);
        p.bloodGroup = JsonUtil.getString(data, "blood_group", p.bloodGroup);
        p.phone = JsonUtil.getString(data, "phone", p.phone);
        p.email = JsonUtil.getStringAllowEmpty(data, "email", p.email);
        p.address = JsonUtil.getStringAllowEmpty(data, "address", p.address);
        p.emergencyContact = JsonUtil.getStringAllowEmpty(data, "emergency_contact", p.emergencyContact);
        p.status = JsonUtil.getString(data, "status", p.status);
        saveToDisk();
        return p.toMap();
    }

    public synchronized Map<String, Object> deletePatient(int id) {
        Patient p = findPatient(id);
        if (p == null) throw new ApiException(404, "Patient not found");
        for (Bed b : beds) {
            if (Objects.equals(b.patientId, id)) {
                b.status = "Available";
                b.patientId = null;
                b.admittedAt = null;
            }
        }
        appointments.removeIf(a -> a.patientId == id);
        medicalRecords.removeIf(r -> r.patientId == id);
        invoices.removeIf(i -> i.patientId == id);
        patients.remove(p);
        saveToDisk();
        return Map.of("deleted", true, "id", id);
    }

    public synchronized Map<String, Object> addMedicalRecord(int patientId, Map<String, Object> data) {
        requireFields(data, "diagnosis");
        if (findPatient(patientId) == null) throw new ApiException(404, "Patient not found");
        MedicalRecord r = new MedicalRecord();
        r.id = nextRecordId++;
        r.patientId = patientId;
        r.doctorId = JsonUtil.getNullableInt(data, "doctor_id");
        r.visitDate = JsonUtil.getString(data, "visit_date", LocalDate.now().toString());
        r.diagnosis = JsonUtil.getString(data, "diagnosis", "");
        r.prescription = JsonUtil.getStringAllowEmpty(data, "prescription", "");
        r.bloodPressure = JsonUtil.getStringAllowEmpty(data, "blood_pressure", "");
        r.heartRate = JsonUtil.getStringAllowEmpty(data, "heart_rate", "");
        r.temperature = JsonUtil.getStringAllowEmpty(data, "temperature", "");
        r.notes = JsonUtil.getStringAllowEmpty(data, "notes", "");
        medicalRecords.add(r);
        saveToDisk();
        return enrichRecord(r);
    }

    // ---------------- DOCTORS ----------------
    public synchronized List<Map<String, Object>> listDoctors(String q, String dept) {
        String ql = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return doctors.stream()
                .filter(d -> {
                    if (dept != null && !dept.isEmpty() && !"All".equals(dept) && !dept.equals(d.department)) {
                        return false;
                    }
                    if (!ql.isEmpty()) {
                        return matches(d.fullName, ql) || matches(d.specialty, ql) || matches(d.employeeId, ql);
                    }
                    return true;
                })
                .sorted(Comparator.comparingInt(d -> d.id))
                .map(Doctor::toMap)
                .toList();
    }

    public synchronized Map<String, Object> createDoctor(Map<String, Object> data) {
        requireFields(data, "full_name", "specialty", "department");
        String empId = JsonUtil.getString(data, "employee_id", "");
        if (empId.isEmpty()) {
            empId = nextCode(doctors.stream().map(d -> d.employeeId).toList(), "DOC-", 101);
        }
        Doctor d = new Doctor();
        d.id = nextDoctorId++;
        d.employeeId = empId;
        d.fullName = JsonUtil.getString(data, "full_name", "");
        d.specialty = JsonUtil.getString(data, "specialty", "");
        d.department = JsonUtil.getString(data, "department", "");
        d.phone = JsonUtil.getStringAllowEmpty(data, "phone", "");
        d.email = JsonUtil.getStringAllowEmpty(data, "email", "");
        d.scheduleDays = JsonUtil.getString(data, "schedule_days", "Mon - Fri");
        d.consultationFee = JsonUtil.getDouble(data, "consultation_fee", 150.0);
        d.availability = JsonUtil.getString(data, "availability", "Available");
        doctors.add(d);
        saveToDisk();
        return d.toMap();
    }

    public synchronized Map<String, Object> updateDoctor(int id, Map<String, Object> data) {
        Doctor d = findDoctor(id);
        if (d == null) throw new ApiException(404, "Doctor not found");
        d.fullName = JsonUtil.getString(data, "full_name", d.fullName);
        d.specialty = JsonUtil.getString(data, "specialty", d.specialty);
        d.department = JsonUtil.getString(data, "department", d.department);
        d.phone = JsonUtil.getStringAllowEmpty(data, "phone", d.phone);
        d.email = JsonUtil.getStringAllowEmpty(data, "email", d.email);
        d.scheduleDays = JsonUtil.getString(data, "schedule_days", d.scheduleDays);
        d.consultationFee = JsonUtil.getDouble(data, "consultation_fee", d.consultationFee);
        d.availability = JsonUtil.getString(data, "availability", d.availability);
        saveToDisk();
        return d.toMap();
    }

    public synchronized Map<String, Object> deleteDoctor(int id) {
        Doctor d = findDoctor(id);
        if (d == null) throw new ApiException(404, "Doctor not found");
        appointments.removeIf(a -> a.doctorId == id);
        for (MedicalRecord r : medicalRecords) {
            if (Objects.equals(r.doctorId, id)) r.doctorId = null;
        }
        doctors.remove(d);
        saveToDisk();
        return Map.of("deleted", true, "id", id);
    }

    // ---------------- APPOINTMENTS ----------------
    public synchronized Map<String, Object> getAppointmentSummary(String dateParam) {
        String targetDate = (dateParam == null || dateParam.isBlank()) ? LocalDate.now().toString() : dateParam.trim();
        Map<String, Integer> counts = new HashMap<>();
        int upcomingTotal = 0;
        String today = LocalDate.now().toString();
        for (Appointment a : appointments) {
            if (targetDate.equals(a.appointmentDate)) {
                counts.merge(a.status, 1, Integer::sum);
            }
            if (a.appointmentDate.compareTo(today) >= 0
                    && Set.of("Scheduled", "Checked In", "In Consultation").contains(a.status)) {
                upcomingTotal++;
            }
        }
        int totalActive = counts.entrySet().stream()
                .filter(e -> !"Cancelled".equals(e.getKey()) && !"No Show".equals(e.getKey()))
                .mapToInt(Map.Entry::getValue).sum();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("date", targetDate);
        res.put("total_active", totalActive);
        res.put("scheduled", counts.getOrDefault("Scheduled", 0));
        res.put("checked_in", counts.getOrDefault("Checked In", 0));
        res.put("in_consultation", counts.getOrDefault("In Consultation", 0));
        res.put("completed", counts.getOrDefault("Completed", 0));
        res.put("cancelled", counts.getOrDefault("Cancelled", 0));
        res.put("no_show", counts.getOrDefault("No Show", 0));
        res.put("upcoming_total", upcomingTotal);
        return res;
    }

    public synchronized Map<String, Object> getAppointmentSlots(int doctorId, String targetDate, Integer excludeId) {
        Doctor doc = findDoctor(doctorId);
        if (doc == null) throw new ApiException(404, "Doctor not found");
        Map<String, Map<String, Object>> booked = new HashMap<>();
        for (Appointment a : appointments) {
            if (excludeId != null && a.id == excludeId) continue;
            if (a.doctorId == doctorId
                    && targetDate.equals(a.appointmentDate)
                    && !"Cancelled".equals(a.status)
                    && !"No Show".equals(a.status)) {
                Patient p = findPatient(a.patientId);
                Map<String, Object> info = new LinkedHashMap<>();
                info.put("appointment_id", a.id);
                info.put("appointment_code", a.appointmentCode);
                info.put("patient_name", p != null ? p.fullName : "Unknown");
                info.put("status", a.status);
                booked.put(a.appointmentTime, info);
            }
        }
        List<Map<String, Object>> slots = new ArrayList<>();
        for (String time : CLINIC_SLOTS) {
            Map<String, Object> sl = new LinkedHashMap<>();
            sl.put("time", time);
            sl.put("available", !booked.containsKey(time));
            sl.put("booked_by", booked.get(time));
            slots.add(sl);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("doctor", doc.toMap());
        res.put("date", targetDate);
        res.put("slots", slots);
        return res;
    }

    public synchronized List<Map<String, Object>> listAppointments(String status, String q, String date, String doctorId, String dept) {
        String ql = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        Integer docFilter = null;
        if (doctorId != null && !doctorId.isBlank() && !"All".equals(doctorId)) {
            try {
                docFilter = Integer.parseInt(doctorId.trim());
            } catch (NumberFormatException e) {
                throw new ApiException(400, "Invalid doctor_id filter");
            }
        }
        Integer finalDocFilter = docFilter;
        return appointments.stream()
                .filter(a -> {
                    if (status != null && !status.isBlank() && !"All".equals(status) && !status.equals(a.status)) return false;
                    if (date != null && !date.isBlank() && !date.equals(a.appointmentDate)) return false;
                    if (finalDocFilter != null && a.doctorId != finalDocFilter) return false;
                    if (dept != null && !dept.isBlank() && !"All".equals(dept) && !dept.equals(a.department)) return false;
                    if (!ql.isEmpty()) {
                        Patient p = findPatient(a.patientId);
                        Doctor d = findDoctor(a.doctorId);
                        return matches(a.appointmentCode, ql)
                                || matches(a.tokenNo, ql)
                                || matches(a.reason, ql)
                                || (p != null && (matches(p.fullName, ql) || matches(p.mrn, ql)))
                                || (d != null && matches(d.fullName, ql));
                    }
                    return true;
                })
                .sorted(Comparator.comparing((Appointment a) -> a.appointmentDate).reversed()
                        .thenComparing(a -> a.appointmentTime)
                        .thenComparingInt(a -> a.id))
                .map(this::enrichAppointment)
                .toList();
    }

    public synchronized Map<String, Object> getAppointment(int id) {
        Appointment a = findAppointment(id);
        if (a == null) throw new ApiException(404, "Appointment not found");
        return enrichAppointment(a);
    }

    public synchronized Map<String, Object> createAppointment(Map<String, Object> data) {
        requireFields(data, "patient_id", "doctor_id", "appointment_date", "appointment_time");
        String status = JsonUtil.getString(data, "status", "Scheduled");
        if (!APPOINTMENT_STATUSES.contains(status)) {
            throw new ApiException(400, "Invalid status: " + status);
        }
        int patientId = JsonUtil.getInt(data, "patient_id", -1);
        int doctorId = JsonUtil.getInt(data, "doctor_id", -1);
        Patient p = findPatient(patientId);
        Doctor d = findDoctor(doctorId);
        if (p == null || d == null) {
            throw new ApiException(404, "Invalid patient or doctor selected");
        }
        String aptDate = JsonUtil.getString(data, "appointment_date", "");
        String aptTime = JsonUtil.getString(data, "appointment_time", "");
        if (!"Cancelled".equals(status) && !"No Show".equals(status)) {
            Appointment conflict = findConflict(doctorId, aptDate, aptTime, null);
            if (conflict != null) {
                Patient cp = findPatient(conflict.patientId);
                throw new ApiException(409, "Time slot " + aptTime + " on " + aptDate + " is already booked ("
                        + conflict.appointmentCode + " - " + (cp != null ? cp.fullName : "Unknown") + ")");
            }
        }
        Appointment a = new Appointment();
        a.id = nextAptId++;
        a.appointmentCode = nextCode(appointments.stream().map(x -> x.appointmentCode).toList(), "APT-", 3001);
        a.patientId = patientId;
        a.doctorId = doctorId;
        a.department = JsonUtil.getString(data, "department", d.department);
        a.appointmentDate = aptDate;
        a.appointmentTime = aptTime;
        a.visitType = JsonUtil.getString(data, "visit_type", "Consultation");
        a.priority = JsonUtil.getString(data, "priority", "Normal");
        a.tokenNo = nextTokenNo(aptDate);
        a.reason = JsonUtil.getStringAllowEmpty(data, "reason", "");
        a.status = status;
        a.notes = JsonUtil.getStringAllowEmpty(data, "notes", "");
        appointments.add(a);
        saveToDisk();
        return enrichAppointment(a);
    }

    public synchronized Map<String, Object> updateAppointment(int id, Map<String, Object> data) {
        Appointment a = findAppointment(id);
        if (a == null) throw new ApiException(404, "Appointment not found");
        int patientId = JsonUtil.getInt(data, "patient_id", a.patientId);
        int doctorId = JsonUtil.getInt(data, "doctor_id", a.doctorId);
        Patient p = findPatient(patientId);
        Doctor d = findDoctor(doctorId);
        if (p == null || d == null) {
            throw new ApiException(404, "Invalid patient or doctor selected");
        }
        String newDate = JsonUtil.getString(data, "appointment_date", a.appointmentDate);
        String newTime = JsonUtil.getString(data, "appointment_time", a.appointmentTime);
        String newStatus = JsonUtil.getString(data, "status", a.status);
        if (!APPOINTMENT_STATUSES.contains(newStatus)) {
            throw new ApiException(400, "Invalid status: " + newStatus);
        }
        if (!"Cancelled".equals(newStatus) && !"No Show".equals(newStatus)) {
            Appointment conflict = findConflict(doctorId, newDate, newTime, id);
            if (conflict != null) {
                Patient cp = findPatient(conflict.patientId);
                throw new ApiException(409, "Time slot " + newTime + " on " + newDate + " is already booked ("
                        + conflict.appointmentCode + " - " + (cp != null ? cp.fullName : "Unknown") + ")");
            }
        }
        if (!newDate.equals(a.appointmentDate)) {
            a.tokenNo = nextTokenNo(newDate);
        }
        if (doctorId != a.doctorId) {
            a.department = d.department;
        } else {
            a.department = JsonUtil.getString(data, "department", a.department);
        }
        a.patientId = patientId;
        a.doctorId = doctorId;
        a.appointmentDate = newDate;
        a.appointmentTime = newTime;
        a.visitType = JsonUtil.getString(data, "visit_type", a.visitType);
        a.priority = JsonUtil.getString(data, "priority", a.priority);
        a.reason = JsonUtil.getStringAllowEmpty(data, "reason", a.reason);
        a.status = newStatus;
        a.notes = JsonUtil.getStringAllowEmpty(data, "notes", a.notes);
        saveToDisk();
        return enrichAppointment(a);
    }

    public synchronized Map<String, Object> createAppointmentInvoice(int id, Map<String, Object> data) {
        Appointment a = findAppointment(id);
        if (a == null) throw new ApiException(404, "Appointment not found");
        if (hasInvoiceForCode(a.appointmentCode)) {
            throw new ApiException(409, "Invoice already exists for " + a.appointmentCode);
        }
        Doctor d = findDoctor(a.doctorId);
        double defaultFee = d != null ? d.consultationFee : 150.0;
        double fee = JsonUtil.getDouble(data, "amount", defaultFee);
        if (fee <= 0) throw new ApiException(400, "Consultation fee must be greater than zero");

        Invoice inv = new Invoice();
        inv.id = nextInvoiceId++;
        inv.invoiceNo = nextCode(invoices.stream().map(i -> i.invoiceNo).toList(), "INV-", 8001);
        inv.patientId = a.patientId;
        inv.description = a.appointmentCode + " - " + a.department + " " + a.visitType
                + " (" + (d != null ? d.fullName : "Doctor") + ")";
        inv.amount = JsonUtil.round2(fee);
        inv.paidAmount = 0.0;
        inv.status = "Pending";
        inv.issuedDate = LocalDate.now().toString();
        inv.paymentMethod = "";
        invoices.add(inv);
        saveToDisk();
        return enrichInvoice(inv);
    }

    public synchronized Map<String, Object> deleteAppointment(int id) {
        Appointment a = findAppointment(id);
        if (a == null) throw new ApiException(404, "Appointment not found");
        appointments.remove(a);
        saveToDisk();
        return Map.of("deleted", true, "id", id);
    }

    // ---------------- WARDS & BEDS ----------------
    public synchronized List<Map<String, Object>> listBeds() {
        return beds.stream()
                .sorted(Comparator.comparing((Bed b) -> b.wardName).thenComparing(b -> b.bedNumber))
                .map(this::enrichBed)
                .toList();
    }

    public synchronized Map<String, Object> createBed(Map<String, Object> data) {
        requireFields(data, "ward_name", "bed_number", "bed_type");
        String num = JsonUtil.getString(data, "bed_number", "");
        if (beds.stream().anyMatch(b -> num.equalsIgnoreCase(b.bedNumber))) {
            throw new ApiException(409, "Bed number already exists: " + num);
        }
        Bed b = new Bed();
        b.id = nextBedId++;
        b.wardName = JsonUtil.getString(data, "ward_name", "");
        b.bedNumber = num;
        b.bedType = JsonUtil.getString(data, "bed_type", "General");
        b.status = "Available";
        b.notes = JsonUtil.getStringAllowEmpty(data, "notes", "");
        beds.add(b);
        saveToDisk();
        return b.toMap();
    }

    public synchronized Map<String, Object> admitToBed(int bedId, Map<String, Object> data) {
        Integer patientId = JsonUtil.getNullableInt(data, "patient_id");
        if (patientId == null) throw new ApiException(400, "patient_id is required");
        Bed b = beds.stream().filter(x -> x.id == bedId).findFirst().orElse(null);
        if (b == null) throw new ApiException(404, "Bed not found");
        if (!"Available".equals(b.status)) {
            throw new ApiException(409, "Bed " + b.bedNumber + " is currently " + b.status);
        }
        Patient p = findPatient(patientId);
        if (p == null) throw new ApiException(404, "Patient not found");
        Bed existing = beds.stream()
                .filter(x -> "Occupied".equals(x.status) && Objects.equals(x.patientId, patientId))
                .findFirst().orElse(null);
        if (existing != null) {
            throw new ApiException(409, "Patient is already admitted to bed " + existing.bedNumber);
        }
        b.status = "Occupied";
        b.patientId = patientId;
        b.admittedAt = LocalDate.now().toString();
        b.notes = JsonUtil.getStringAllowEmpty(data, "notes", b.notes);
        p.status = "ICU".equalsIgnoreCase(b.bedType) ? "Critical" : "Admitted";
        saveToDisk();
        return enrichBed(b);
    }

    public synchronized Map<String, Object> dischargeFromBed(int bedId) {
        Bed b = beds.stream().filter(x -> x.id == bedId).findFirst().orElse(null);
        if (b == null) throw new ApiException(404, "Bed not found");
        if (!"Occupied".equals(b.status) || b.patientId == null) {
            throw new ApiException(409, "Bed is not currently occupied");
        }
        Patient p = findPatient(b.patientId);
        b.status = "Available";
        b.patientId = null;
        b.admittedAt = null;
        if (p != null) p.status = "Discharged";
        saveToDisk();
        return b.toMap();
    }

    public synchronized Map<String, Object> updateBed(int bedId, Map<String, Object> data) {
        Bed b = beds.stream().filter(x -> x.id == bedId).findFirst().orElse(null);
        if (b == null) throw new ApiException(404, "Bed not found");
        String newStatus = JsonUtil.getString(data, "status", b.status);
        if ("Occupied".equals(b.status) && !"Occupied".equals(newStatus)) {
            throw new ApiException(409, "Discharge the patient before changing bed status");
        }
        b.status = newStatus;
        b.notes = JsonUtil.getStringAllowEmpty(data, "notes", b.notes);
        saveToDisk();
        return b.toMap();
    }

    // ---------------- PHARMACY ----------------
    public synchronized List<Map<String, Object>> listPharmacy(String q, boolean lowOnly) {
        String ql = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return pharmacy.stream()
                .filter(m -> {
                    if (lowOnly && m.stockQty > m.reorderLevel) return false;
                    if (!ql.isEmpty()) {
                        return matches(m.name, ql) || matches(m.category, ql) || matches(m.itemCode, ql);
                    }
                    return true;
                })
                .sorted(Comparator.comparing(m -> m.name))
                .map(PharmacyItem::toMap)
                .toList();
    }

    public synchronized Map<String, Object> createPharmacyItem(Map<String, Object> data) {
        requireFields(data, "name", "category");
        String code = JsonUtil.getString(data, "item_code", "");
        if (code.isEmpty()) {
            code = nextCode(pharmacy.stream().map(m -> m.itemCode).toList(), "MED-", 501);
        }
        PharmacyItem m = new PharmacyItem();
        m.id = nextMedId++;
        m.itemCode = code;
        m.name = JsonUtil.getString(data, "name", "");
        m.category = JsonUtil.getString(data, "category", "");
        m.stockQty = Math.max(0, JsonUtil.getInt(data, "stock_qty", 0));
        m.unit = JsonUtil.getString(data, "unit", "tablets");
        m.reorderLevel = Math.max(0, JsonUtil.getInt(data, "reorder_level", 20));
        m.unitPrice = Math.max(0.0, JsonUtil.getDouble(data, "unit_price", 0.0));
        m.expiryDate = JsonUtil.getStringAllowEmpty(data, "expiry_date", "");
        pharmacy.add(m);
        saveToDisk();
        return m.toMap();
    }

    public synchronized Map<String, Object> adjustPharmacyStock(int id, Map<String, Object> data) {
        if (!data.containsKey("delta")) throw new ApiException(400, "delta is required");
        int delta = JsonUtil.getInt(data, "delta", 0);
        PharmacyItem m = pharmacy.stream().filter(x -> x.id == id).findFirst().orElse(null);
        if (m == null) throw new ApiException(404, "Medication item not found");
        int newQty = m.stockQty + delta;
        if (newQty < 0) throw new ApiException(409, "Insufficient stock to dispense requested quantity");
        m.stockQty = newQty;
        saveToDisk();
        return m.toMap();
    }

    public synchronized Map<String, Object> deletePharmacyItem(int id) {
        PharmacyItem m = pharmacy.stream().filter(x -> x.id == id).findFirst().orElse(null);
        if (m == null) throw new ApiException(404, "Medication item not found");
        pharmacy.remove(m);
        saveToDisk();
        return Map.of("deleted", true, "id", id);
    }

    // ---------------- BILLING ----------------
    public synchronized List<Map<String, Object>> listInvoices(String status) {
        return invoices.stream()
                .filter(i -> status == null || status.isBlank() || "All".equals(status) || status.equals(i.status))
                .sorted(Comparator.comparingInt((Invoice i) -> i.id).reversed())
                .map(this::enrichInvoice)
                .toList();
    }

    public synchronized Map<String, Object> createInvoice(Map<String, Object> data) {
        requireFields(data, "patient_id", "description", "amount");
        int patientId = JsonUtil.getInt(data, "patient_id", -1);
        if (findPatient(patientId) == null) throw new ApiException(404, "Patient not found");
        double amount = JsonUtil.getDouble(data, "amount", 0.0);
        double paid = JsonUtil.getDouble(data, "paid_amount", 0.0);
        if (amount <= 0 || paid < 0 || paid > amount) {
            throw new ApiException(400, "Amount must be > 0 and paid_amount between 0 and amount");
        }
        Invoice inv = new Invoice();
        inv.id = nextInvoiceId++;
        inv.invoiceNo = nextCode(invoices.stream().map(i -> i.invoiceNo).toList(), "INV-", 8001);
        inv.patientId = patientId;
        inv.description = JsonUtil.getString(data, "description", "");
        inv.amount = JsonUtil.round2(amount);
        inv.paidAmount = JsonUtil.round2(paid);
        inv.status = paid >= amount ? "Paid" : (paid > 0 ? "Partial" : "Pending");
        inv.issuedDate = JsonUtil.getString(data, "issued_date", LocalDate.now().toString());
        inv.paymentMethod = JsonUtil.getStringAllowEmpty(data, "payment_method", "");
        invoices.add(inv);
        saveToDisk();
        return enrichInvoice(inv);
    }

    public synchronized Map<String, Object> payInvoice(int id, Map<String, Object> data) {
        double payment = JsonUtil.getDouble(data, "amount", 0.0);
        if (payment <= 0) throw new ApiException(400, "Payment amount must be greater than zero");
        Invoice inv = invoices.stream().filter(x -> x.id == id).findFirst().orElse(null);
        if (inv == null) throw new ApiException(404, "Invoice not found");
        inv.paidAmount = Math.min(inv.amount, JsonUtil.round2(inv.paidAmount + payment));
        inv.status = inv.paidAmount >= inv.amount ? "Paid" : "Partial";
        inv.paymentMethod = JsonUtil.getString(data, "payment_method", inv.paymentMethod.isEmpty() ? "Card" : inv.paymentMethod);
        saveToDisk();
        return enrichInvoice(inv);
    }

    public synchronized Map<String, Object> deleteInvoice(int id) {
        Invoice inv = invoices.stream().filter(x -> x.id == id).findFirst().orElse(null);
        if (inv == null) throw new ApiException(404, "Invoice not found");
        invoices.remove(inv);
        saveToDisk();
        return Map.of("deleted", true, "id", id);
    }
}
