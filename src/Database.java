import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

// All the JDBC code is in this class
public class Database {
    private static final String URL = "jdbc:h2:file:./parcel_locker_web";
    private static final String USER = "sa";
    private static final String PASSWORD = "";

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public void createTables() throws SQLException {
        String lockers = "CREATE TABLE IF NOT EXISTS lockers ("
                + "locker_id VARCHAR(20) PRIMARY KEY, "
                + "compartment_size VARCHAR(10), "
                + "is_available BOOLEAN)";
        String parcels = "CREATE TABLE IF NOT EXISTS parcels ("
                + "parcel_id VARCHAR(20) PRIMARY KEY, "
                + "recipient_name VARCHAR(100), "
                + "recipient_phone VARCHAR(20), "
                + "package_size VARCHAR(10), "
                + "arrival_time VARCHAR(20), "
                + "pickup_code VARCHAR(10), "
                + "assigned_locker_id VARCHAR(20), "
                + "is_collected BOOLEAN)";

        try (Connection con = getConnection();
             Statement st = con.createStatement()) {
            st.execute(lockers);
            st.execute(parcels);
        }
    }

    public List<Locker> loadLockers() throws SQLException {
        List<Locker> list = new ArrayList<>();
        String sql = "SELECT * FROM lockers ORDER BY locker_id";

        try (Connection con = getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Locker locker = new Locker(rs.getString("locker_id"),
                        rs.getString("compartment_size"));
                if (!rs.getBoolean("is_available")) {
                    locker.tryOccupy();
                }
                list.add(locker);
            }
        }
        return list;
    }

    public List<Parcel> loadParcels() throws SQLException {
        List<Parcel> list = new ArrayList<>();
        String sql = "SELECT * FROM parcels ORDER BY arrival_time, parcel_id";

        try (Connection con = getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Parcel parcel = new Parcel(rs.getString("parcel_id"),
                        rs.getString("recipient_name"),
                        rs.getString("recipient_phone"),
                        rs.getString("package_size"),
                        rs.getString("arrival_time"));

                String code = rs.getString("pickup_code");
                String lockerId = rs.getString("assigned_locker_id");
                if (code != null && lockerId != null) {
                    parcel.assignToLocker(lockerId, code);
                }
                if (rs.getBoolean("is_collected")) {
                    parcel.markCollected();
                }
                list.add(parcel);
            }
        }
        return list;
    }

    public void saveLocker(Locker locker) throws SQLException {
        String sql = "MERGE INTO lockers (locker_id, compartment_size, is_available) "
                + "KEY (locker_id) VALUES (?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, locker.getLockerId());
            ps.setString(2, locker.getSize());
            ps.setBoolean(3, locker.isAvailable());
            ps.executeUpdate();
        }
    }

    public void saveParcel(Parcel parcel) throws SQLException {
        String sql = "MERGE INTO parcels (parcel_id, recipient_name, recipient_phone, "
                + "package_size, arrival_time, pickup_code, assigned_locker_id, is_collected) "
                + "KEY (parcel_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, parcel.getParcelId());
            ps.setString(2, parcel.getRecipientName());
            ps.setString(3, parcel.getRecipientPhone());
            ps.setString(4, parcel.getPackageSize());
            ps.setString(5, parcel.getArrivalTime());
            ps.setString(6, parcel.getPickupCode());
            ps.setString(7, parcel.getAssignedLockerId());
            ps.setBoolean(8, parcel.isCollected());
            ps.executeUpdate();
        }
    }
}
