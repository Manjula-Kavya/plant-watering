// Main.java
// Fixed version with Full CORS support (GET, POST, OPTIONS)
// Works with frontend from 127.0.0.1:5500

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.Headers;

import java.net.InetSocketAddress;
import java.io.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.sql.Date;

public class main {

    private static final String DB_URL = "jdbc:mysql://localhost:3306/plant_manager";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "kavya";

    public static void main(String[] args) throws Exception {

        Class.forName("com.mysql.cj.jdbc.Driver");

        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        System.out.println("Server running at http://localhost:" + port);

        // -------------------- /plants --------------------
        server.createContext("/plants", (exchange) -> {
            setCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptionsOk(exchange);
                return;
            }

            try {
                if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    handleGetPlants(exchange);
                } else if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    handlePostPlant(exchange);
                } else {
                    sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                sendResponse(exchange, 500, "Internal Server Error");
            }
        });

        // -------------------- /water --------------------
        server.createContext("/water", (exchange) -> {
            setCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptionsOk(exchange);
                return;
            }

            try {
                if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    Map<String, String> q = queryToMap(exchange.getRequestURI().getRawQuery());
                    String idStr = q.get("id");
                    if (idStr == null) {
                        sendResponse(exchange, 400, "Missing id");
                    } else {
                        handleWaterPlant(exchange, Integer.parseInt(idStr));
                    }
                } else {
                    sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                sendResponse(exchange, 500, "Internal Server Error");
            }
        });

        // -------------------- /history --------------------
        server.createContext("/history", (exchange) -> {
            setCors(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendOptionsOk(exchange);
                return;
            }

            try {
                if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    Map<String, String> q = queryToMap(exchange.getRequestURI().getRawQuery());
                    String idStr = q.get("id");
                    if (idStr == null) {
                        sendResponse(exchange, 400, "Missing id");
                    } else {
                        handleGetHistory(exchange, Integer.parseInt(idStr));
                    }
                } else {
                    sendResponse(exchange, 405, "Method Not Allowed");
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                sendResponse(exchange, 500, "Internal Server Error");
            }
        });

        server.setExecutor(null);
        server.start();
    }

    // ---------------------------------------------------
    // Handlers
    // ---------------------------------------------------

    private static void handleGetPlants(HttpExchange exchange) throws Exception {
        setCors(exchange);

        Connection con = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        String sql = "SELECT * FROM plants";
        Statement st = con.createStatement();
        ResultSet rs = st.executeQuery(sql);

        StringBuilder sb = new StringBuilder("[");
        boolean first = true;

        while (rs.next()) {
            if (!first) sb.append(",");
            first = false;

            sb.append("{")
                    .append("\"plant_id\":").append(rs.getInt("plant_id")).append(",")
                    .append("\"plant_name\":").append(jsonEscape(rs.getString("plant_name"))).append(",")
                    .append("\"plant_type\":").append(jsonEscape(rs.getString("plant_type"))).append(",")
                    .append("\"watering_frequency\":").append(rs.getInt("watering_frequency")).append(",")
                    .append("\"last_watered_date\":").append(jsonEscape(rs.getString("last_watered_date"))).append(",")
                    .append("\"next_water_date\":").append(jsonEscape(rs.getString("next_water_date")))
                    .append("}");
        }

        sb.append("]");

        rs.close();
        st.close();
        con.close();

        sendJson(exchange, 200, sb.toString());
    }

    private static void handlePostPlant(HttpExchange exchange) throws Exception {
        setCors(exchange);
        String body = readRequestBody(exchange);
        Map<String, String> map = simpleJsonParse(body);

        String name = map.get("plant_name");
        if (name == null || name.isEmpty()) {
            sendResponse(exchange, 400, "plant_name required");
            return;
        }

        String type = map.get("plant_type");
        int freq = Integer.parseInt(map.getOrDefault("watering_frequency", "7"));
        String last = map.get("last_watered_date");

        LocalDate lastDate = (last == null || last.isEmpty())
                ? LocalDate.now()
                : LocalDate.parse(last);

        LocalDate nextDate = lastDate.plusDays(freq);

        Connection con = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
        String sql = "INSERT INTO plants (plant_name, plant_type, watering_frequency, last_watered_date, next_water_date) VALUES (?, ?, ?, ?, ?)";
        PreparedStatement ps = con.prepareStatement(sql);
        ps.setString(1, name);
        ps.setString(2, type);
        ps.setInt(3, freq);
        ps.setDate(4, java.sql.Date.valueOf(lastDate));
        ps.setDate(5, java.sql.Date.valueOf(nextDate));
        ps.executeUpdate();

        ps.close();
        con.close();

        sendResponse(exchange, 201, "Plant added");
    }

    private static void handleWaterPlant(HttpExchange exchange, int plantId) throws Exception {
        setCors(exchange);

        Connection con = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);

        PreparedStatement ph = con.prepareStatement("INSERT INTO watering_history (plant_id, watered_on) VALUES (?, CURDATE())");
        ph.setInt(1, plantId);
        ph.executeUpdate();
        ph.close();

        PreparedStatement ps = con.prepareStatement("SELECT watering_frequency FROM plants WHERE plant_id=?");
        ps.setInt(1, plantId);
        ResultSet rs = ps.executeQuery();

        if (!rs.next()) {
            sendResponse(exchange, 404, "Plant not found");
            return;
        }

        int freq = rs.getInt(1);
        rs.close();
        ps.close();

        LocalDate today = LocalDate.now();
        LocalDate next = today.plusDays(freq);

        PreparedStatement pu = con.prepareStatement("UPDATE plants SET last_watered_date=?, next_water_date=? WHERE plant_id=?");
        pu.setDate(1, java.sql.Date.valueOf(today));
        pu.setDate(2, java.sql.Date.valueOf(next));
        pu.setInt(3, plantId);
        pu.executeUpdate();

        pu.close();
        con.close();

        sendResponse(exchange, 200, "Watering recorded");
    }

    private static void handleGetHistory(HttpExchange exchange, int plantId) throws Exception {
        setCors(exchange);

        Connection con = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);

        PreparedStatement ps = con.prepareStatement("SELECT * FROM watering_history WHERE plant_id=? ORDER BY watered_on DESC");
        ps.setInt(1, plantId);

        ResultSet rs = ps.executeQuery();

        StringBuilder sb = new StringBuilder("[");
        boolean first = true;

        while (rs.next()) {
            if (!first) sb.append(",");
            first = false;

            sb.append("{")
                    .append("\"history_id\":").append(rs.getInt("history_id")).append(",")
                    .append("\"plant_id\":").append(rs.getInt("plant_id")).append(",")
                    .append("\"watered_on\":").append(jsonEscape(rs.getString("watered_on")))
                    .append("}");
        }

        sb.append("]");

        sendJson(exchange, 200, sb.toString());
    }

    // ---------------------------------------------------
    // UTILITIES
    // ---------------------------------------------------

    private static void sendOptionsOk(HttpExchange exchange) throws IOException {
        Headers h = exchange.getResponseHeaders();
        h.add("Access-Control-Allow-Origin", "*");
        h.add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        h.add("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(200, -1);
    }

    private static void sendResponse(HttpExchange exchange, int code, String text) throws IOException {
        setCors(exchange);
        byte[] b = text.getBytes("UTF-8");
        exchange.sendResponseHeaders(code, b.length);
        OutputStream os = exchange.getResponseBody();
        os.write(b);
        os.close();
    }

    private static void sendJson(HttpExchange exchange, int code, String json) throws IOException {
        Headers h = exchange.getResponseHeaders();
        h.add("Content-Type", "application/json; charset=utf-8");
        h.add("Access-Control-Allow-Origin", "*");
        byte[] b = json.getBytes("UTF-8");
        exchange.sendResponseHeaders(code, b.length);
        OutputStream os = exchange.getResponseBody();
        os.write(b);
        os.close();
    }

    private static void setCors(HttpExchange exchange) {
        Headers h = exchange.getResponseHeaders();
        h.add("Access-Control-Allow-Origin", "*");
        h.add("Access-Control-Allow-Headers", "Content-Type");
        h.add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
    }

    private static String readRequestBody(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        return sb.toString();
    }

    private static Map<String, String> simpleJsonParse(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null) return map;
        String s = json.trim();
        if (s.startsWith("{") && s.endsWith("}")) s = s.substring(1, s.length() - 1);

        List<String> parts = Arrays.asList(s.split(","));
        for (String p : parts) {
            int idx = p.indexOf(":");
            if (idx < 0) continue;
            String k = p.substring(0, idx).replace("\"", "").trim();
            String v = p.substring(idx + 1).replace("\"", "").trim();
            map.put(k, v);
        }
        return map;
    }

    private static Map<String, String> queryToMap(String query) {
        Map<String, String> result = new HashMap<>();
        if (query == null) return result;
        for (String pair : query.split("&")) {
            int idx = pair.indexOf("=");
            if (idx > 0) {
                String key = pair.substring(0, idx);
                String value = pair.substring(idx + 1);
                result.put(key, value);
            }
        }
        return result;
    }

    private static String jsonEscape(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\"", "\\\"") + "\"";
    }
}
