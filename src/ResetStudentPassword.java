
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Scanner;

public class ResetStudentPassword {

    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);

        try {
            System.out.print("Enter registered student email: ");
            String email = sc.nextLine().trim().toLowerCase();

            System.out.print("Enter new password: ");
            String newPassword = sc.nextLine();

            if (email.isEmpty() || newPassword.length() < 8) {
                System.out.println("Invalid email or password too short.");
                return;
            }

            String newHash = PasswordUtil.hashPassword(newPassword);

            String sql = """
                UPDATE users
                SET password_hash = ?
                WHERE email = ?
                AND role = 'STUDENT'
                """;

            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, newHash);
                ps.setString(2, email);

                int updated = ps.executeUpdate();

                if (updated == 1) {
                    System.out.println("Student password reset successful!");
                } else {
                    System.out.println("Student account not found.");
                }
            }

        } catch (Exception e) {
            System.out.println("Password reset failed: " + e.getMessage());
        }
    }
}
