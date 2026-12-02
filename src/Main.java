import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

// Starts the web server on localhost and connects the web page to LockerService
public class Main {
    private static LockerService service = new LockerService();

    public static void main(String[] args) throws Exception {
        int port = 8080;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        service.start();

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext("/api", exchange -> handleApi(exchange));
        server.createContext("/", exchange -> handlePage(exchange));
        server.setExecutor(Executors.newFixedThreadPool(4));   // requests run on 4 threads
        server.start();

        System.out.println("Parcel Locker System is running.");
        System.out.println("Open http://localhost:" + port + " in your browser.");
    }

    // ---------- the API used by the web page ----------

    private static void handleApi(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String response = "";
        int status = 200;

        try {
            Map<String, String> data = new HashMap<>();
            if (method.equals("POST")) {
                data = readForm(exchange);
            }

            if (path.equals("/api/lockers") && method.equals("GET")) {
                response = toJsonArray(service.getLockers().stream()
                        .map(Locker::toJson).collect(Collectors.toList()));

            } else if (path.equals("/api/parcels") && method.equals("GET")) {
                response = toJsonArray(service.getParcels().stream()
                        .map(Parcel::toJson).collect(Collectors.toList()));

            } else if (path.equals("/api/reports") && method.equals("GET")) {
                response = reportsJson();

            } else if (path.equals("/api/lockers") && method.equals("POST")) {
                service.addLocker(get(data, "id"), get(data, "size"));
                response = "{\"message\":\"Locker added\"}";

            } else if (path.equals("/api/parcels") && method.equals("POST")) {
                int hours = 0;
                if (!get(data, "hoursAgo").isEmpty()) {
                    try {
                        hours = Integer.parseInt(get(data, "hoursAgo").trim());
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Hours must be a whole number");
                    }
                }
                service.registerParcel(get(data, "id"), get(data, "name"),
                        get(data, "phone"), get(data, "size"), hours);
                response = "{\"message\":\"Parcel registered\"}";

            } else if (path.equals("/api/collect") && method.equals("POST")) {
                Parcel parcel = service.collectParcel(get(data, "code"));
                response = "{\"message\":\"Parcel " + parcel.getParcelId()
                        + " collected. Locker " + parcel.getAssignedLockerId()
                        + " is free again.\"}";

            } else {
                status = 404;
                response = "{\"error\":\"Page not found\"}";
            }
        } catch (IllegalArgumentException e) {
            status = 400;
            response = "{\"error\":\"" + e.getMessage() + "\"}";
        } catch (Exception e) {
            status = 500;
            response = "{\"error\":\"Something went wrong on the server\"}";
            e.printStackTrace();
        }

        send(exchange, status, "application/json", response.getBytes(StandardCharsets.UTF_8));
    }

    private static String reportsJson() {
        List<Locker> occupied = service.getOccupiedLockers();

        return "{\"occupied\":" + toJsonArray(occupied.stream()
                    .map(Locker::toJson).collect(Collectors.toList()))
                + ",\"pending\":" + toJsonArray(service.getPendingParcels().stream()
                    .map(Parcel::toJson).collect(Collectors.toList()))
                + ",\"overdue\":" + toJsonArray(service.getOverdueParcels().stream()
                    .map(Parcel::toJson).collect(Collectors.toList()))
                + ",\"waiting\":" + service.getWaitingCount()
                + ",\"occupiedCount\":" + occupied.size()
                + ",\"totalCount\":" + service.getLockers().size()
                + ",\"utilization\":" + String.format("%.1f", service.getUtilization()) + "}";
    }

    private static String toJsonArray(List<String> items) {
        return "[" + String.join(",", items) + "]";
    }

    private static String get(Map<String, String> data, String key) {
        String value = data.get(key);
        return value == null ? "" : value;
    }

    // reads a form like  id=L-1&size=Small
    private static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> data = new HashMap<>();

        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2) {
                data.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return data;
    }

    // ---------- the web page files ----------

    private static void handlePage(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String file = null;
        String type = "text/html";

        if (path.equals("/") || path.equals("/index.html")) {
            file = "index.html";
        } else if (path.equals("/style.css")) {
            file = "style.css";
            type = "text/css";
        } else if (path.equals("/script.js")) {
            file = "script.js";
            type = "application/javascript";
        }

        if (file == null) {
            send(exchange, 404, "text/plain", "Page not found".getBytes());
            return;
        }
        byte[] content = Files.readAllBytes(Path.of("web", file));
        send(exchange, 200, type + "; charset=utf-8", content);
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body)
            throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
