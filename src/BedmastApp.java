import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Scanner;

/**
 * BedmastApp.java
 * ----------------------------------------------------------------
 * A single-file, menu-driven Java console program that performs
 * full CRUD (CREATE, READ, UPDATE, DELETE) on the `bedmast` table
 * from agrri.sql, using plain JDBC to connect to MySQL.
 *
 * No external frameworks are used -- only the MySQL JDBC driver jar
 * is required (see lib/ folder).
 *
 * HOW TO RUN (see README.md for full VS Code setup):
 *   Windows:   java -cp ".;lib/mysql-connector-j-9.1.0.jar" BedmastApp
 *   Mac/Linux: java -cp ".:lib/mysql-connector-j-9.1.0.jar" BedmastApp
 * ----------------------------------------------------------------
 */
public class BedmastApp {

    // ----------------------------------------------------------------
    // 1. DATABASE CONNECTION SETTINGS -- EDIT THESE FOR YOUR SETUP
    // ----------------------------------------------------------------
    private static final String DB_URL =
            "jdbc:mysql://localhost:3306/firstprj?useSSL=false&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "ABC@0712"; // <-- change this

    private static final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {

        // Load the MySQL JDBC driver once at startup.
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.out.println("ERROR: MySQL JDBC driver not found on classpath.");
            System.out.println("Make sure the connector jar is in lib/ and included with -cp.");
            return;
        }

        System.out.println("=========================================");
        System.out.println(" BEDMAST CRUD APPLICATION");
        System.out.println("=========================================");

        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    createRecord();
                    break;
                case "2":
                    readAllRecords();
                    break;
                case "3":
                    readOneRecord();
                    break;
                case "4":
                    updateRecord();
                    break;
                case "5":
                    deleteRecord();
                    break;
                case "6":
                    running = false;
                    System.out.println("Exiting. Goodbye!");
                    break;
                default:
                    System.out.println("Invalid choice. Please enter a number from 1 to 6.");
            }
        }

        scanner.close();
    }

    // ----------------------------------------------------------------
    // MENU
    // ----------------------------------------------------------------
    private static void printMenu() {
        System.out.println();
        System.out.println("-----------------------------------------");
        System.out.println(" 1. CREATE  - Add a new bed record");
        System.out.println(" 2. READ    - View all bed records");
        System.out.println(" 3. READ    - View one bed record by recno");
        System.out.println(" 4. UPDATE  - Update a bed record by recno");
        System.out.println(" 5. DELETE  - Delete a bed record by recno");
        System.out.println(" 6. EXIT");
        System.out.println("-----------------------------------------");
        System.out.print("Enter your choice (1-6): ");
    }

    // ----------------------------------------------------------------
    // DATABASE CONNECTION HELPER
    // ----------------------------------------------------------------
    private static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    // ----------------------------------------------------------------
    // CREATE
    // ----------------------------------------------------------------
    private static void createRecord() {
        System.out.println();
        System.out.println(">> CREATE a new bedmast record");
        System.out.println("(Press Enter to leave a field blank/null)");

        String name = prompt("Name: ");
        Integer size = promptInt("Size: ");
        Integer croprecno = promptInt("Crop recno: ");
        Integer varietyrecno = promptInt("Variety recno: ");
        Integer plantationdate = promptInt("Plantation date (e.g. 20/10/2026): ");
        Integer n = promptInt("N (nitrogen): ");
        Integer p = promptInt("P (phosphorus): ");
        Integer k = promptInt("K (potassium): ");
        BigDecimal ph = promptDecimal("pH: ");
        Integer plantdistance = promptInt("Plant distance: ");
        String details = prompt("Details: ");
        String seedsapling = prompt("Seed/Sapling: ");
        String tenant = prompt("Tenant: ");

        String sql = "INSERT INTO bedmast " +
                "(name, size, croprecno, varietyrecno, plantationdate, n, p, k, ph, " +
                " plantdistance, details, seedsapling, tenant) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, name);
            setNullableInt(ps, 2, size);
            setNullableInt(ps, 3, croprecno);
            setNullableInt(ps, 4, varietyrecno);
            setNullableInt(ps, 5, plantationdate);
            setNullableInt(ps, 6, n);
            setNullableInt(ps, 7, p);
            setNullableInt(ps, 8, k);
            if (ph != null) {
                ps.setBigDecimal(9, ph);
            } else {
                ps.setNull(9, java.sql.Types.DECIMAL);
            }
            setNullableInt(ps, 10, plantdistance);
            ps.setString(11, details);
            ps.setString(12, seedsapling);
            ps.setString(13, tenant);

            int rows = ps.executeUpdate();

            if (rows > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        System.out.println("SUCCESS: Record created with recno = " + rs.getInt(1));
                    }
                }
            } else {
                System.out.println("Insert did not affect any rows.");
            }

        } catch (SQLException e) {
            System.out.println("ERROR creating record: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // READ - all records
    // ----------------------------------------------------------------
    private static void readAllRecords() {
        System.out.println();
        System.out.println(">> READ all bedmast records");

        String sql = "SELECT * FROM bedmast ORDER BY recno";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            int count = 0;
            while (rs.next()) {
                printRow(rs);
                count++;
            }

            if (count == 0) {
                System.out.println("No records found in bedmast table.");
            } else {
                System.out.println("Total records: " + count);
            }

        } catch (SQLException e) {
            System.out.println("ERROR reading records: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // READ - one record
    // ----------------------------------------------------------------
    private static void readOneRecord() {
        System.out.println();
        System.out.println(">> READ one bedmast record");

        Integer recno = promptInt("Enter recno to look up: ");
        if (recno == null) {
            System.out.println("recno is required.");
            return;
        }

        String sql = "SELECT * FROM bedmast WHERE recno = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, recno);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    printRow(rs);
                } else {
                    System.out.println("No record found with recno = " + recno);
                }
            }

        } catch (SQLException e) {
            System.out.println("ERROR reading record: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // UPDATE
    // ----------------------------------------------------------------
    private static void updateRecord() {
        System.out.println();
        System.out.println(">> UPDATE a bedmast record");

        Integer recno = promptInt("Enter recno of the record to update: ");
        if (recno == null) {
            System.out.println("recno is required.");
            return;
        }

        // First check the record exists, and show current values.
        String checkSql = "SELECT * FROM bedmast WHERE recno = ?";
        try (Connection con = getConnection();
             PreparedStatement checkPs = con.prepareStatement(checkSql)) {

            checkPs.setInt(1, recno);
            try (ResultSet rs = checkPs.executeQuery()) {
                if (!rs.next()) {
                    System.out.println("No record found with recno = " + recno);
                    return;
                }
                System.out.println("Current values:");
                printRow(rs);
            }

        } catch (SQLException e) {
            System.out.println("ERROR checking record: " + e.getMessage());
            return;
        }

        System.out.println("Enter new values (press Enter to leave a field blank/null):");
        String name = prompt("Name: ");
        Integer size = promptInt("Size: ");
        Integer croprecno = promptInt("Crop recno: ");
        Integer varietyrecno = promptInt("Variety recno: ");
        Integer plantationdate = promptInt("Plantation date: ");
        Integer n = promptInt("N (nitrogen): ");
        Integer p = promptInt("P (phosphorus): ");
        Integer k = promptInt("K (potassium): ");
        BigDecimal ph = promptDecimal("pH: ");
        Integer plantdistance = promptInt("Plant distance: ");
        String details = prompt("Details: ");
        String seedsapling = prompt("Seed/Sapling: ");
        String tenant = prompt("Tenant: ");

        String sql = "UPDATE bedmast SET name=?, size=?, croprecno=?, varietyrecno=?, " +
                "plantationdate=?, n=?, p=?, k=?, ph=?, plantdistance=?, details=?, " +
                "seedsapling=?, tenant=? WHERE recno=?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, name);
            setNullableInt(ps, 2, size);
            setNullableInt(ps, 3, croprecno);
            setNullableInt(ps, 4, varietyrecno);
            setNullableInt(ps, 5, plantationdate);
            setNullableInt(ps, 6, n);
            setNullableInt(ps, 7, p);
            setNullableInt(ps, 8, k);
            if (ph != null) {
                ps.setBigDecimal(9, ph);
            } else {
                ps.setNull(9, java.sql.Types.DECIMAL);
            }
            setNullableInt(ps, 10, plantdistance);
            ps.setString(11, details);
            ps.setString(12, seedsapling);
            ps.setString(13, tenant);
            ps.setInt(14, recno);

            int rows = ps.executeUpdate();
            if (rows > 0) {
                System.out.println("SUCCESS: Record " + recno + " updated.");
            } else {
                System.out.println("Update did not affect any rows.");
            }

        } catch (SQLException e) {
            System.out.println("ERROR updating record: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // DELETE
    // ----------------------------------------------------------------
    private static void deleteRecord() {
        System.out.println();
        System.out.println(">> DELETE a bedmast record");

        Integer recno = promptInt("Enter recno of the record to delete: ");
        if (recno == null) {
            System.out.println("recno is required.");
            return;
        }

        System.out.print("Are you sure you want to delete recno " + recno + "? (y/n): ");
        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Delete cancelled.");
            return;
        }

        String sql = "DELETE FROM bedmast WHERE recno = ?";

        try (Connection con = getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, recno);
            int rows = ps.executeUpdate();

            if (rows > 0) {
                System.out.println("SUCCESS: Record " + recno + " deleted.");
            } else {
                System.out.println("No record found with recno = " + recno);
            }

        } catch (SQLException e) {
            System.out.println("ERROR deleting record: " + e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // HELPERS
    // ----------------------------------------------------------------

    /** Prints one row of the ResultSet in a readable format. */
    private static void printRow(ResultSet rs) throws SQLException {
        System.out.println("---------------------------------------------------");
        System.out.println("recno          : " + rs.getInt("recno"));
        System.out.println("name           : " + rs.getString("name"));
        System.out.println("size           : " + getNullableInt(rs, "size"));
        System.out.println("croprecno      : " + getNullableInt(rs, "croprecno"));
        System.out.println("varietyrecno   : " + getNullableInt(rs, "varietyrecno"));
        System.out.println("plantationdate : " + getNullableInt(rs, "plantationdate"));
        System.out.println("n              : " + getNullableInt(rs, "n"));
        System.out.println("p              : " + getNullableInt(rs, "p"));
        System.out.println("k              : " + getNullableInt(rs, "k"));
        System.out.println("ph             : " + rs.getBigDecimal("ph"));
        System.out.println("plantdistance  : " + getNullableInt(rs, "plantdistance"));
        System.out.println("details        : " + rs.getString("details"));
        System.out.println("seedsapling    : " + rs.getString("seedsapling"));
        System.out.println("tenant         : " + rs.getString("tenant"));
        System.out.println("---------------------------------------------------");
    }

    private static Integer getNullableInt(ResultSet rs, String column) throws SQLException {
        return (Integer) rs.getObject(column);
    }

    private static void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
        if (value != null) {
            ps.setInt(index, value);
        } else {
            ps.setNull(index, java.sql.Types.INTEGER);
        }
    }

    /** Prompts for a String; returns null if the user just presses Enter. */
    private static String prompt(String label) {
        System.out.print(label);
        String input = scanner.nextLine().trim();
        return input.isEmpty() ? null : input;
    }

    /** Prompts for an Integer; returns null if blank; re-prompts if not a valid number. */
    private static Integer promptInt(String label) {
        while (true) {
            System.out.print(label);
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                return null;
            }
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number, or press Enter to skip.");
            }
        }
    }

    /** Prompts for a BigDecimal (used for ph); returns null if blank; re-prompts if invalid. */
    private static BigDecimal promptDecimal(String label) {
        while (true) {
            System.out.print(label);
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                return null;
            }
            try {
                return new BigDecimal(input);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid decimal number (e.g. 6.5), or press Enter to skip.");
            }
        }
    }
}
