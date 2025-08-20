import java.io.*;
import java.net.*;
import java.util.*;

public class ClientHandler implements Runnable {
    private Socket clientSocket;

    public ClientHandler(Socket socket) {
        this.clientSocket = socket;
    }

    @Override
    public void run() {
        try (
                BufferedReader inFromClient = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                OutputStream outToClient = clientSocket.getOutputStream()
        ) {
            String requestLine = inFromClient.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;

            System.out.println("[Request] " + requestLine);

            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;

            String method = parts[0];
            String urlString = parts[1];

            if (!urlString.startsWith("http")) {
                outToClient.write("HTTP/1.1 400 Bad Request\r\n\r\n".getBytes());
                return;
            }

            URL url = new URL(urlString);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);

            // Forward headers
            String line;
            while (!(line = inFromClient.readLine()).equals("")) {
                String[] headerParts = line.split(": ", 2);
                if (headerParts.length == 2) {
                    connection.setRequestProperty(headerParts[0], headerParts[1]);
                }
            }

            connection.connect();

            // Write status line
            String responseLine = "HTTP/1.1 " + connection.getResponseCode() + " " + connection.getResponseMessage() + "\r\n";
            outToClient.write(responseLine.getBytes());

            // Write headers
            for (Map.Entry<String, List<String>> header : connection.getHeaderFields().entrySet()) {
                if (header.getKey() != null) {
                    for (String value : header.getValue()) {
                        outToClient.write((header.getKey() + ": " + value + "\r\n").getBytes());
                    }
                }
            }

            outToClient.write("\r\n".getBytes());

            // Write body
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    outToClient.write(buffer, 0, bytesRead);
                }
            }

            outToClient.flush();
            clientSocket.close();

        } catch (Exception e) {
            System.err.println("[Error] " + e.getMessage());
        }
    }
}
