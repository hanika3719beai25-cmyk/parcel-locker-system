// One locker compartment
public class Locker {
    private String lockerId;
    private String size;
    private boolean available;

    public Locker(String lockerId, String size) {
        this.lockerId = lockerId;
        this.size = size;
        this.available = true;
    }

    public String getLockerId() {
        return lockerId;
    }

    public String getSize() {
        return size;
    }

    public synchronized boolean isAvailable() {
        return available;
    }

    // synchronized so two threads can never take the same locker
    public synchronized boolean tryOccupy() {
        if (!available) {
            return false;
        }
        available = false;
        return true;
    }

    public synchronized void release() {
        available = true;
    }

    // Small = 1, Medium = 2, Large = 3
    public static int sizeNumber(String size) {
        if (size.equals("Small")) {
            return 1;
        } else if (size.equals("Medium")) {
            return 2;
        } else if (size.equals("Large")) {
            return 3;
        }
        return 0;
    }

    // returns Small / Medium / Large, or null if the text is not a valid size
    public static String normalizeSize(String text) {
        if (text == null) {
            return null;
        }
        text = text.trim();
        if (text.equalsIgnoreCase("small")) {
            return "Small";
        } else if (text.equalsIgnoreCase("medium")) {
            return "Medium";
        } else if (text.equalsIgnoreCase("large")) {
            return "Large";
        }
        return null;
    }

    public String toJson() {
        return "{\"id\":\"" + lockerId + "\",\"size\":\"" + size
                + "\",\"available\":" + isAvailable() + "}";
    }
}
