# Parcel Locker System (JAVA-P072)

## How to run
1. Install JDK 21 (check with `java -version` and `javac -version`).
2. Open a terminal in this folder.
3. Windows: `run.bat`    Mac/Linux: `./run.sh`
4. Open http://localhost:8080 in your browser. Press Ctrl+C to stop.

Manual commands (Windows):
    mkdir out
    javac -cp lib\h2.jar -d out src\*.java
    java -cp "out;lib\h2.jar" Main

## Files
- src/Locker.java         locker, synchronized tryOccupy()
- src/Parcel.java         parcel, status and overdue check
- src/Database.java       JDBC (H2 database, PreparedStatement)
- src/LockerService.java  main logic: HashMap, Queue, Streams, synchronized methods
- src/Main.java           web server on localhost and the API
- web/                    the web page (index.html, style.css, script.js)

## Requirements
1. Lockers with ID, size, availability: Locker class, "Add Locker" form
2. Register parcels: "Register Parcel" form, saved in the database
3. Allocate a suitable locker, no duplicates: assignWaitingParcels() uses the smallest free locker that fits
4. Pickup code and release: collectParcel(), random 6 digit code stored in a HashMap
5. Reports (Streams): occupied lockers, pending, overdue (24 hours), utilization

## Concepts
OOP (Locker, Parcel), HashMap (pickup codes), Queue (waiting parcels),
Synchronization (synchronized methods), JDBC (Database.java), Streams (reports)

The database file parcel_locker_web.mv.db is created in this folder on the first run.
Delete it to start again with empty data.
