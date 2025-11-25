import java.sql.*;

public class historydao {

    public static void addHistory(int plant_id) throws Exception {
        Connection con = dbconnection.getConnection();
        PreparedStatement ps = con.prepareStatement(
            "INSERT INTO watering_history (plant_id, watered_on) VALUES (?, CURDATE())"
        );
        ps.setInt(1, plant_id);
        ps.executeUpdate();
    }

    public static ResultSet getHistory(int plant_id) throws Exception {
        Connection con = dbconnection.getConnection();
        PreparedStatement ps = con.prepareStatement(
            "SELECT * FROM watering_history WHERE plant_id=?"
        );
        ps.setInt(1, plant_id);
        return ps.executeQuery();
    }
}
