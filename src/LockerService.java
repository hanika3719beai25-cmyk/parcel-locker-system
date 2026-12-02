import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.stream.Collectors;

// The main logic of the locker system.
// The methods are synchronized because the web server handles requests on several threads.
public class LockerService {
    private Database database = new Database();
    private List<Locker> lockers = new ArrayList<>();
    private Map<String, Parcel> parcelsById = new LinkedHashMap<>();
    private Map<String, Parcel> parcelsByCode = new HashMap<>();   // pickup code -> parcel
    private Queue<Parcel> waitingQueue = new LinkedList<>();       // parcels without a locker yet

    // load everything from the database, add sample lockers the first time
    public synchronized void start() throws SQLException {
        database.createTables();
        lockers = database.loadLockers();

        if (lockers.isEmpty()) {
            String[][] sample = {{"L-101", "Small"}, {"L-102", "Small"}, {"L-103", "Medium"},
                    {"L-104", "Medium"}, {"L-105", "Large"}, {"L-106", "Large"}};
            for (String[] row : sample) {
                Locker locker = new Locker(row[0], row[1]);
                lockers.add(locker);
                database.saveLocker(locker);
            }
        }

        for (Parcel parcel : database.loadParcels()) {
            parcelsById.put(parcel.getParcelId(), parcel);
            if (parcel.isStored()) {
                parcelsByCode.put(parcel.getPickupCode(), parcel);
            } else if (!parcel.isCollected()) {
                waitingQueue.offer(parcel);
            }
        }
        assignWaitingParcels();
    }

    // 1. lockers
    public synchronized void addLocker(String id, String sizeText) throws SQLException {
        id = id.trim().toUpperCase();
        String size = Locker.normalizeSize(sizeText);

        if (!id.matches("[A-Z0-9-]+")) {
            throw new IllegalArgumentException("Locker ID can only have letters, numbers and -");
        }
        if (size == null) {
            throw new IllegalArgumentException("Size must be Small, Medium or Large");
        }
        for (Locker locker : lockers) {
            if (locker.getLockerId().equals(id)) {
                throw new IllegalArgumentException("Locker " + id + " already exists");
            }
        }

        Locker newLocker = new Locker(id, size);
        lockers.add(newLocker);
        database.saveLocker(newLocker);
        assignWaitingParcels();   // the new locker might fit a waiting parcel
    }

    // 2. register a parcel
    public synchronized void registerParcel(String id, String name, String phone,
                                            String sizeText, int hoursAgo) throws SQLException {
        id = id.trim().toUpperCase();
        name = name.trim();
        String size = Locker.normalizeSize(sizeText);

        if (!id.matches("[A-Z0-9-]+")) {
            throw new IllegalArgumentException("Parcel ID can only have letters, numbers and -");
        }
        if (parcelsById.containsKey(id)) {
            throw new IllegalArgumentException("Parcel " + id + " already exists");
        }
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Recipient name cannot be empty");
        }
        if (size == null) {
            throw new IllegalArgumentException("Size must be Small, Medium or Large");
        }
        if (hoursAgo < 0) {
            throw new IllegalArgumentException("Hours cannot be negative");
        }

        String arrival = LocalDateTime.now().minusHours(hoursAgo).format(Parcel.FORMAT);
        Parcel parcel = new Parcel(id, name, phone.trim(), size, arrival);

        parcelsById.put(id, parcel);
        waitingQueue.offer(parcel);
        database.saveParcel(parcel);
        assignWaitingParcels();
    }

    // 3. give lockers to the waiting parcels (first come, first served)
    private void assignWaitingParcels() throws SQLException {
        int count = waitingQueue.size();

        for (int i = 0; i < count; i++) {
            Parcel parcel = waitingQueue.poll();
            Locker locker = findBestLocker(parcel);

            if (locker != null && locker.tryOccupy()) {
                String code = makePickupCode();
                parcel.assignToLocker(locker.getLockerId(), code);
                parcelsByCode.put(code, parcel);
                database.saveLocker(locker);
                database.saveParcel(parcel);
            } else {
                waitingQueue.offer(parcel);   // no locker yet, back to the end of the queue
            }
        }
    }

    // smallest free locker that is big enough
    private Locker findBestLocker(Parcel parcel) {
        int needed = Locker.sizeNumber(parcel.getPackageSize());

        return lockers.stream()
                .filter(l -> l.isAvailable() && Locker.sizeNumber(l.getSize()) >= needed)
                .min(Comparator.comparingInt((Locker l) -> Locker.sizeNumber(l.getSize())))
                .orElse(null);
    }

    private String makePickupCode() {
        String code;
        do {
            code = String.valueOf(100000 + (int) (Math.random() * 900000));
        } while (parcelsByCode.containsKey(code));
        return code;
    }

    // 4. collect a parcel with its pickup code
    public synchronized Parcel collectParcel(String code) throws SQLException {
        Parcel parcel = parcelsByCode.get(code.trim());
        if (parcel == null) {
            throw new IllegalArgumentException("Pickup code not found. No locker was opened.");
        }

        for (Locker locker : lockers) {
            if (locker.getLockerId().equals(parcel.getAssignedLockerId())) {
                locker.release();
                database.saveLocker(locker);
            }
        }

        parcel.markCollected();
        parcelsByCode.remove(code.trim());
        database.saveParcel(parcel);
        assignWaitingParcels();   // the free locker might fit a waiting parcel
        return parcel;
    }

    public synchronized List<Locker> getLockers() {
        return new ArrayList<>(lockers);
    }

    public synchronized List<Parcel> getParcels() {
        return new ArrayList<>(parcelsById.values());
    }

    // 5. reports (Streams)
    public synchronized List<Locker> getOccupiedLockers() {
        return lockers.stream()
                .filter(l -> !l.isAvailable())
                .collect(Collectors.toList());
    }

    public synchronized List<Parcel> getPendingParcels() {
        return parcelsById.values().stream()
                .filter(Parcel::isStored)
                .collect(Collectors.toList());
    }

    public synchronized List<Parcel> getOverdueParcels() {
        return parcelsById.values().stream()
                .filter(Parcel::isOverdue)
                .collect(Collectors.toList());
    }

    public synchronized int getWaitingCount() {
        return waitingQueue.size();
    }

    public synchronized double getUtilization() {
        if (lockers.isEmpty()) {
            return 0;
        }
        long occupied = lockers.stream().filter(l -> !l.isAvailable()).count();
        return occupied * 100.0 / lockers.size();
    }
}
