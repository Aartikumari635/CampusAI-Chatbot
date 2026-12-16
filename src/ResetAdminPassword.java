
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Scanner;

public class ResetAdminPassword {

    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);

        try {
            System.out.print("Enter registered admin email: ");
            String email = sc.nextLine().trim().toLowerCase();

            System.out.print("Enter new admin password: ");
            String password = sc.nextLine();

            if (email.isEmpty() || password.length() < 8) {
                System.out.println("Invalid email or password too short.");
                return;
            }

            String hash = PasswordUtil.hashPassword(password);

            String sql = """
                UPDATE users
                SET password_hash = ?
                WHERE email = ?
                AND role = 'ADMIN'
                AND status = 'ACTIVE'
                """;

            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, hash);
                ps.setString(2, email);

                int updated = ps.executeUpdate();

                if (updated == 1) {
                    System.out.println(
                        "Admin password reset successfully!"
                    );
                } else {
                    System.out.println(
                        "Active admin account not found."
                    );
                }
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}
