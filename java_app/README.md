# MedCore HMS — Java 21 Backend

A zero-dependency **Java 21** implementation of the Hospital Patient Appointment Management System using the JDK's built-in `com.sun.net.httpserver.HttpServer` and automatic JSON file persistence (`java_app/data/hospital_store.json`).

It serves the same responsive **MedCore HMS** web UI from `../templates/index.html` and `../static/`.

## Run the Java Server
```powershell
powershell -ExecutionPolicy Bypass -File java_app\run.ps1
```
Then open **http://127.0.0.1:8080** in your browser.

To run on a custom port:
```powershell
$env:PORT = "8090"
powershell -ExecutionPolicy Bypass -File java_app\run.ps1
```

## Architecture
- `src/medcore/JsonUtil.java` — dependency-free JSON parser and serializer
- `src/medcore/Models.java` — domain models (`Patient`, `Doctor`, `Appointment`, `Bed`, `MedicalRecord`, `PharmacyItem`, `Invoice`, `Department`)
- `src/medcore/HospitalStore.java` — thread-safe repository with JSON persistence, sample data seeding (dated to today), appointment slot generation, double-booking conflict detection, queue tokens, bed admission/discharge transactions, pharmacy stock checks, and billing
- `src/medcore/HospitalServer.java` — embedded HTTP server exposing all `/api/*` REST endpoints and static assets
- `src/medcore/HospitalAppTest.java` — standalone Java verification test suite
