
package collegeaichatbot;

import java.io.IOException;

public class CollegeAIChatbot {

    public static void main(String[] args) {

        System.out.println("Starting CampusAI...");

        try {

            ChatServer.startServer();

        } catch (IOException e) {

            System.err.println("CampusAI Server Error!");
            System.err.println("Reason: " + e.getMessage());

            e.printStackTrace();
        }
    }
}
