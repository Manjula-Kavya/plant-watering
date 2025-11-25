import java.sql.*;
import java.time.LocalDate;

public class plantdao {

    public static ResultSet getAllPlants() throws Exception {
        Connection con = dbconnection.getConnection();
        Statement st = con.createStatement();
        return st.executeQuery("SELECT * FROM plants");
    }

    public static void addPlant(plant p) throws Exception {
        Connection con = dbconnection.getConnection();
        String sql = "INSERT INTO plants (plant_name, plant_type, watering_frequency, last_watered_date, next_water_date) VALUES (?, ?, ?, ?, ?)";
        PreparedStatement ps = con.prepareStatement(sql);

        LocalDate nextDate = LocalDate.parse(p.last_watered_date).plusDays(p.watering_frequency);

        ps.setString(1, p.plant_name);
        ps.setString(2, p.plant_type);
        ps.setInt(3, p.watering_frequency);
        ps.setString(4, p.last_watered_date);
        ps.setString(5, nextDate.toString());

        ps.executeUpdate();
    }
}
