import java.sql.*;
import java.util.*;

public class ExpenseDAO {

    private Expense map(ResultSet rs) throws SQLException {
        return new Expense(rs.getInt("id"), rs.getString("title"),
                rs.getDouble("amount"), rs.getString("category"),
                rs.getString("expense_date"));
    }

    public void add(Expense e) throws SQLException {
        String sql = "INSERT INTO expense (title, amount, category, expense_date) VALUES (?, ?, ?, ?)";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, e.getTitle());
            ps.setDouble(2, e.getAmount());
            ps.setString(3, e.getCategory());
            ps.setString(4, e.getDate());
            ps.executeUpdate();
        }
    }

    public List<Expense> getAll() throws SQLException {
        List<Expense> list = new ArrayList<>();
        String sql = "SELECT * FROM expense ORDER BY expense_date DESC, id DESC";
        try (Connection con = Database.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    public Expense getById(int id) throws SQLException {
        String sql = "SELECT * FROM expense WHERE id=?";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        }
        return null;
    }

    public boolean update(int id, String title, double amount, String category, String date) throws SQLException {
        String sql = "UPDATE expense SET title=?, amount=?, category=?, expense_date=? WHERE id=?";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setDouble(2, amount);
            ps.setString(3, category);
            ps.setString(4, date);
            ps.setInt(5, id);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM expense WHERE id=?";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public Map<String, Double> totalByCategory() throws SQLException {
        Map<String, Double> map = new LinkedHashMap<>();
        String sql = "SELECT category, SUM(amount) AS total FROM expense GROUP BY category ORDER BY total DESC";
        try (Connection con = Database.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) map.put(rs.getString("category"), rs.getDouble("total"));
        }
        return map;
    }

    public double monthTotal(String yearMonth) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) AS total FROM expense WHERE strftime('%Y-%m', expense_date) = ?";
        try (Connection con = Database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, yearMonth);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble("total") : 0;
            }
        }
    }
}