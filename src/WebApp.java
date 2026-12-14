import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WebApp {
    static final ExpenseDAO dao = new ExpenseDAO();
    static final String[] COLORS = {"#22d3ee", "#a78bfa", "#fbbf24", "#f472b6", "#4ade80", "#fb923c"};

    public static void main(String[] args) throws IOException {
        Database.init();
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", WebApp::home);
        server.createContext("/style.css", WebApp::css);
        server.createContext("/add", WebApp::add);
        server.createContext("/edit", WebApp::edit);
        server.createContext("/update", WebApp::update);
        server.createContext("/delete", WebApp::delete);
        server.start();
        System.out.println("Running. Open http://localhost:8080 in your browser");
    }

    // ---------- Pages ----------

    private static void home(HttpExchange ex) throws IOException {
        if (!ex.getRequestURI().getPath().equals("/")) {
            send(ex, 404, "text/plain", "Not found");
            return;
        }
        try {
            LocalDate now = LocalDate.now();
            String monthKey = now.toString().substring(0, 7);
            String monthName = now.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + now.getYear();

            // Category bars: widths are relative to the biggest category
            Map<String, Double> totals = dao.totalByCategory();
            double max = 0;
            for (double v : totals.values()) max = Math.max(max, v);

            StringBuilder cats = new StringBuilder();
            int i = 0;
            for (Map.Entry<String, Double> c : totals.entrySet()) {
                int pct = max == 0 ? 0 : (int) Math.round(c.getValue() / max * 100);
                cats.append("<div class='bar-row'><span class='k'>").append(esc(c.getKey())).append("</span>")
                        .append("<div class='track'><div class='fill' style='width:").append(pct)
                        .append("%;background:").append(COLORS[i % COLORS.length]).append("'></div></div>")
                        .append("<b>&#8377;").append(money(c.getValue())).append("</b></div>");
                i++;
            }
            if (cats.length() == 0) {
                cats.append("<p class='muted'>No data yet. Add your first expense below.</p>");
            }

            List<Expense> all = dao.getAll();
            StringBuilder rows = new StringBuilder();
            for (Expense e : all) {
                rows.append("<tr>")
                        .append("<td>").append(esc(e.getDate())).append("</td>")
                        .append("<td>").append(esc(e.getTitle())).append("</td>")
                        .append("<td><span class='tag'>").append(esc(e.getCategory())).append("</span></td>")
                        .append("<td class='num'>&#8377;").append(money(e.getAmount())).append("</td>")
                        .append("<td class='actions'>")
                        .append("<a class='btn small ghost' href='/edit?id=").append(e.getId()).append("'>Edit</a>")
                        .append("<form method='post' action='/delete' onsubmit='return confirm(\"Delete this expense?\")'>")
                        .append("<input type='hidden' name='id' value='").append(e.getId()).append("'>")
                        .append("<button class='btn small danger' type='submit'>Delete</button></form>")
                        .append("</td></tr>");
            }
            if (rows.length() == 0) {
                rows.append("<tr><td colspan='5' class='empty'>No expenses yet. Add your first one above.</td></tr>");
            }

            Map<String, String> vars = new HashMap<>();
            vars.put("month", monthName);
            vars.put("monthTotal", money(dao.monthTotal(monthKey)));
            vars.put("count", String.valueOf(all.size()));
            vars.put("categories", cats.toString());
            vars.put("rows", rows.toString());
            vars.put("today", now.toString());

            send(ex, 200, "text/html", render("index.html", vars));
        } catch (SQLException e) {
            send(ex, 500, "text/html",
                    render("error.html", Map.of("message", "Database error: " + esc(e.getMessage()))));
        }
    }

    private static void edit(HttpExchange ex) throws IOException {
        try {
            int id = Integer.parseInt(query(ex).get("id"));
            Expense e = dao.getById(id);
            if (e == null) { redirect(ex, "/"); return; }

            Map<String, String> vars = new HashMap<>();
            vars.put("id", String.valueOf(id));
            vars.put("title", esc(e.getTitle()));
            vars.put("amount", String.valueOf(e.getAmount()));
            vars.put("category", esc(e.getCategory()));
            vars.put("date", esc(e.getDate()));

            send(ex, 200, "text/html", render("edit.html", vars));
        } catch (Exception e) {
            redirect(ex, "/");
        }
    }

    // ---------- Actions (form submissions) ----------

    private static void add(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) { redirect(ex, "/"); return; }
        try {
            Map<String, String> f = form(ex);
            String date = f.get("date");
            LocalDate.parse(date);
            dao.add(new Expense(0, f.get("title").trim(), Double.parseDouble(f.get("amount")),
                    f.get("category").trim(), date));
            redirect(ex, "/");
        } catch (Exception e) {
            badRequest(ex, e);
        }
    }

    private static void update(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) { redirect(ex, "/"); return; }
        try {
            Map<String, String> f = form(ex);
            String date = f.get("date");
            LocalDate.parse(date);
            dao.update(Integer.parseInt(f.get("id")), f.get("title").trim(),
                    Double.parseDouble(f.get("amount")), f.get("category").trim(), date);
            redirect(ex, "/");
        } catch (Exception e) {
            badRequest(ex, e);
        }
    }

    private static void delete(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) { redirect(ex, "/"); return; }
        try {
            dao.delete(Integer.parseInt(form(ex).get("id")));
            redirect(ex, "/");
        } catch (Exception e) {
            badRequest(ex, e);
        }
    }

    private static void css(HttpExchange ex) throws IOException {
        byte[] data = Files.readAllBytes(Path.of("web", "style.css"));
        ex.getResponseHeaders().add("Content-Type", "text/css; charset=utf-8");
        ex.sendResponseHeaders(200, data.length);
        ex.getResponseBody().write(data);
        ex.close();
    }

    // ---------- Template engine ----------

    // Reads web/<file> and replaces every {{name}} with its value in one pass.
    private static String render(String file, Map<String, String> vars) throws IOException {
        String template = Files.readString(Path.of("web", file), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\\{\\{(\\w+)\\}\\}").matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = vars.getOrDefault(m.group(1), "");
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }

    // ---------- Helpers ----------

    private static String money(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(status, data.length);
        ex.getResponseBody().write(data);
        ex.close();
    }

    private static void redirect(HttpExchange ex, String to) throws IOException {
        ex.getResponseHeaders().add("Location", to);
        ex.sendResponseHeaders(303, -1);
        ex.close();
    }

    private static void badRequest(HttpExchange ex, Exception e) throws IOException {
        String msg = "Invalid input: " + esc(String.valueOf(e.getMessage()));
        send(ex, 400, "text/html", render("error.html", Map.of("message", msg)));
    }

    private static Map<String, String> form(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parse(body);
    }

    private static Map<String, String> query(HttpExchange ex) {
        String q = ex.getRequestURI().getRawQuery();
        return parse(q == null ? "" : q);
    }

    private static Map<String, String> parse(String s) {
        Map<String, String> map = new HashMap<>();
        for (String pair : s.split("&")) {
            if (pair.isEmpty()) continue;
            String[] kv = pair.split("=", 2);
            map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return map;
    }

    // Escapes user text so it can't inject HTML/JS into the page (prevents XSS)
    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}