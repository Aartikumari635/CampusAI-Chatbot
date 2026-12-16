
package collegeaichatbot;

import java.sql.Connection;

public class TestDatabaseConnection {

    public static void main(String[] args) {

        try (Connection connection = DatabaseConnection.getConnection()) {

            System.out.println("================================");
            System.out.println("CampusAI Database Connected!");
            System.out.println("Database: campusai_db");
            System.out.println("Connection: SUCCESS");
            System.out.println("================================");

        } catch (Exception e) {

            System.out.println("Database Connection Failed!");
            e.printStackTrace();

        }
    }
}
