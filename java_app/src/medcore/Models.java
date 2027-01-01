package medcore;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Domain model classes for the MedCore HMS Java application.
 */
public final class Models {

    private Models() {}

    public static class Department {
        public int id;
        public String name;
        public String headDoctor;
        public String floor;
        public String phoneExt;
        public String description;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("head_doctor", headDoctor);
            m.put("floor", floor);
            m.put("phone_ext", phoneExt);
            m.put("description", description);
            return m;
        }
    }

    public static class Doctor {
        public int id;
        public String employeeId;
        public String fullName;
        public String specialty;
        public String department;
        public String phone;
        public String email;
        public String scheduleDays;
        public double consultationFee;
        public String availability;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("employee_id", employeeId);
            m.put("full_name", fullName);
            m.put("specialty", specialty);
            m.put("department", department);
            m.put("phone", phone);
            m.put("email", email);
            m.put("schedule_days", scheduleDays);
            m.put("consultation_fee", JsonUtil.round2(consultationFee));
            m.put("availability", availability);
            return m;
        }
    }

    public static class Patient {
        public int id;
        public String mrn;
        public String fullName;
        public String dob;
        public String gender;
        public String bloodGroup;
        public String phone;
        public String email;
        public String address;
        public String emergencyContact;
        public String status;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("mrn", mrn);
            m.put("full_name", fullName);
            m.put("dob", dob);
            m.put("gender", gender);
            m.put("blood_group", bloodGroup);
            m.put("phone", phone);
            m.put("email", email);
            m.put("address", address);
            m.put("emergency_contact", emergencyContact);
            m.put("status", status);
            return m;
        }
    }

    public static class Appointment {
        public int id;
        public String appointmentCode;
        public int patientId;
        public int doctorId;
        public String department;
        public String appointmentDate;
        public String appointmentTime;
        public String visitType;
        public String priority;
        public String tokenNo;
        public String reason;
        public String status;
        public String notes;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("appointment_code", appointmentCode);
            m.put("patient_id", patientId);
            m.put("doctor_id", doctorId);
            m.put("department", department);
            m.put("appointment_date", appointmentDate);
            m.put("appointment_time", appointmentTime);
            m.put("visit_type", visitType);
            m.put("priority", priority);
            m.put("token_no", tokenNo);
            m.put("reason", reason);
            m.put("status", status);
            m.put("notes", notes);
            return m;
        }
    }

    public static class Bed {
        public int id;
        public String wardName;
        public String bedNumber;
        public String bedType;
        public String status;
        public Integer patientId;
        public String admittedAt;
        public String notes;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("ward_name", wardName);
            m.put("bed_number", bedNumber);
            m.put("bed_type", bedType);
            m.put("status", status);
            m.put("patient_id", patientId);
            m.put("admitted_at", admittedAt);
            m.put("notes", notes);
            return m;
        }
    }

    public static class MedicalRecord {
        public int id;
        public int patientId;
        public Integer doctorId;
        public String visitDate;
        public String diagnosis;
        public String prescription;
        public String bloodPressure;
        public String heartRate;
        public String temperature;
        public String notes;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("patient_id", patientId);
            m.put("doctor_id", doctorId);
            m.put("visit_date", visitDate);
            m.put("diagnosis", diagnosis);
            m.put("prescription", prescription);
            m.put("blood_pressure", bloodPressure);
            m.put("heart_rate", heartRate);
            m.put("temperature", temperature);
            m.put("notes", notes);
            return m;
        }
    }

    public static class PharmacyItem {
        public int id;
        public String itemCode;
        public String name;
        public String category;
        public int stockQty;
        public String unit;
        public int reorderLevel;
        public double unitPrice;
        public String expiryDate;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("item_code", itemCode);
            m.put("name", name);
            m.put("category", category);
            m.put("stock_qty", stockQty);
            m.put("unit", unit);
            m.put("reorder_level", reorderLevel);
            m.put("unit_price", JsonUtil.round2(unitPrice));
            m.put("expiry_date", expiryDate);
            return m;
        }
    }

    public static class Invoice {
        public int id;
        public String invoiceNo;
        public int patientId;
        public String description;
        public double amount;
        public double paidAmount;
        public String status;
        public String issuedDate;
        public String paymentMethod;

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("invoice_no", invoiceNo);
            m.put("patient_id", patientId);
            m.put("description", description);
            m.put("amount", JsonUtil.round2(amount));
            m.put("paid_amount", JsonUtil.round2(paidAmount));
            m.put("status", status);
            m.put("issued_date", issuedDate);
            m.put("payment_method", paymentMethod);
            return m;
        }
    }

    public static class ApiException extends RuntimeException {
        public final int statusCode;

        public ApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }
}
