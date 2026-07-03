import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ApiServer.java
 * ----------------------------------------------------------------
 * REST API for the `bedmast` table.
 *
 * Endpoints:
 *   GET    /api/bedmast
 *   GET    /api/bedmast/{recno}
 *   POST   /api/bedmast
 *   PUT    /api/bedmast/{recno}
 *   DELETE /api/bedmast/{recno}
 * ----------------------------------------------------------------
 */
public final class ApiServer {

    private static final Logger LOGGER = Logger.getLogger(ApiServer.class.getName());

    // ----------------------------------------------------------------
    // DATABASE CONNECTION SETTINGS
    // ----------------------------------------------------------------
    private static final String DB_URL =
        System.getenv().getOrDefault(
                "BEDMAST_DB_URL",
                "jdbc:mysql://localhost:3306/firstprj?useSSL=false&serverTimezone=UTC"
        );

    private static final String DB_USER =
        System.getenv().getOrDefault("BEDMAST_DB_USER", "root");

    private static final String DB_PASSWORD =
        System.getenv().getOrDefault("BEDMAST_DB_PASSWORD", "ABC@0712");

    private static final Pattern ID_PATH = Pattern.compile("^/api/bedmast/(\\d+)/?$");

    private static final String RECORD_NOT_FOUND_PREFIX = "Record not found: ";
    private static final String FIELD_DETAILS = "details";
    private static final String FIELD_SEEDSAPLING = "seedsapling";
    private static final String FIELD_TENANT = "tenant";

    private static final String BEDMAST_COLUMNS =
            "recno, name, size, croprecno, varietyrecno, plantationdate, n, p, k, ph, " +
            "plantdistance, " + FIELD_DETAILS + ", " + FIELD_SEEDSAPLING + ", " + FIELD_TENANT;

    private ApiServer() {
        // no instance
    }

    public static void main(String[] args) throws IOException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            LOGGER.log(Level.SEVERE,
                    "MySQL JDBC driver not found on classpath. "
                            + "Make sure the connector jar is in lib/ and included with -cp.",
                    e);
            return;
        }

        // Render provides the port in the PORT environment variable
        String portStr = System.getenv("PORT");
        int port = (portStr != null) ? Integer.parseInt(portStr) : 8088;

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        // Register the API route
        server.createContext("/api/bedmast", new BedmastHandler());

        // Start server
        server.setExecutor(null);
        server.start();

        LOGGER.info("=========================================");
        LOGGER.info(() -> "BEDMAST API SERVER running on http://localhost:" + port + "/api/bedmast");
        LOGGER.info("=========================================");
    }

    private static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    // ==================================================================
    // HTTP HANDLER
    // ==================================================================
    static class BedmastHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // CORS headers
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();

            try {
                if ("OPTIONS".equals(method)) {
                    exchange.sendResponseHeaders(204, -1);
                    return;
                }

                switch (method) {
                    case "GET" -> handleGet(exchange, path);
                    case "POST" -> handlePost(exchange);
                    case "PUT" -> handlePut(exchange, path);
                    case "DELETE" -> handleDelete(exchange, path);
                    default -> sendJson(exchange, 405, errorJson("Method not allowed"));
                }
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Database error handling " + method + " " + path, e);
                sendJson(exchange, 500, errorJson("Database error: " + e.getMessage()));
            } catch (IOException | IllegalArgumentException e) {
                LOGGER.log(Level.INFO, "Bad request " + method + " " + path, e);
                sendJson(exchange, 400, errorJson("Bad request: " + e.getMessage()));
            }
        }

        // -----------------------------------------------------------
        // GET (all or one)
        // -----------------------------------------------------------
        private void handleGet(HttpExchange exchange, String path) throws IOException, SQLException {
            Matcher m = ID_PATH.matcher(path);

            if (m.matches()) {
                int recno = Integer.parseInt(m.group(1));
                String sql = "SELECT " + BEDMAST_COLUMNS + " FROM bedmast WHERE recno = ?";

                try (Connection con = getConnection();
                     PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, recno);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            sendJson(exchange, 200, rowToJson(rs));
                        } else {
                            sendJson(exchange, 404, errorJson(RECORD_NOT_FOUND_PREFIX + recno));
                        }
                    }
                }
            } else {
                String sql = "SELECT " + BEDMAST_COLUMNS + " FROM bedmast ORDER BY recno";
                List<String> rows = new ArrayList<>();

                try (Connection con = getConnection();
                     PreparedStatement ps = con.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(rowToJson(rs));
                    }
                }

                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < rows.size(); i++) {
                    sb.append(rows.get(i));
                    if (i < rows.size() - 1) {
                        sb.append(",");
                    }
                }
                sb.append("]");
                sendJson(exchange, 200, sb.toString());
            }
        }

        // -----------------------------------------------------------
        // POST (create)
        // -----------------------------------------------------------
        private void handlePost(HttpExchange exchange) throws IOException, SQLException {
            String body = readBody(exchange);
            BedField f = parseFields(body);

            String sql = "INSERT INTO bedmast " +
                    "(name, size, croprecno, varietyrecno, plantationdate, n, p, k, ph, " +
                    " plantdistance, " + FIELD_DETAILS + ", " + FIELD_SEEDSAPLING + ", " + FIELD_TENANT + ") " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

                bindFields(ps, f);
                ps.executeUpdate();

                int newRecno;
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    newRecno = rs.next() ? rs.getInt(1) : -1;
                }

                sendJson(exchange, 201, fetchOneAsJson(newRecno));
            }
        }

        // -----------------------------------------------------------
        // PUT (update)
        // -----------------------------------------------------------
        private void handlePut(HttpExchange exchange, String path) throws IOException, SQLException {
            Matcher m = ID_PATH.matcher(path);
            if (!m.matches()) {
                sendJson(exchange, 400, errorJson("Missing recno in URL, expected /api/bedmast/{recno}"));
                return;
            }
            int recno = Integer.parseInt(m.group(1));
            String body = readBody(exchange);
            BedField f = parseFields(body);

            String sql = "UPDATE bedmast SET name=?, size=?, croprecno=?, varietyrecno=?, " +
                    "plantationdate=?, n=?, p=?, k=?, ph=?, plantdistance=?, " + FIELD_DETAILS + "=?, " +
                    FIELD_SEEDSAPLING + "=?, " + FIELD_TENANT + "=? WHERE recno=?";

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                bindFields(ps, f);
                ps.setInt(14, recno);

                int rows = ps.executeUpdate();
                if (rows > 0) {
                    sendJson(exchange, 200, fetchOneAsJson(recno));
                } else {
                    sendJson(exchange, 404, errorJson(RECORD_NOT_FOUND_PREFIX + recno));
                }
            }
        }

        // -----------------------------------------------------------
        // DELETE
        // -----------------------------------------------------------
        private void handleDelete(HttpExchange exchange, String path) throws IOException, SQLException {
            Matcher m = ID_PATH.matcher(path);
            if (!m.matches()) {
                sendJson(exchange, 400, errorJson("Missing recno in URL, expected /api/bedmast/{recno}"));
                return;
            }
            int recno = Integer.parseInt(m.group(1));
            String sql = "DELETE FROM bedmast WHERE recno = ?";

            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, recno);
                int rows = ps.executeUpdate();

                if (rows > 0) {
                    sendJson(exchange, 200, messageJson("Deleted record: " + recno));
                } else {
                    sendJson(exchange, 404, errorJson(RECORD_NOT_FOUND_PREFIX + recno));
                }
            }
        }

        // -----------------------------------------------------------
        // Helpers: fetch-after-write
        // -----------------------------------------------------------
        private String fetchOneAsJson(int recno) throws SQLException {
            String sql = "SELECT " + BEDMAST_COLUMNS + " FROM bedmast WHERE recno = ?";
            try (Connection con = getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, recno);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rowToJson(rs);
                    }
                }
            }
            return errorJson("Record not found after write: " + recno);
        }

        // -----------------------------------------------------------
        // Helpers: binding parsed fields into PreparedStatement
        // -----------------------------------------------------------
        private void bindFields(PreparedStatement ps, BedField f) throws SQLException {
            ps.setString(1, f.name);
            setNullableInt(ps, 2, f.size);
            setNullableInt(ps, 3, f.croprecno);
            setNullableInt(ps, 4, f.varietyrecno);
            setNullableInt(ps, 5, f.plantationdate);
            setNullableInt(ps, 6, f.n);
            setNullableInt(ps, 7, f.p);
            setNullableInt(ps, 8, f.k);

            if (f.ph != null) {
                ps.setBigDecimal(9, f.ph);
            } else {
                ps.setNull(9, Types.DECIMAL);
            }

            setNullableInt(ps, 10, f.plantdistance);
            ps.setString(11, f.details);
            ps.setString(12, f.seedsapling);
            ps.setString(13, f.tenant);
        }

        private void setNullableInt(PreparedStatement ps, int index, Integer value) throws SQLException {
            if (value != null) {
                ps.setInt(index, value);
            } else {
                ps.setNull(index, Types.INTEGER);
            }
        }

        // -----------------------------------------------------------
        // Helpers: HTTP body / response
        // -----------------------------------------------------------
        private String readBody(HttpExchange exchange) throws IOException {
            return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        }

        private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(statusCode, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }

        // -----------------------------------------------------------
        // JSON helpers
        // -----------------------------------------------------------
        private String rowToJson(ResultSet rs) throws SQLException {
            StringBuilder sb = new StringBuilder("{");
            appendInt(sb, "recno", rs.getInt("recno"));
            appendString(sb, "name", rs.getString("name"));
            appendNullableInt(sb, "size", rs);
            appendNullableInt(sb, "croprecno", rs);
            appendNullableInt(sb, "varietyrecno", rs);
            appendNullableInt(sb, "plantationdate", rs);
            appendNullableInt(sb, "n", rs);
            appendNullableInt(sb, "p", rs);
            appendNullableInt(sb, "k", rs);

            BigDecimal ph = rs.getBigDecimal("ph");
            sb.append("\"ph\":").append(ph == null ? "null" : ph.toString()).append(",");

            appendNullableInt(sb, "plantdistance", rs);
            appendString(sb, FIELD_DETAILS, rs.getString(FIELD_DETAILS));
            appendString(sb, FIELD_SEEDSAPLING, rs.getString(FIELD_SEEDSAPLING));
            appendString(sb, FIELD_TENANT, rs.getString(FIELD_TENANT));

            sb.setLength(sb.length() - 1);
            sb.append("}");
            return sb.toString();
        }

        private void appendInt(StringBuilder sb, String key, int value) {
            sb.append("\"").append(key).append("\":").append(value).append(",");
        }

        private void appendString(StringBuilder sb, String key, String value) {
            sb.append("\"").append(key).append("\":");
            sb.append(value == null ? "null" : "\"" + escape(value) + "\"");
            sb.append(",");
        }

        private void appendNullableInt(StringBuilder sb, String key, ResultSet rs) throws SQLException {
            Object value = rs.getObject(key);
            sb.append("\"").append(key).append("\":").append(value == null ? "null" : value.toString()).append(",");
        }

        private String escape(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }

        private String errorJson(String message) {
            return "{\"error\":\"" + escape(message) + "\"}";
        }

        private String messageJson(String message) {
            return "{\"message\":\"" + escape(message) + "\"}";
        }

        // -----------------------------------------------------------
        // Parse request JSON
        // -----------------------------------------------------------
        private BedField parseFields(String json) {
            BedField f = new BedField();
            f.name = parseString(json, "name");
            f.size = parseInt(json, "size");
            f.croprecno = parseInt(json, "croprecno");
            f.varietyrecno = parseInt(json, "varietyrecno");
            f.plantationdate = parseInt(json, "plantationdate");
            f.n = parseInt(json, "n");
            f.p = parseInt(json, "p");
            f.k = parseInt(json, "k");
            f.ph = parseDecimal(json, "ph");
            f.plantdistance = parseInt(json, "plantdistance");
            f.details = parseString(json, FIELD_DETAILS);
            f.seedsapling = parseString(json, FIELD_SEEDSAPLING);
            f.tenant = parseString(json, FIELD_TENANT);
            return f;
        }

        private String parseString(String json, String key) {
            Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
            if (m.find()) {
                String raw = m.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
                return raw.isEmpty() ? null : raw;
            }
            return null;
        }

        private Integer parseInt(String json, String key) {
            Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(-?\\d+)").matcher(json);
            return m.find() ? Integer.parseInt(m.group(1)) : null;
        }

        private BigDecimal parseDecimal(String json, String key) {
            Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(-?\\d+(\\.\\d+)?)").matcher(json);
            return m.find() ? new BigDecimal(m.group(1)) : null;
        }

        private static class BedField {
            String name;
            Integer size;
            Integer croprecno;
            Integer varietyrecno;
            Integer plantationdate;
            Integer n;
            Integer p;
            Integer k;
            BigDecimal ph;
            Integer plantdistance;
            String details;
            String seedsapling;
            String tenant;
        }
    }
}