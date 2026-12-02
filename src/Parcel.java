import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// One parcel
public class Parcel {
    public static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private String parcelId;
    private String recipientName;
    private String recipientPhone;
    private String packageSize;
    private String arrivalTime;
    private String pickupCode;
    private String assignedLockerId;
    private boolean collected;

    public Parcel(String parcelId, String recipientName, String recipientPhone,
                  String packageSize, String arrivalTime) {
        this.parcelId = parcelId;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.packageSize = packageSize;
        this.arrivalTime = arrivalTime;
        this.collected = false;
    }

    public String getParcelId() {
        return parcelId;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getRecipientPhone() {
        return recipientPhone;
    }

    public String getPackageSize() {
        return packageSize;
    }

    public String getArrivalTime() {
        return arrivalTime;
    }

    public String getPickupCode() {
        return pickupCode;
    }

    public String getAssignedLockerId() {
        return assignedLockerId;
    }

    public boolean isCollected() {
        return collected;
    }

    public synchronized void assignToLocker(String lockerId, String code) {
        this.assignedLockerId = lockerId;
        this.pickupCode = code;
    }

    public synchronized void markCollected() {
        this.collected = true;
    }

    // in a locker and not collected yet
    public boolean isStored() {
        return assignedLockerId != null && !collected;
    }

    // stored for more than 24 hours
    public boolean isOverdue() {
        if (!isStored()) {
            return false;
        }
        LocalDateTime arrival = LocalDateTime.parse(arrivalTime, FORMAT);
        return arrival.plusHours(24).isBefore(LocalDateTime.now());
    }

    public String getStatus() {
        if (collected) {
            return "collected";
        } else if (assignedLockerId != null) {
            return "stored";
        }
        return "waiting";
    }

    // puts quotes around text so it is valid JSON
    private String quote(String text) {
        if (text == null) {
            return "null";
        }
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    public synchronized String toJson() {
        return "{\"id\":" + quote(parcelId)
                + ",\"name\":" + quote(recipientName)
                + ",\"phone\":" + quote(recipientPhone)
                + ",\"size\":" + quote(packageSize)
                + ",\"arrival\":" + quote(arrivalTime)
                + ",\"locker\":" + quote(assignedLockerId)
                + ",\"code\":" + quote(pickupCode)
                + ",\"status\":" + quote(getStatus())
                + ",\"overdue\":" + isOverdue() + "}";
    }
}
