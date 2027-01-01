package medcore;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import medcore.Models.ApiException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Pure Java 21 HTTP server for MedCore HMS — Hospital Patient Appointment Management System.
 * Zero external dependencies: uses JDK's built-in com.sun.net.httpserver.HttpServer.
 */
public class HospitalServer {

    private final HospitalStore store;
    private final Path webRoot;
    private final HttpServer server;

    public HospitalServer(int port, Path dataFile, Path webRoot) throws IOException {
        this.store = new HospitalStore(dataFile, true);
        this.webRoot = webRoot.toAbsolutePath().normalize();
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        this.server.setExecutor(Executors.newFixedThreadPool(8));
        this.server.createContext("/", this::handleRequest);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleRequest(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase();
        String path = ex.getRequestURI().getPath();
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());

        try {
            if (path.startsWith("/api/")) {
                handleApi(ex, method, path, query);
            } else if (path.startsWith("/static/")) {
                handleStatic(ex, path.substring("/static/".length()));
            } else if ("/".equals(path) || "/index.html".equals(path)) {
                handleIndex(ex);
            } else {
                sendJson(ex, 404, Map.of("error", "Not found"));
            }
        } catch (ApiException ae) {
            sendJson(ex, ae.statusCode, Map.of("error", ae.getMessage()));
        } catch (NumberFormatException nfe) {
            sendJson(ex, 400, Map.of("error", "Invalid numeric parameter"));
        } catch (IllegalArgumentException iae) {
            sendJson(ex, 400, Map.of("error", iae.getMessage()));
        } catch (Exception e) {
            sendJson(ex, 500, Map.of("error", "Internal server error: " + e.getMessage()));
        }
    }

    private void handleIndex(HttpExchange ex) throws IOException {
        Path indexPath = webRoot.resolve("templates").resolve("index.html");
        String html = Files.readString(indexPath, StandardCharsets.UTF_8);
        html = html
                .replace("{{ url_for('static', filename='css/style.css') }}", "/static/css/style.css")
                .replace("{{ url_for('static', filename='js/app.js') }}", "/static/js/app.js")
                .replace("Clinical Operations", "Java 21 Server");
        sendBytes(ex, 200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    private void handleStatic(HttpExchange ex, String relative) throws IOException {
        Path staticRoot = webRoot.resolve("static").normalize();
        Path file = staticRoot.resolve(relative).normalize();
        if (!file.startsWith(staticRoot) || !Files.isRegularFile(file)) {
            sendBytes(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String contentType = "application/octet-stream";
        String lower = relative.toLowerCase();
        if (lower.endsWith(".css")) contentType = "text/css; charset=utf-8";
        else if (lower.endsWith(".js")) contentType = "application/javascript; charset=utf-8";
        else if (lower.endsWith(".html")) contentType = "text/html; charset=utf-8";
        else if (lower.endsWith(".svg")) contentType = "image/svg+xml";
        else if (lower.endsWith(".png")) contentType = "image/png";
        sendBytes(ex, 200, contentType, Files.readAllBytes(file));
    }

    private void handleApi(HttpExchange ex, String method, String path, Map<String, String> q) throws IOException {
        // Dashboard & Departments
        if ("/api/dashboard".equals(path) && "GET".equals(method)) {
            sendJson(ex, 200, store.getDashboard());
            return;
        }
        if ("/api/departments".equals(path) && "GET".equals(method)) {
            sendJson(ex, 200, store.listDepartments());
            return;
        }

        // Patients
        if ("/api/patients".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listPatients(q.get("q"), q.get("status")));
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createPatient(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/patients/\\d+/records$") && "POST".equals(method)) {
            int pid = extractId(path, 3);
            sendJson(ex, 201, store.addMedicalRecord(pid, readJsonBody(ex)));
            return;
        }
        if (path.matches("^/api/patients/\\d+$")) {
            int pid = extractId(path, 3);
            switch (method) {
                case "GET" -> sendJson(ex, 200, store.getPatientDetail(pid));
                case "PUT" -> sendJson(ex, 200, store.updatePatient(pid, readJsonBody(ex)));
                case "DELETE" -> sendJson(ex, 200, store.deletePatient(pid));
                default -> sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
            return;
        }

        // Doctors
        if ("/api/doctors".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listDoctors(q.get("q"), q.get("department")));
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createDoctor(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/doctors/\\d+$")) {
            int did = extractId(path, 3);
            switch (method) {
                case "PUT" -> sendJson(ex, 200, store.updateDoctor(did, readJsonBody(ex)));
                case "DELETE" -> sendJson(ex, 200, store.deleteDoctor(did));
                default -> sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
            return;
        }

        // Appointments
        if ("/api/appointments/summary".equals(path) && "GET".equals(method)) {
            sendJson(ex, 200, store.getAppointmentSummary(q.get("date")));
            return;
        }
        if ("/api/appointments/slots".equals(path) && "GET".equals(method)) {
            String docStr = q.get("doctor_id");
            String dateStr = q.get("date");
            if (docStr == null || docStr.isBlank() || dateStr == null || dateStr.isBlank()) {
                sendJson(ex, 400, Map.of("error", "doctor_id and date are required"));
                return;
            }
            Integer excludeId = (q.get("exclude_id") != null && !q.get("exclude_id").isBlank())
                    ? Integer.parseInt(q.get("exclude_id")) : null;
            sendJson(ex, 200, store.getAppointmentSlots(Integer.parseInt(docStr), dateStr.trim(), excludeId));
            return;
        }
        if ("/api/appointments".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listAppointments(q.get("status"), q.get("q"), q.get("date"), q.get("doctor_id"), q.get("department")));
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createAppointment(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/appointments/\\d+/invoice$") && "POST".equals(method)) {
            int aid = extractId(path, 3);
            sendJson(ex, 201, store.createAppointmentInvoice(aid, readJsonBody(ex)));
            return;
        }
        if (path.matches("^/api/appointments/\\d+$")) {
            int aid = extractId(path, 3);
            switch (method) {
                case "GET" -> sendJson(ex, 200, store.getAppointment(aid));
                case "PUT" -> sendJson(ex, 200, store.updateAppointment(aid, readJsonBody(ex)));
                case "DELETE" -> sendJson(ex, 200, store.deleteAppointment(aid));
                default -> sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
            return;
        }

        // Beds & Wards
        if ("/api/beds".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listBeds());
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createBed(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/beds/\\d+/admit$") && "POST".equals(method)) {
            int bid = extractId(path, 3);
            sendJson(ex, 200, store.admitToBed(bid, readJsonBody(ex)));
            return;
        }
        if (path.matches("^/api/beds/\\d+/discharge$") && "POST".equals(method)) {
            int bid = extractId(path, 3);
            sendJson(ex, 200, store.dischargeFromBed(bid));
            return;
        }
        if (path.matches("^/api/beds/\\d+$") && "PUT".equals(method)) {
            int bid = extractId(path, 3);
            sendJson(ex, 200, store.updateBed(bid, readJsonBody(ex)));
            return;
        }

        // Pharmacy
        if ("/api/pharmacy".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listPharmacy(q.get("q"), "true".equals(q.get("low_only"))));
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createPharmacyItem(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/pharmacy/\\d+/adjust$") && "POST".equals(method)) {
            int mid = extractId(path, 3);
            sendJson(ex, 200, store.adjustPharmacyStock(mid, readJsonBody(ex)));
            return;
        }
        if (path.matches("^/api/pharmacy/\\d+$") && "DELETE".equals(method)) {
            int mid = extractId(path, 3);
            sendJson(ex, 200, store.deletePharmacyItem(mid));
            return;
        }

        // Invoices / Billing
        if ("/api/invoices".equals(path)) {
            if ("GET".equals(method)) {
                sendJson(ex, 200, store.listInvoices(q.get("status")));
                return;
            }
            if ("POST".equals(method)) {
                sendJson(ex, 201, store.createInvoice(readJsonBody(ex)));
                return;
            }
        }
        if (path.matches("^/api/invoices/\\d+/pay$") && "POST".equals(method)) {
            int iid = extractId(path, 3);
            sendJson(ex, 200, store.payInvoice(iid, readJsonBody(ex)));
            return;
        }
        if (path.matches("^/api/invoices/\\d+$") && "DELETE".equals(method)) {
            int iid = extractId(path, 3);
            sendJson(ex, 200, store.deleteInvoice(iid));
            return;
        }

        sendJson(ex, 404, Map.of("error", "API endpoint not found: " + method + " " + path));
    }

    private int extractId(String path, int segmentIndex) {
        String[] parts = path.split("/");
        return Integer.parseInt(parts[segmentIndex]);
    }

    private Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            String body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return JsonUtil.parseObject(body);
        }
    }

    private Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return params;
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                params.put(k, v);
            }
        }
        return params;
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        sendBytes(ex, status, "application/json; charset=utf-8", bytes);
    }

    private void sendBytes(HttpExchange ex, int status, String contentType, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    public static Path detectWebRoot() {
        Path cwd = Path.of("").toAbsolutePath().normalize();
        if (Files.exists(cwd.resolve("templates").resolve("index.html"))) {
            return cwd;
        }
        if (Files.exists(cwd.getParent().resolve("templates").resolve("index.html"))) {
            return cwd.getParent();
        }
        return cwd;
    }

    public static void main(String[] args) throws IOException {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            port = Integer.parseInt(envPort.trim());
        }
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        Path webRoot = detectWebRoot();
        Path dataFile = webRoot.resolve("java_app").resolve("data").resolve("hospital_store.json");
        HospitalServer app = new HospitalServer(port, dataFile, webRoot);
        app.start();
        System.out.println("MedCore HMS (Java 21) running at http://127.0.0.1:" + app.getPort());
        System.out.println("Data file: " + dataFile);
    }
}
