import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class TestSupabaseConnection {
    public static void main(String[] args) {
        String url = "jdbc:postgresql://aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require";
        Properties props = new Properties();
        props.setProperty("user", "postgres.obossnysdfbyuukpysjo");
        props.setProperty("password", "BGknlKJOYSaulE89");
        
        try {
            System.out.println("Connecting...");
            Connection conn = DriverManager.getConnection(url, props);
            System.out.println("Connected!");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
