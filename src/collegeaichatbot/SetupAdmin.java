
package collegeaichatbot;

import java.util.Scanner;

public class SetupAdmin {

    public static void main(String[] args) {

        Scanner scanner = new Scanner(System.in);

        try {
            AdminDAO adminDAO = new AdminDAO();

            if (adminDAO.adminExists()) {
                System.out.println("Admin account already exists.");
                return;
            }

            System.out.println("===== CampusAI First Admin Setup =====");

            System.out.print("Enter admin full name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Enter admin email: ");
            String email = scanner.nextLine().trim();

            System.out.print("Enter admin password: ");
            String password = scanner.nextLine();

            System.out.print("Confirm password: ");
            String confirmPassword = scanner.nextLine();

            if (!password.equals(confirmPassword)) {
                System.out.println("Passwords do not match.");
                return;
            }

            if (password.length() < 8) {
                System.out.println("Password must contain at least 8 characters.");
                return;
            }

            boolean created = adminDAO.createFirstAdmin(
                    name, email, password
            );

            if (created) {
                System.out.println("Admin account created successfully!");
            } else {
                System.out.println("Admin account could not be created.");
            }

        } catch (Exception e) {
            System.out.println("Admin setup failed!");
            e.printStackTrace();
        }
    }
}
